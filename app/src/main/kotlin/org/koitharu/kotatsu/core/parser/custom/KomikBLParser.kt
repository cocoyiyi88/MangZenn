package org.koitharu.kotatsu.core.parser.custom

import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.koitharu.kotatsu.parsers.InternalParsersApi
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaParser
import org.koitharu.kotatsu.parsers.MangaParserAuthProvider
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.config.MangaSourceConfig
import org.koitharu.kotatsu.parsers.model.ContentRating
import org.koitharu.kotatsu.parsers.model.Favicon
import org.koitharu.kotatsu.parsers.model.Favicons
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.MangaListFilterCapabilities
import org.koitharu.kotatsu.parsers.model.MangaListFilterOptions
import org.koitharu.kotatsu.parsers.model.MangaPage
import org.koitharu.kotatsu.parsers.model.MangaState
import org.koitharu.kotatsu.parsers.model.MangaTag
import org.koitharu.kotatsu.parsers.model.ParserMangaSource
import org.koitharu.kotatsu.parsers.model.RATING_UNKNOWN
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.model.search.MangaSearchQuery
import org.koitharu.kotatsu.parsers.model.search.MangaSearchQueryCapabilities
import org.koitharu.kotatsu.parsers.model.search.QueryCriteria
import org.koitharu.kotatsu.parsers.model.search.SearchCapability
import org.koitharu.kotatsu.parsers.model.search.SearchableField
import org.koitharu.kotatsu.parsers.util.await
import java.io.IOException
import java.util.EnumSet
import java.util.Locale

