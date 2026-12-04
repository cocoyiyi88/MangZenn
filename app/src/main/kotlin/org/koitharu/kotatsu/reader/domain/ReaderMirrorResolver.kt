package org.koitharu.kotatsu.reader.domain

import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.koitharu.kotatsu.alternatives.domain.AlternativeSourceScope
import org.koitharu.kotatsu.alternatives.domain.AlternativesUseCase
import org.koitharu.kotatsu.core.model.isLocal
import org.koitharu.kotatsu.core.os.NetworkState
import org.koitharu.kotatsu.core.parser.MangaRepository
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaPage
import org.koitharu.kotatsu.parsers.model.MangaSource
import org.koitharu.kotatsu.parsers.util.runCatchingCancellable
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

	private val mutex = Mutex()
	private var cachedMirrorDetails: Manga? = null
	private val cachedChapterPages = HashMap<Long, Pair<MangaSource, List<MangaPage>>>()
	private val failedSources = HashSet<String>()
	private val notifiedSources = HashSet<String>()

	fun reset() {
		cachedMirrorDetails = null
		cachedChapterPages.clear()
		failedSources.clear()
		notifiedSources.clear()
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
			if (cached != null && (excludeSource == null || cached.first.name != excludeSource.name)) {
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
		val replacement = resolved.pages.getOrNull(pageIndex) ?: return null
		return MirrorPageResolution(
			page = replacement,
			mirrorSource = resolved.mirrorSource,
			isFirstSwitchToSource = resolved.isFirstSwitchToSource,
		)
	}

	private suspend fun searchAndResolveMirror(
		primaryManga: Manga,
		chapter: MangaChapter,
		excludeSource: MangaSource?,
	): MirrorResolution? {
		val scope = alternativesUseCase.getSourceScopeOptions(
			ref = primaryManga.source,
			sameLanguageOnly = true,
		).defaultScope
		val primaryCandidates = alternativesUseCase.getCandidateSources(
			ref = primaryManga.source,
			sourceScope = scope,
			sameLanguageOnly = true,
		)
		val extraEnabled = if (scope is AlternativeSourceScope.Preset) {
			alternativesUseCase.getCandidateSources(
				ref = primaryManga.source,
				sourceScope = AlternativeSourceScope.Enabled,
				sameLanguageOnly = true,
			)
		} else {
			emptyList()
		}
		val candidates = (primaryCandidates + extraEnabled)
			.distinctBy(MangaSource::name)
			.filter {
				it.name != primaryManga.source.name &&
					it.name != excludeSource?.name &&
					it.name !in failedSources
			}
			.take(MAX_CANDIDATE_SOURCES)

		if (candidates.isEmpty()) return null

		val queries = buildList {
			add(primaryManga.title)
			primaryManga.altTitles.firstOrNull { it.isNotBlank() && !it.equals(primaryManga.title, ignoreCase = true) }
				?.let(::add)
		}

		for (source in candidates) {
			var foundInSource = false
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

				val pages = tryLoadFromMirrorManga(details, chapter)
				if (pages != null) {
					cachedMirrorDetails = details
					cachedChapterPages[chapter.id] = source to pages
					foundInSource = true
					return MirrorResolution(
						mirrorSource = source,
						pages = pages,
						isFirstSwitchToSource = notifiedSources.add(source.name),
					)
				}
			}
			if (!foundInSource) {
				failedSources.add(source.name)
			}
		}
		return null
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
		return pages
	}

	private companion object {
		const val MIRROR_SEARCH_TIMEOUT_MS = 15_000L
		const val MAX_CANDIDATE_SOURCES = 8
	}
}
