package org.koitharu.kotatsu.reader.domain

import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import org.jsoup.HttpStatusException
import org.koitharu.kotatsu.alternatives.domain.AlternativeSourceScope
import org.koitharu.kotatsu.alternatives.domain.AlternativesUseCase
import org.koitharu.kotatsu.core.model.getLocale
import org.koitharu.kotatsu.core.model.isLocal
import org.koitharu.kotatsu.core.model.isNsfw
import org.koitharu.kotatsu.core.network.MangaHttpClient
import org.koitharu.kotatsu.core.network.imageproxy.ImageProxyInterceptor
import org.koitharu.kotatsu.core.os.NetworkState
import org.koitharu.kotatsu.core.parser.MangaRepository
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaPage
import org.koitharu.kotatsu.parsers.model.MangaSource
import org.koitharu.kotatsu.parsers.util.runCatchingCancellable
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.Collections
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Resolves healthy mirror chapters & pages from alternative catalog sources when a primary source
 * chapter or page image fails inside the reader, keeping reading progress anchored to the
 * user's original library/history entry.
 */
@ViewModelScoped
class ReaderMirrorResolver @Inject constructor(
	private val alternativesUseCase: AlternativesUseCase,
	private val mangaRepositoryFactory: MangaRepository.Factory,
	private val networkState: NetworkState,
	private val settings: AppSettings,
	@MangaHttpClient private val okHttp: OkHttpClient,
	private val imageProxyInterceptor: ImageProxyInterceptor,
) {

	data class MirrorResolution(
		val mirrorSource: MangaSource,
		val pages: List<MangaPage>,
		val isFirstSwitchToSource: Boolean,
	)

	data class MirrorPageResolution(
		val page: MangaPage,
		val mirrorSource: MangaSource,
		val isFirstSwitchToSource: Boolean,
	)

	data class MirrorDetailsResolution(
		val mirrorManga: Manga,
		val mirrorSource: MangaSource,
		val isFirstSwitchToSource: Boolean,
	)

	private val probeHttpClient: OkHttpClient by lazy {
		okHttp.newBuilder()
			.connectTimeout(4, TimeUnit.SECONDS)
			.readTimeout(5, TimeUnit.SECONDS)
			.callTimeout(6, TimeUnit.SECONDS)
			.build()
	}

	private val mutex = Mutex()
	private var cachedMirrorDetails: Manga? = null
	private val cachedChapterPages = HashMap<Long, Pair<MangaSource, List<MangaPage>>>()
	private val failedSources = Collections.synchronizedSet(HashSet<String>())
	private val failedImageHosts = Collections.synchronizedSet(HashSet<String>())
	private val notifiedSources = HashSet<String>()

	fun reset() {
		cachedMirrorDetails = null
		cachedChapterPages.clear()
		failedSources.clear()
		failedImageHosts.clear()
		notifiedSources.clear()
	}

	suspend fun recordFailedPage(
		failedPage: MangaPage,
		failedUrl: String? = null,
	) {
		val host = extractHost(failedUrl) ?: extractHost(failedPage.url)
		if (host != null) {
			failedImageHosts.add(host)
		}
		mutex.withLock {
			val iterator = cachedChapterPages.entries.iterator()
			while (iterator.hasNext()) {
				val (source, pages) = iterator.next().value
				if (source.name == failedPage.source.name || pages.any { extractHost(it.url) in failedImageHosts }) {
					iterator.remove()
				}
			}
			if (cachedMirrorDetails?.source?.name == failedPage.source.name) {
				cachedMirrorDetails = null
			}
		}
	}

	suspend fun resolveChapterPages(
		primaryManga: Manga,
		chapter: MangaChapter,
		excludeSource: MangaSource? = null,
	): MirrorResolution? {
		if (!settings.isReaderAutoFailoverEnabled || !networkState.value || primaryManga.isLocal) {
			return null
		}
		return mutex.withLock {
			val cached = cachedChapterPages[chapter.id]
			if (
				cached != null &&
				(excludeSource == null || cached.first.name != excludeSource.name) &&
				cached.second.none { extractHost(it.url) in failedImageHosts }
			) {
				return@withLock MirrorResolution(
					mirrorSource = cached.first,
					pages = cached.second,
					isFirstSwitchToSource = notifiedSources.add(cached.first.name),
				)
			}

			val cachedManga = cachedMirrorDetails
			if (cachedManga != null && (excludeSource == null || cachedManga.source.name != excludeSource.name)) {
				tryLoadFromMirrorManga(cachedManga, chapter)?.let { pages ->
					cachedChapterPages[chapter.id] = cachedManga.source to pages
					return@withLock MirrorResolution(
						mirrorSource = cachedManga.source,
						pages = pages,
						isFirstSwitchToSource = notifiedSources.add(cachedManga.source.name),
					)
				}
			}

			withTimeoutOrNull(MIRROR_SEARCH_TIMEOUT_MS) {
				searchAndResolveMirror(primaryManga, chapter, excludeSource)
			}
		}
	}

	suspend fun resolvePageFallback(
		primaryManga: Manga,
		chapter: MangaChapter,
		failedPage: MangaPage,
		pageIndex: Int,
	): MirrorPageResolution? {
		val resolved = resolveChapterPages(
			primaryManga = primaryManga,
			chapter = chapter,
			excludeSource = failedPage.source,
		) ?: return null
		val replacement = resolved.pages.getOrNull(pageIndex) ?: resolved.pages.lastOrNull() ?: return null
		return MirrorPageResolution(
			page = replacement,
			mirrorSource = resolved.mirrorSource,
			isFirstSwitchToSource = resolved.isFirstSwitchToSource,
		)
	}

	suspend fun resolveMangaDetailsFallback(
		primaryManga: Manga,
		targetChapterHint: MangaChapter?,
	): MirrorDetailsResolution? {
		if (!settings.isReaderAutoFailoverEnabled || !networkState.value || primaryManga.isLocal) {
			return null
		}
		return mutex.withLock {
			val cached = cachedMirrorDetails
			if (cached != null && !cached.chapters.isNullOrEmpty()) {
				val probeChapter = selectProbeChapter(cached.chapters.orEmpty(), targetChapterHint)
				if (probeChapter != null && tryLoadFromMirrorManga(cached, probeChapter) != null) {
					return@withLock MirrorDetailsResolution(
						mirrorManga = cached,
						mirrorSource = cached.source,
						isFirstSwitchToSource = notifiedSources.add(cached.source.name),
					)
				}
			}
			withTimeoutOrNull(MIRROR_SEARCH_TIMEOUT_MS) {
				searchMirrorDetails(primaryManga, targetChapterHint)
			}
		}
	}

	private suspend fun discoverCandidateTiers(
		primarySource: MangaSource,
		excludeSource: MangaSource?,
	): List<List<MangaSource>> {
		val excluded = HashSet<String>().apply {
			add(primarySource.name)
			excludeSource?.name?.let(::add)
			addAll(failedSources)
		}

		val scope = alternativesUseCase.getSourceScopeOptions(
			ref = primarySource,
			sameLanguageOnly = true,
		).defaultScope
		val primaryCandidates = alternativesUseCase.getCandidateSources(
			ref = primarySource,
			sourceScope = scope,
			sameLanguageOnly = true,
		)
		val extraEnabled = if (scope is AlternativeSourceScope.Preset) {
			alternativesUseCase.getCandidateSources(
				ref = primarySource,
				sourceScope = AlternativeSourceScope.Enabled,
				sameLanguageOnly = true,
			)
		} else {
			emptyList()
		}
		val tier1 = (primaryCandidates + extraEnabled)
			.distinctBy(MangaSource::name)
			.filter { it.name !in excluded }
			.take(TIER1_MAX_SOURCES)
		tier1.forEach { excluded.add(it.name) }

		val tier2 = alternativesUseCase.getCandidateSources(
			ref = primarySource,
			sourceScope = AlternativeSourceScope.Disabled,
			sameLanguageOnly = true,
		).filter { it.name !in excluded }
			.take(TIER2_MAX_SOURCES)
		tier2.forEach { excluded.add(it.name) }

		val isPrimaryNsfw = primarySource.isNsfw()
		val crossEnabled = alternativesUseCase.getCandidateSources(
			ref = primarySource,
			sourceScope = AlternativeSourceScope.Enabled,
			sameLanguageOnly = false,
		)
		val crossDisabled = alternativesUseCase.getCandidateSources(
			ref = primarySource,
			sourceScope = AlternativeSourceScope.Disabled,
			sameLanguageOnly = false,
		)
		val tier3 = (crossEnabled + crossDisabled)
			.distinctBy(MangaSource::name)
			.filter { source -> source.name !in excluded && isMultilingualOrEnglish(source) }
			.sortedByDescending { it.isNsfw() == isPrimaryNsfw }
			.take(TIER3_MAX_SOURCES)

		return listOf(tier1, tier2, tier3).filter { it.isNotEmpty() }
	}

	private fun isMultilingualOrEnglish(source: MangaSource): Boolean {
		val locale = source.getLocale()
		return locale == null || locale.language.equals("en", ignoreCase = true)
	}

	private suspend fun searchMirrorDetails(
		primaryManga: Manga,
		targetChapterHint: MangaChapter?,
	): MirrorDetailsResolution? {
		val tiers = discoverCandidateTiers(primaryManga.source, excludeSource = null)
		if (tiers.isEmpty()) return null
		val harvestedTitles = Collections.synchronizedSet(LinkedHashSet<String>())

		for (tier in tiers) {
			for (wave in tier.chunked(CONCURRENT_WAVE_SIZE)) {
				val queries = ChapterMatcher.buildSearchQueries(primaryManga, harvestedTitles)
				if (queries.isEmpty()) return null
				val winner = runWave(wave) { source ->
					probeSourceForDetails(primaryManga, targetChapterHint, source, queries, harvestedTitles)
				}
				if (winner != null) {
					val (source, details, probePair) = winner
					cachedMirrorDetails = details
					cachedChapterPages[probePair.first.id] = source to probePair.second
					return MirrorDetailsResolution(
						mirrorManga = details,
						mirrorSource = source,
						isFirstSwitchToSource = notifiedSources.add(source.name),
					)
				}
			}
		}
		return null
	}

	private suspend fun probeSourceForDetails(
		primaryManga: Manga,
		targetChapterHint: MangaChapter?,
		source: MangaSource,
		queries: List<String>,
		harvestedTitles: MutableSet<String>,
	): Triple<MangaSource, Manga, Pair<MangaChapter, List<MangaPage>>>? {
		for (query in queries) {
			val match = runCatchingCancellable {
				alternativesUseCase.searchSource(
					manga = primaryManga,
					source = source,
					query = query,
					loadDetails = false,
				).firstOrNull { candidate ->
					ChapterMatcher.isLikelySameManga(primaryManga, candidate)
				}
			}.getOrNull() ?: continue

			val details = runCatchingCancellable {
				mangaRepositoryFactory.create(source).getDetails(match)
			}.getOrNull()?.takeIf { !it.chapters.isNullOrEmpty() } ?: continue

			harvestTitles(details, harvestedTitles)
			val probeChapter = selectProbeChapter(details.chapters.orEmpty(), targetChapterHint)
				?: continue
			val pages = tryLoadFromMirrorManga(details, probeChapter) ?: continue
			return Triple(source, details, probeChapter to pages)
		}
		return null
	}

	private fun selectProbeChapter(
		candidateChapters: List<MangaChapter>,
		targetChapterHint: MangaChapter?,
	): MangaChapter? {
		if (candidateChapters.isEmpty()) return null
		if (targetChapterHint == null) return candidateChapters.first()
		return ChapterMatcher.findMatchingChapter(targetChapterHint, candidateChapters)
	}

	private suspend fun searchAndResolveMirror(
		primaryManga: Manga,
		chapter: MangaChapter,
		excludeSource: MangaSource?,
	): MirrorResolution? {
		val tiers = discoverCandidateTiers(primaryManga.source, excludeSource)
		if (tiers.isEmpty()) return null
		val harvestedTitles = Collections.synchronizedSet(LinkedHashSet<String>())

		for (tier in tiers) {
			for (wave in tier.chunked(CONCURRENT_WAVE_SIZE)) {
				val queries = ChapterMatcher.buildSearchQueries(primaryManga, harvestedTitles)
				if (queries.isEmpty()) return null
				val winner = runWave(wave) { source ->
					probeSourceForChapter(primaryManga, chapter, source, queries, harvestedTitles)
				}
				if (winner != null) {
					val (source, details, pages) = winner
					cachedMirrorDetails = details
					cachedChapterPages[chapter.id] = source to pages
					return MirrorResolution(
						mirrorSource = source,
						pages = pages,
						isFirstSwitchToSource = notifiedSources.add(source.name),
					)
				}
			}
		}
		return null
	}

	private suspend fun probeSourceForChapter(
		primaryManga: Manga,
		chapter: MangaChapter,
		source: MangaSource,
		queries: List<String>,
		harvestedTitles: MutableSet<String>,
	): Triple<MangaSource, Manga, List<MangaPage>>? {
		for (query in queries) {
			val match = runCatchingCancellable {
				alternativesUseCase.searchSource(
					manga = primaryManga,
					source = source,
					query = query,
					loadDetails = false,
				).firstOrNull { candidate ->
					ChapterMatcher.isLikelySameManga(primaryManga, candidate)
				}
			}.getOrNull() ?: continue

			val details = runCatchingCancellable {
				mangaRepositoryFactory.create(source).getDetails(match)
			}.getOrNull() ?: continue

			harvestTitles(details, harvestedTitles)
			val pages = tryLoadFromMirrorManga(details, chapter) ?: continue
			return Triple(source, details, pages)
		}
		return null
	}

	private suspend fun <T : Any> runWave(
		wave: List<MangaSource>,
		probe: suspend (MangaSource) -> T?,
	): T? = coroutineScope {
		val found = CompletableDeferred<T?>()
		val jobs = wave.map { source ->
			launch {
				val result = withTimeoutOrNull(PER_SOURCE_TIMEOUT_MS) {
					probe(source)
				}
				if (result != null) {
					found.complete(result)
				} else {
					failedSources.add(source.name)
				}
			}
		}
		val joiner = launch {
			jobs.joinAll()
			found.complete(null)
		}
		val winner = found.await()
		joiner.cancel()
		jobs.forEach { it.cancel() }
		winner
	}

	private fun harvestTitles(details: Manga, target: MutableSet<String>) {
		if (details.title.isNotBlank()) {
			target.add(details.title)
		}
		details.altTitles.forEach { alt ->
			if (alt.isNotBlank()) {
				target.add(alt)
			}
		}
	}

	private suspend fun tryLoadFromMirrorManga(
		mirrorManga: Manga,
		targetChapter: MangaChapter,
	): List<MangaPage>? {
		val candidateChapters = mirrorManga.chapters.orEmpty()
		val matchingChapter = ChapterMatcher.findMatchingChapter(targetChapter, candidateChapters)
			?: return null
		val repo = mangaRepositoryFactory.create(mirrorManga.source)
		val pages = runCatchingCancellable {
			repo.getPages(matchingChapter)
		}.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
		val firstUrl = runCatchingCancellable {
			repo.getPageUrl(pages.first())
		}.getOrNull()
		if (firstUrl.isNullOrBlank()) {
			return null
		}
		val probePage = pages[pages.size / 2]
		val probeUrl = if (pages.size == 1) {
			firstUrl
		} else {
			runCatchingCancellable {
				repo.getPageUrl(probePage)
			}.getOrNull()
		}
		if (probeUrl.isNullOrBlank()) {
			return null
		}
		val firstHost = extractHost(firstUrl)
		val probeHost = extractHost(probeUrl)
		if ((firstHost != null && firstHost in failedImageHosts) || (probeHost != null && probeHost in failedImageHosts)) {
			return null
		}
		if (!probeImageReachable(probeUrl, probePage.source, probeHost)) {
			return null
		}
		return pages
	}

	private suspend fun probeImageReachable(
		url: String,
		source: MangaSource,
		host: String?,
	): Boolean {
		if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
			return true
		}
		val request = PageLoader.createPageRequest(url, source)
			.newBuilder()
			.header("Range", "bytes=0-255")
			.build()
		val result = runCatchingCancellable {
			imageProxyInterceptor.interceptPageRequest(request, probeHttpClient).use { response ->
				if (response.code >= 500 && host != null) {
					failedImageHosts.add(host)
				}
				response.isSuccessful
			}
		}
		result.exceptionOrNull()?.let { error ->
			val isDeadHost = (error is HttpStatusException && error.statusCode >= 500) ||
				error is UnknownHostException ||
				error is ConnectException
			if (isDeadHost && host != null) {
				failedImageHosts.add(host)
			}
		}
		return result.getOrDefault(false)
	}

	private fun extractHost(url: String?): String? {
		if (url.isNullOrBlank()) return null
		return url.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT)
	}

	private companion object {
		const val MIRROR_SEARCH_TIMEOUT_MS = 22_000L
		const val PER_SOURCE_TIMEOUT_MS = 7_500L
		const val CONCURRENT_WAVE_SIZE = 3
		const val TIER1_MAX_SOURCES = 10
		const val TIER2_MAX_SOURCES = 8
		const val TIER3_MAX_SOURCES = 6
	}
}