@OptIn(InternalParsersApi::class)
class KomikBLParser(
	private val context: MangaLoaderContext,
	override val source: ParserMangaSource,
) : MangaParser {

	override val availableSortOrders: Set<SortOrder> = EnumSet.of(
		SortOrder.UPDATED,
		SortOrder.POPULARITY,
		SortOrder.POPULARITY_TODAY,
		SortOrder.POPULARITY_WEEK,
		SortOrder.POPULARITY_MONTH,
		SortOrder.NEWEST,
		SortOrder.RATING,
	)

	@Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
	override val searchQueryCapabilities: MangaSearchQueryCapabilities = MangaSearchQueryCapabilities(
		SearchCapability(SearchableField.TITLE_NAME, setOf(QueryCriteria.Match::class), false),
		SearchCapability(SearchableField.TAG, setOf(QueryCriteria.Include::class), false, isExclusive = true),
		SearchCapability(SearchableField.STATE, setOf(QueryCriteria.Include::class), false),
	)

	override val filterCapabilities: MangaListFilterCapabilities = MangaListFilterCapabilities(
		isSearchSupported = true,
		isSearchWithFiltersSupported = true,
	)

	override val config: MangaSourceConfig by lazy { context.getConfig(source) }

	override val authorizationProvider: MangaParserAuthProvider? = null

	override val configKeyDomain: ConfigKey.Domain = ConfigKey.Domain("komikbl.com")

	override val domain: String
		get() = config[configKeyDomain]

	private val userAgentKey = ConfigKey.UserAgent(context.getDefaultUserAgent())

	override fun getRequestHeaders(): Headers = Headers.Builder()
		.add("User-Agent", config[userAgentKey])
		.add("Referer", "https://$domain/")
		.add("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
		.build()

	override fun onCreateConfig(keys: MutableCollection<ConfigKey<*>>) {
		keys.add(configKeyDomain)
		keys.add(userAgentKey)
	}

	override fun intercept(chain: Interceptor.Chain): Response {
		val req = chain.request()
		val builder = req.newBuilder()
		if (req.header("Referer").isNullOrEmpty()) {
			builder.header("Referer", "https://$domain/")
		}
		if (req.header("User-Agent").isNullOrEmpty()) {
			builder.header("User-Agent", config[userAgentKey])
		}
		return chain.proceed(builder.build())
	}

	@Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
	override suspend fun getList(query: MangaSearchQuery): List<Manga> {
		var text: String? = null
		val tags = LinkedHashSet<MangaTag>()
		val states = EnumSet.noneOf(MangaState::class.java)
		for (criterion in query.criteria) {
			when (criterion) {
				is QueryCriteria.Match -> if (criterion.field == SearchableField.TITLE_NAME) {
					text = criterion.value?.toString()
				}
				is QueryCriteria.Include<*> -> when (criterion.field) {
					SearchableField.TAG -> criterion.values.filterIsInstance<MangaTag>().forEach(tags::add)
					SearchableField.STATE -> criterion.values.filterIsInstance<MangaState>().forEach(states::add)
					else -> Unit
				}
				else -> Unit
			}
		}
		return getList(
			offset = query.offset,
			order = query.order ?: SortOrder.UPDATED,
			filter = MangaListFilter(query = text, tags = tags, states = states),
		)
	}

	override suspend fun getList(offset: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
		val page = (offset / PAGE_SIZE) + 1
		val baseUrl = "https://$domain"
		val urlBuilder = "$baseUrl/search/manga".toHttpUrl().newBuilder()
		urlBuilder.addQueryParameter("page", page.toString())
		filter.query?.trim()?.takeIf { it.isNotEmpty() }?.let {
			urlBuilder.addQueryParameter("keyword", it)
		}
		filter.tags.firstOrNull()?.let { tag ->
			urlBuilder.addQueryParameter("genre", tag.key)
		}
		val statusCode = when {
			MangaState.ONGOING in filter.states -> "1"
			MangaState.FINISHED in filter.states -> "2"
			else -> "-1"
		}
		urlBuilder.addQueryParameter("status", statusCode)
		sortCode(order)?.let { code ->
			urlBuilder.addQueryParameter("sort", code)
		}
		val doc = fetchHtml(urlBuilder.build().toString())
		return parseList(doc, baseUrl)
	}

	override suspend fun getDetails(manga: Manga): Manga {
		val baseUrl = "https://$domain"
		val fullUrl = toAbsoluteUrl(manga.url, baseUrl)
		val doc = fetchHtml(fullUrl)
		return parseDetails(manga, doc, baseUrl)
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val baseUrl = "https://$domain"
		val fullUrl = toAbsoluteUrl(chapter.url, baseUrl)
		val doc = fetchHtml(fullUrl)
		return parsePages(doc, baseUrl)
	}

	override suspend fun getPageUrl(page: MangaPage): String {
		return toAbsoluteUrl(page.url, "https://$domain")
	}

	override suspend fun getFilterOptions(): MangaListFilterOptions {
		val tags = DEFAULT_GENRES.mapTo(LinkedHashSet(DEFAULT_GENRES.size)) { (title, key) ->
			MangaTag(title = title, key = key, source = source)
		}
		return MangaListFilterOptions(
			availableTags = tags,
			availableStates = EnumSet.of(MangaState.ONGOING, MangaState.FINISHED),
		)
	}

	override suspend fun getFavicons(): Favicons {
		return Favicons(
			favicons = listOf(Favicon("https://$domain/public/assets/images/logo-komikbl.svg", 64, "icon")),
			referer = "https://$domain/",
		)
	}

	override suspend fun getRelatedManga(seed: Manga): List<Manga> = emptyList()

	suspend fun resolveLink(link: HttpUrl): Manga? {
		val segments = link.pathSegments.filter { it.isNotBlank() }
		val mangaIndex = segments.indexOf("manga")
		if (mangaIndex < 0 || mangaIndex + 1 >= segments.size) {
			return null
		}
		val slug = segments[mangaIndex + 1]
		val relUrl = "/manga/$slug"
		val baseUrl = "https://$domain"
		val placeholder = Manga(
			id = generateUid(relUrl),
			title = slug.replace('-', ' ').replaceFirstChar { it.titlecase(Locale.ROOT) },
			altTitles = emptySet(),
			url = relUrl,
			publicUrl = "$baseUrl$relUrl",
			rating = RATING_UNKNOWN,
			contentRating = null,
			coverUrl = null,
			tags = emptySet(),
			state = null,
			authors = emptySet(),
			source = source,
		)
		return getDetails(placeholder)
	}

	internal fun parseList(doc: Document, baseUrl: String): List<Manga> {
		val cards = doc.select("div.items div.item, article.item")
		val seenUrls = HashSet<String>()
		val result = ArrayList<Manga>(cards.size)
		for (card in cards) {
			val link = card.selectFirst("div.image a[href*='/manga/']")
				?: card.select("a[href*='/manga/']").firstOrNull { !it.attr("href").contains("/chapter-") }
				?: continue
			val rawHref = link.attr("href").trim()
			if (rawHref.isEmpty() || rawHref.contains("/chapter-")) {
				continue
			}
			val relUrl = toRelativePath(rawHref)
			if (!seenUrls.add(relUrl)) {
				continue
			}
			val img = card.selectFirst("img")
			val title = card.selectFirst("h3 a, figcaption h3 a")?.text()?.trim()?.takeIf { it.isNotEmpty() }
				?: link.attr("title").trim().takeIf { it.isNotEmpty() }
				?: img?.attr("alt")?.trim()?.takeIf { it.isNotEmpty() }
				?: continue
			val cover = extractImageUrl(img, baseUrl)
			val statusText = card.selectFirst(".kb-status")?.text()?.trim()
			val state = parseState(statusText)
			result += Manga(
				id = generateUid(relUrl),
				title = title,
				altTitles = emptySet(),
				url = relUrl,
				publicUrl = toAbsoluteUrl(relUrl, baseUrl),
				rating = RATING_UNKNOWN,
				contentRating = null,
				coverUrl = cover,
				tags = emptySet(),
				state = state,
				authors = emptySet(),
				source = source,
			)
		}
		return result
	}

	internal fun parseDetails(manga: Manga, doc: Document, baseUrl: String): Manga {
		val title = doc.selectFirst("h1.title-detail")?.text()?.trim()?.takeIf { it.isNotEmpty() }
			?: manga.title
		val altTitleRaw = doc.selectFirst("ul.list-info li.othername p.col-xs-8")?.text()?.trim()
		val altTitles = altTitleRaw
			?.split(';', ',')
			?.map { it.trim() }
			?.filterTo(LinkedHashSet()) { it.isNotEmpty() && it != "-" && !it.equals(title, ignoreCase = true) }
			?: manga.altTitles

		val authorsRaw = doc.selectFirst("ul.list-info li.author p.col-xs-8")?.text()?.trim()
		val authors = authorsRaw
			?.split(',', ';')
			?.map { it.trim() }
			?.filterTo(LinkedHashSet()) {
				it.isNotEmpty() && it != "-" && !it.equals("updating", ignoreCase = true) && !it.equals("n/a", ignoreCase = true)
			}
			?: manga.authors

		val statusText = doc.selectFirst("ul.list-info li.status p.col-xs-8")?.text()?.trim()
		val state = parseState(statusText) ?: manga.state

		val tagLinks = doc.select("ul.list-info li.kind a[href*='genre='], a[href*='/search/manga?genre=']")
		val tags = LinkedHashSet<MangaTag>()
		for (a in tagLinks) {
			val tagTitle = a.text().trim()
			if (tagTitle.isEmpty()) continue
			val hrefUrl = a.absUrl("href").ifEmpty { a.attr("href") }
			val genreParam = hrefUrl.toHttpUrlOrNull()?.queryParameter("genre")?.trim()
				?: hrefUrl.substringAfter("genre=", "").substringBefore('&').trim()
			val key = genreParam.ifEmpty { tagTitle }
			tags += MangaTag(title = tagTitle, key = key, source = source)
		}

		val cover = extractImageUrl(doc.selectFirst("div.col-image img"), baseUrl) ?: manga.coverUrl
		val description = doc.selectFirst("div.detail-content div.desc-text")?.text()?.trim()
			?.takeIf { it.isNotEmpty() }
			?: doc.select("div.detail-content p").text().trim().takeIf { it.isNotEmpty() }

		val contentRating = if (tags.any {
				val t = it.title.lowercase(Locale.ROOT)
				t == "smut" || t == "adult" || t == "hentai" || t == "18+"
			}
		) {
			ContentRating.ADULT
		} else {
			manga.contentRating
		}

		val chapterLinks = doc.select("#nt_listchapter li a[href*='/chapter-'], div.list-chapter li a[href*='/chapter-']")
		val seenChapters = HashSet<String>()
		val parsedChapters = ArrayList<MangaChapter>(chapterLinks.size)
		for (a in chapterLinks) {
			val href = a.attr("href").trim()
			if (href.isEmpty()) continue
			val relChap = toRelativePath(href)
			if (!seenChapters.add(relChap)) continue
			val chapTitle = a.text().trim()
			val number = CHAPTER_NUM_REGEX.find(relChap)?.groupValues?.getOrNull(1)?.toFloatOrNull()
				?: CHAPTER_NUM_REGEX.find(chapTitle)?.groupValues?.getOrNull(1)?.toFloatOrNull()
				?: 0f
			val team = a.closest("li")?.attr("data-team")?.trim()?.takeIf { it.isNotEmpty() }
			parsedChapters += MangaChapter(
				id = generateUid(relChap),
				title = chapTitle.takeIf { it.isNotEmpty() },
				number = number,
				volume = 0,
				url = relChap,
				scanlator = team,
				uploadDate = 0L,
				branch = null,
				source = source,
			)
		}
		// Website renders newest chapter first; sort ascending by natural reversed order
		val orderedChapters = parsedChapters.asReversed().toList()

		return manga.copy(
			title = title,
			altTitles = altTitles,
			authors = authors,
			state = state,
			tags = if (tags.isEmpty()) manga.tags else tags,
			coverUrl = cover,
			description = description ?: manga.description,
			contentRating = contentRating,
			chapters = orderedChapters,
		)
	}

	internal fun parsePages(doc: Document, baseUrl: String): List<MangaPage> {
		val imgs = doc.select("div.page-chapter img, div.reading-detail img")
		val pages = ArrayList<MangaPage>(imgs.size)
		val seen = HashSet<String>()
		for (img in imgs) {
			val url = extractImageUrl(img, baseUrl) ?: continue
			if (url.contains("logo-komikbl", ignoreCase = true) || url.contains("icon-hot", ignoreCase = true)) {
				continue
			}
			if (!seen.add(url)) continue
			pages += MangaPage(
				id = generateUid(url),
				url = url,
				preview = null,
				source = source,
			)
		}
		return pages
	}

	private suspend fun fetchHtml(url: String): Document {
		val request = Request.Builder()
			.url(url)
			.headers(getRequestHeaders())
			.get()
			.build()
		val body = context.httpClient.newCall(request).await().use { response ->
			if (!response.isSuccessful) {
				throw IOException("HTTP ${response.code} for $url")
			}
			response.body?.string() ?: throw IOException("Empty response body for $url")
		}
		return Jsoup.parse(body, url)
	}

	private fun extractImageUrl(img: Element?, baseUrl: String): String? {
		if (img == null) return null
		val candidates = listOf(
			img.attr("data-original"),
			img.attr("data-src"),
			img.attr("src"),
		)
		for (raw in candidates) {
			val trimmed = raw.trim()
			if (trimmed.isEmpty() || trimmed.startsWith("data:") || trimmed.contains("first.webp", ignoreCase = true)) {
				continue
			}
			return toAbsoluteUrl(trimmed, baseUrl)
		}
		return null
	}

	private fun parseState(raw: String?): MangaState? {
		val s = raw?.lowercase(Locale.ROOT)?.trim() ?: return null
		return when {
			"selesai" in s || "completed" in s || "tamat" in s -> MangaState.FINISHED
			"ongoing" in s || "berjalan" in s -> MangaState.ONGOING
			else -> null
		}
	}

	private fun sortCode(order: SortOrder): String? = when (order) {
		SortOrder.POPULARITY -> "10"
		SortOrder.POPULARITY_MONTH -> "11"
		SortOrder.POPULARITY_WEEK -> "12"
		SortOrder.POPULARITY_TODAY -> "13"
		SortOrder.NEWEST -> "15"
		SortOrder.RATING -> "20"
		else -> null
	}

	private fun toRelativePath(raw: String): String {
		val parsed = raw.toHttpUrlOrNull()
		if (parsed != null) {
			val query = parsed.encodedQuery
			return if (query.isNullOrEmpty()) parsed.encodedPath else "${parsed.encodedPath}?$query"
		}
		return if (raw.startsWith('/')) raw else "/$raw"
	}

	private fun toAbsoluteUrl(raw: String, baseUrl: String): String {
		return when {
			raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true) -> raw
			raw.startsWith("//") -> "https:$raw"
			raw.startsWith("/") -> "${baseUrl.trimEnd('/')}$raw"
			else -> "${baseUrl.trimEnd('/')}/$raw"
		}
	}

	private fun generateUid(pathOrUrl: String): Long {
		var h = -0x340d631b7bdddcdbL
		val key = "${source.name}|$pathOrUrl"
		for (ch in key) {
			h = h xor ch.code.toLong()
			h *= 0x100000001b3L
		}
		return h
	}

	private companion object {

		const val PAGE_SIZE = 20
		val CHAPTER_NUM_REGEX = Regex("""(?i)chapter[-_\s]*(\d+(?:\.\d+)?)""")

		val DEFAULT_GENRES = listOf(
			"BL" to "BL",
			"Yaoi" to "Yaoi",
			"Yuri" to "Yuri",
			"Shounen Ai" to "Shounen",
			"Romance" to "Romance",
			"Drama" to "Drama",
			"Comedy" to "Comedy",
			"Fantasy" to "Fantasy",
			"School Life" to "School",
			"Slice of Life" to "Slice",
			"Supernatural" to "Supernatural",
			"Action" to "Action",
			"Psychological" to "Psychological",
			"Historical" to "Historical",
			"Adventure" to "Adventure",
			"Isekai" to "Isekai",
			"Smut" to "Smut",
			"Mature" to "Mature",
			"Adult" to "Adult",
		)
	}
}
