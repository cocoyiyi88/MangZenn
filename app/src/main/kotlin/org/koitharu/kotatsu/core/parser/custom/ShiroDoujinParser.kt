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
import org.koitharu.kotatsu.parsers.model.ContentType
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
import org.koitharu.kotatsu.parsers.util.generateUid
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.EnumSet
import java.util.Locale

/**
 * Custom parser override for ShiroDoujin (`shirodoujin.com`) supporting both the current
 * `ZMangasReader` WordPress theme selectors (`div.series-synopsis`, `div.series-meta-list`,
 * `ul[data-chapter-list] li`, `div.flexbox4-item`) and legacy `ZManga` fallbacks.
 */
@OptIn(InternalParsersApi::class)
class ShiroDoujinParser(
	private val context: MangaLoaderContext,
	override val source: ParserMangaSource,
) : MangaParser {

	override val availableSortOrders: Set<SortOrder> = EnumSet.of(
		SortOrder.UPDATED,
		SortOrder.POPULARITY,
		SortOrder.NEWEST,
		SortOrder.RATING,
		SortOrder.ALPHABETICAL,
		SortOrder.ALPHABETICAL_DESC,
	)

	@Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
	override val searchQueryCapabilities: MangaSearchQueryCapabilities = MangaSearchQueryCapabilities(
		SearchCapability(SearchableField.TITLE_NAME, setOf(QueryCriteria.Match::class), false),
		SearchCapability(SearchableField.TAG, setOf(QueryCriteria.Include::class), true),
		SearchCapability(SearchableField.STATE, setOf(QueryCriteria.Include::class), false),
		SearchCapability(SearchableField.CONTENT_TYPE, setOf(QueryCriteria.Include::class), false),
	)

	override val filterCapabilities: MangaListFilterCapabilities = MangaListFilterCapabilities(
		isMultipleTagsSupported = true,
		isSearchSupported = true,
		isSearchWithFiltersSupported = true,
	)

	override val config: MangaSourceConfig by lazy { context.getConfig(source) }

	override val authorizationProvider: MangaParserAuthProvider? = null

	override val configKeyDomain: ConfigKey.Domain = ConfigKey.Domain("shirodoujin.com")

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
		val types = EnumSet.noneOf(ContentType::class.java)
		for (criterion in query.criteria) {
			when (criterion) {
				is QueryCriteria.Match -> if (criterion.field == SearchableField.TITLE_NAME) {
					text = criterion.value?.toString()
				}
				is QueryCriteria.Include<*> -> when (criterion.field) {
					SearchableField.TAG -> criterion.values.filterIsInstance<MangaTag>().forEach(tags::add)
					SearchableField.STATE -> criterion.values.filterIsInstance<MangaState>().forEach(states::add)
					SearchableField.CONTENT_TYPE -> criterion.values.filterIsInstance<ContentType>().forEach(types::add)
					else -> Unit
				}
				else -> Unit
			}
		}
		return getList(
			offset = query.offset,
			order = query.order ?: SortOrder.UPDATED,
			filter = MangaListFilter(query = text, tags = tags, states = states, types = types),
		)
	}

	override suspend fun getList(offset: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
		val page = if (offset <= 0) 1 else (offset / PAGE_SIZE) + 1
		if (offset > 0 && page <= 1) {
			return emptyList()
		}
		val baseUrl = "https://$domain"
		val queryText = filter.query?.trim().orEmpty()
		val useWpSearch = queryText.isNotEmpty() &&
			filter.tags.isEmpty() &&
			filter.states.isEmpty() &&
			filter.types.isEmpty()

		val url = if (useWpSearch) {
			val path = if (page > 1) "$baseUrl/page/$page/" else "$baseUrl/"
			path.toHttpUrl().newBuilder()
				.addQueryParameter("s", queryText)
				.build()
				.toString()
		} else {
			val path = if (page > 1) "$baseUrl/advanced-search/page/$page/" else "$baseUrl/advanced-search/"
			val builder = path.toHttpUrl().newBuilder()
			sortParam(order)?.let { builder.addQueryParameter("order", it) }
			if (queryText.isNotEmpty()) {
				builder.addQueryParameter("title", queryText)
			}
			val statusParam = when {
				MangaState.ONGOING in filter.states -> "ongoing"
				MangaState.FINISHED in filter.states -> "completed"
				else -> null
			}
			statusParam?.let { builder.addQueryParameter("status", it) }
			val typeParam = when {
				ContentType.MANGA in filter.types -> "Manga"
				ContentType.MANHWA in filter.types -> "Manhwa"
				ContentType.MANHUA in filter.types -> "Manhua"
				ContentType.ONE_SHOT in filter.types -> "One-shot"
				ContentType.DOUJINSHI in filter.types -> "Doujinshi"
				else -> null
			}
			typeParam?.let { builder.addQueryParameter("type", it) }
			for (tag in filter.tags) {
				builder.addQueryParameter("genre[]", tag.key)
			}
			builder.build().toString()
		}

		val doc = fetchHtmlOrNullOn404(url) ?: return emptyList()
		if (page > 1 && doc.selectFirst(".pagination a[href], .nav-links a[href], a.page-numbers[href]") == null) {
			return emptyList()
		}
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

	override suspend fun getPageUrl(page: MangaPage): String = toAbsoluteUrl(page.url, "https://$domain")

	override suspend fun getFilterOptions(): MangaListFilterOptions {
		val baseUrl = "https://$domain"
		val fetchedTags = runCatching {
			fetchHtml("$baseUrl/advanced-search/")
		}.getOrNull()?.let(::parseTagsFromAdvancedSearch)

		val tags = if (!fetchedTags.isNullOrEmpty()) {
			fetchedTags
		} else {
			DEFAULT_GENRES.mapTo(LinkedHashSet(DEFAULT_GENRES.size)) { (title, key) ->
				MangaTag(title = title, key = key, source = source)
			}
		}
		return MangaListFilterOptions(
			availableTags = tags,
			availableStates = EnumSet.of(MangaState.ONGOING, MangaState.FINISHED),
			availableContentTypes = EnumSet.of(
				ContentType.MANGA,
				ContentType.MANHWA,
				ContentType.MANHUA,
				ContentType.ONE_SHOT,
				ContentType.DOUJINSHI,
			),
		)
	}

	override suspend fun getFavicons(): Favicons {
		return Favicons(
			favicons = listOf(Favicon("https://$domain/favicon.ico", 64, "icon")),
			referer = "https://$domain/",
		)
	}

	override suspend fun getRelatedManga(seed: Manga): List<Manga> = emptyList()

	suspend fun resolveLink(link: HttpUrl): Manga? {
		val segments = link.pathSegments.filter { it.isNotBlank() }
		val seriesIndex = segments.indexOf("series")
		if (seriesIndex < 0 || seriesIndex + 1 >= segments.size) {
			return null
		}
		val slug = segments[seriesIndex + 1]
		val relUrl = "/series/$slug/"
		val baseUrl = "https://$domain"
		val placeholder = Manga(
			id = generateUid(relUrl),
			title = slug.replace('-', ' ').replaceFirstChar { it.titlecase(Locale.ROOT) },
			altTitles = emptySet(),
			url = relUrl,
			publicUrl = "$baseUrl$relUrl",
			rating = RATING_UNKNOWN,
			contentRating = ContentRating.ADULT,
			coverUrl = null,
			tags = emptySet(),
			state = null,
			authors = emptySet(),
			source = source,
		)
		return getDetails(placeholder)
	}

	internal fun parseList(doc: Document, baseUrl: String): List<Manga> {
		val cards = doc.select("div.flexbox4-item, div.flexbox2-item")
		val seenUrls = HashSet<String>()
		val result = ArrayList<Manga>(cards.size)
		for (card in cards) {
			val link = card.selectFirst("div.flexbox4-content > a[href], div.flexbox4-side .title a[href], div.flexbox2-content > a[href], a[href*='/series/']")
				?: card.selectFirst("a[href]")
				?: continue
			val rawHref = link.attr("href").trim()
			if (rawHref.isEmpty()) continue
			val relUrl = toRelativePath(rawHref)
			if (relUrl == "/" || !seenUrls.add(relUrl)) continue

			val img = card.selectFirst("div.flexbox4-thumb img, div.flexbox2-thumb img, img")
			val title = card.selectFirst("div.flexbox4-side .title a, div.flexbox2-title span:not(.studio)")
				?.text()?.trim()?.takeIf { it.isNotEmpty() }
				?: link.attr("title").trim().takeIf { it.isNotEmpty() }
				?: img?.attr("alt")?.trim()?.takeIf { it.isNotEmpty() }
				?: continue
			val cover = extractImageUrl(img, baseUrl)
			val rating = card.selectFirst("div.info div.score, .score")?.ownText()?.trim()?.toFloatOrNull()
				?.let { (it / 10f).coerceIn(0f, 1f) }
				?: RATING_UNKNOWN

			result += Manga(
				id = generateUid(relUrl),
				title = title,
				altTitles = emptySet(),
				url = relUrl,
				publicUrl = toAbsoluteUrl(relUrl, baseUrl),
				rating = rating,
				contentRating = ContentRating.ADULT,
				coverUrl = cover,
				tags = emptySet(),
				state = null,
				authors = emptySet(),
				source = source,
			)
		}
		return result
	}

	internal fun parseDetails(manga: Manga, doc: Document, baseUrl: String): Manga {
		val title = doc.selectFirst("h1.series-main-title, div.series-titlex h1, h1.entry-title")
			?.text()?.trim()?.takeIf { it.isNotEmpty() }
			?: manga.title

		val altRaw = doc.selectFirst("div.series-native-title, div.series-infolist li:contains(Alt) span, div.series-titlex span")
			?.text()?.trim()
		val altTitles = altRaw
			?.split(',', ';')
			?.map { it.trim() }
			?.filterTo(LinkedHashSet()) {
				it.isNotEmpty() && it != "-" && !it.equals(title, ignoreCase = true)
			}
			?: manga.altTitles

		var parsedState: MangaState? = null
		val parsedAuthors = LinkedHashSet<String>()
		for (item in doc.select("div.series-meta-list div.series-meta-item")) {
			val label = item.selectFirst("b")?.text()?.trim()?.lowercase(Locale.ROOT).orEmpty()
			val value = item.selectFirst("span")?.text()?.trim().orEmpty()
			if (value.isEmpty()) continue
			when {
				"status" in label -> parsedState = parseState(value) ?: parsedState
				"author" in label -> value.split(',', ';')
					.map { it.trim() }
					.filterTo(parsedAuthors) {
						it.isNotEmpty() && it != "-" && !it.equals("updating", ignoreCase = true) && !it.equals("n/a", ignoreCase = true)
					}
			}
		}
		if (parsedState == null) {
			parsedState = parseState(doc.selectFirst("span.status")?.text())
		}
		if (parsedAuthors.isEmpty()) {
			doc.selectFirst("div.series-infolist li:contains(Author) span")?.text()
				?.split(',', ';')
				?.map { it.trim() }
				?.filterTo(parsedAuthors) {
					it.isNotEmpty() && it != "-" && !it.equals("updating", ignoreCase = true) && !it.equals("n/a", ignoreCase = true)
				}
		}

		val synopsisEl = doc.selectFirst("div.series-synopsis, div.series-synops")
		val description = synopsisEl?.let { el ->
			val paragraphs = el.select("p").mapNotNull { p -> p.text().trim().takeIf { it.isNotEmpty() } }
			if (paragraphs.isNotEmpty()) {
				paragraphs.joinToString("\n\n")
			} else {
				el.text().removePrefix("Synopsis").trim().takeIf { it.isNotEmpty() }
			}
		} ?: manga.description

		val cover = extractImageUrl(doc.selectFirst("div.series-cover-card img, div.series-thumb img"), baseUrl)
			?: manga.coverUrl

		val rating = doc.selectFirst("div.series-score-card strong, div.series-star-score")
			?.text()?.trim()?.toFloatOrNull()
			?.let { (it / 10f).coerceIn(0f, 1f) }
			?: manga.rating

		val tags = LinkedHashSet<MangaTag>()
		for (a in doc.select("div.series-genres a[href]")) {
			val tagTitle = a.text().trim()
			if (tagTitle.isEmpty()) continue
			val key = extractGenreSlug(a.attr("href"))
				?: tagTitle.lowercase(Locale.ROOT).replace(' ', '-')
			tags += MangaTag(title = tagTitle, key = key, source = source)
		}

		val chapterItems = doc.select("ul[data-chapter-list] li, ul.series-chapterlist li")
		val seenChapters = HashSet<String>()
		val chapters = ArrayList<MangaChapter>(chapterItems.size)
		for (li in chapterItems.asReversed()) {
			val a = li.selectFirst("a[href]") ?: continue
			val rawHref = a.attr("href").trim()
			if (rawHref.isEmpty()) continue
			val relChap = toRelativePath(rawHref)
			if (!seenChapters.add(relChap)) continue

			val chapTitle = a.selectFirst("strong")?.text()?.trim()?.takeIf { it.isNotEmpty() }
				?: a.selectFirst(".flexch-infoz span:not(.date)")?.ownText()?.trim()?.takeIf { it.isNotEmpty() }
				?: a.attr("title").trim().takeIf { it.isNotEmpty() }
				?: a.ownText().trim().takeIf { it.isNotEmpty() }

			val number = li.attr("data-chapter-number").trim().toFloatOrNull()
				?: chapTitle?.let { CHAPTER_NUM_REGEX.find(it)?.groupValues?.getOrNull(1)?.toFloatOrNull() }
				?: CHAPTER_NUM_REGEX.find(relChap)?.groupValues?.getOrNull(1)?.toFloatOrNull()
				?: 0f

			val dateText = li.selectFirst("span.date, a > span")?.text()?.trim()
			val uploadDate = parseChapterDate(dateText)

			chapters += MangaChapter(
				id = generateUid(relChap),
				title = chapTitle,
				number = number,
				volume = 0,
				url = relChap,
				scanlator = null,
				uploadDate = uploadDate,
				branch = null,
				source = source,
			)
		}

		return manga.copy(
			title = title,
			altTitles = altTitles,
			authors = if (parsedAuthors.isEmpty()) manga.authors else parsedAuthors,
			state = parsedState ?: manga.state,
			rating = rating,
			contentRating = ContentRating.ADULT,
			coverUrl = cover,
			tags = if (tags.isEmpty()) manga.tags else tags,
			description = description,
			chapters = chapters,
		)
	}

	internal fun parsePages(doc: Document, baseUrl: String): List<MangaPage> {
		val imgs = doc.select("div.reader-area img, #readerarea img")
		val pages = ArrayList<MangaPage>(imgs.size)
		val seen = HashSet<String>()
		for (img in imgs) {
			val url = extractImageUrl(img, baseUrl) ?: continue
			if (url.contains("Untitled499", ignoreCase = true) || url.contains("logo", ignoreCase = true)) {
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

	internal fun parseTagsFromAdvancedSearch(doc: Document): Set<MangaTag> {
		val tags = LinkedHashSet<MangaTag>()
		for (label in doc.select(".advanced-genre-options label, tr.gnrx div.custom-control")) {
			val key = label.selectFirst("input[name='genre[]'], input[type='checkbox']")?.attr("value")?.trim()
				?.takeIf { it.isNotEmpty() } ?: continue
			val title = label.selectFirst("span, label")?.text()?.trim()?.takeIf { it.isNotEmpty() }
				?: label.text().trim().takeIf { it.isNotEmpty() }
				?: continue
			tags += MangaTag(title = title, key = key, source = source)
		}
		return tags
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

	private suspend fun fetchHtmlOrNullOn404(url: String): Document? {
		val request = Request.Builder()
			.url(url)
			.headers(getRequestHeaders())
			.get()
			.build()
		return context.httpClient.newCall(request).await().use { response ->
			if (response.code == 404) {
				return@use null
			}
			if (!response.isSuccessful) {
				throw IOException("HTTP ${response.code} for $url")
			}
			val body = response.body?.string() ?: throw IOException("Empty response body for $url")
			Jsoup.parse(body, url)
		}
	}

	private fun extractImageUrl(img: Element?, baseUrl: String): String? {
		if (img == null) return null
		val candidates = listOf(
			img.attr("data-lazy-src"),
			img.attr("data-original"),
			img.attr("data-src"),
			img.attr("src"),
		)
		for (raw in candidates) {
			val trimmed = raw.trim()
			if (trimmed.isEmpty() || trimmed.startsWith("data:")) {
				continue
			}
			return toAbsoluteUrl(trimmed, baseUrl)
		}
		return null
	}

	private fun parseState(raw: String?): MangaState? {
		val s = raw?.lowercase(Locale.ROOT)?.trim() ?: return null
		return when {
			"completed" in s || "tamat" in s || "selesai" in s || "end" == s -> MangaState.FINISHED
			"ongoing" in s || "on going" in s || "berjalan" in s -> MangaState.ONGOING
			else -> null
		}
	}

	private fun sortParam(order: SortOrder): String? = when (order) {
		SortOrder.POPULARITY -> "popular"
		SortOrder.UPDATED -> "update"
		SortOrder.ALPHABETICAL -> "title"
		SortOrder.ALPHABETICAL_DESC -> "titlereverse"
		SortOrder.NEWEST -> "latest"
		SortOrder.RATING -> "rating"
		else -> null
	}

	private fun parseChapterDate(raw: String?, nowMillis: Long = System.currentTimeMillis()): Long {
		val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return 0L
		val lower = text.lowercase(Locale.ROOT)
		if (lower == "today" || lower == "hari ini" || lower == "just now") {
			return nowMillis
		}
		if (lower == "yesterday" || lower == "kemarin") {
			return nowMillis - DAY_MS
		}
		RELATIVE_COMPACT_REGEX.find(lower)?.let { match ->
			val amount = match.groupValues[1].toLongOrNull() ?: return 0L
			val unit = match.groupValues[2]
			val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
			when {
				unit.startsWith("s") -> cal.add(Calendar.SECOND, -amount.toInt())
				unit.startsWith("mi") || unit == "m" -> cal.add(Calendar.MINUTE, -amount.toInt())
				unit.startsWith("h") -> cal.add(Calendar.HOUR_OF_DAY, -amount.toInt())
				unit.startsWith("d") -> cal.add(Calendar.DAY_OF_YEAR, -amount.toInt())
				unit.startsWith("w") -> cal.add(Calendar.WEEK_OF_YEAR, -amount.toInt())
				unit.startsWith("mo") -> cal.add(Calendar.MONTH, -amount.toInt())
				unit.startsWith("y") -> cal.add(Calendar.YEAR, -amount.toInt())
			}
			return cal.timeInMillis
		}
		val cleaned = text.replace(ORDINAL_SUFFIX_REGEX, "$1")
		return runCatching {
			SimpleDateFormat("MMMM d, yyyy", Locale.ENGLISH).parse(cleaned)?.time ?: 0L
		}.getOrDefault(0L)
	}

	private fun extractGenreSlug(href: String): String? {
		val parsed = href.toHttpUrlOrNull()
		val segments = parsed?.pathSegments?.filter { it.isNotBlank() }
			?: href.trim('/').split('/').filter { it.isNotEmpty() }
		val genreIndex = segments.indexOf("genre")
		return if (genreIndex >= 0 && genreIndex + 1 < segments.size) {
			segments[genreIndex + 1].trim().takeIf { it.isNotEmpty() }
		} else {
			segments.lastOrNull()?.trim()?.takeIf { it.isNotEmpty() }
		}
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

	private companion object {
		const val PAGE_SIZE = 24
		const val DAY_MS = 24L * 60L * 60L * 1000L
		val CHAPTER_NUM_REGEX = Regex("""(?i)chapter[-_\s]*(\d+(?:\.\d+)?)""")
		val RELATIVE_COMPACT_REGEX = Regex("""(\d+)\s*(mo|mi|min|mins|minute|minutes|s|sec|secs|second|seconds|h|hr|hrs|hour|hours|d|day|days|w|wk|wks|week|weeks|month|months|y|yr|yrs|year|years|m)\b""")
		val ORDINAL_SUFFIX_REGEX = Regex("""(\d+)(?:st|nd|rd|th)""")

		val DEFAULT_GENRES = listOf(
			"Adult" to "adult",
			"Ahegao" to "ahegao",
			"Big Breast" to "big-breast",
			"Doujinshi" to "doujinshi",
			"Femdom" to "femdom",
			"Full Color" to "full-color",
			"Harem" to "harem",
			"Milf" to "milf",
			"NTR" to "ntr",
			"Romance" to "romance",
			"Schoolgirl" to "schoolgirl",
			"Story Arc" to "story-arc",
			"Uncensored" to "uncensored",
			"Webtoon" to "webtoon",
			"Yuri" to "yuri",
		)
	}
}
