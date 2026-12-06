package org.koitharu.kotatsu.core.parser.custom

import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaParser
import org.koitharu.kotatsu.parsers.ParsersBundle
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.config.MangaSourceConfig
import org.koitharu.kotatsu.parsers.model.ContentRating
import org.koitharu.kotatsu.parsers.model.ContentType
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaSource
import org.koitharu.kotatsu.parsers.model.MangaState
import org.koitharu.kotatsu.parsers.model.ParserMangaSource
import org.koitharu.kotatsu.parsers.model.RATING_UNKNOWN

class ShiroDoujinParserTest {

	private val source: ParserMangaSource = MangZennParsersBundle.SHIRO_DOUJIN_FALLBACK
	private val parser = ShiroDoujinParser(FakeLoaderContext(), source)

	@Test
	fun parseDetails_parsesModernZmangasReaderDom() {
		val html = """
			<html>
			<body>
				<h1 class="series-main-title">New Town Massage Bahasa Indonesia</h1>
				<div class="series-native-title">신도시 마사지, Masajes En La Nueva Ciudad</div>
				<div class="series-cover-card">
					<img src="https://i0.wp.com/link.shirolink.my.id/cdn-uploads/manga-images/n/new-town-massage-bahasa-indonesia/new-town-massage-bahasa-indonesia.jpg?resize=225,310" alt="New Town Massage Bahasa Indonesia">
				</div>
				<div class="series-synopsis">
					<h2>Synopsis</h2>
					<p>Teksturnya lembut dan montok, seperti puding… Ji Seongmin menjadi terapis pijat hanya agar dia bisa menyentuh wanita.</p>
				</div>
				<div class="series-meta-list">
					<div class="series-meta-item"><b>Type</b><span>Doujinshi</span></div>
					<div class="series-meta-item"><b>Status</b><span>Ongoing</span></div>
					<div class="series-meta-item"><b>Authors</b><span>Basasak, Secret Service</span></div>
				</div>
				<div class="series-genres">
					<b>Genres</b>
					<div>
						<a href="https://shirodoujin.com/genre/full-color/" rel="tag">Full Color</a>
						<a href="https://shirodoujin.com/genre/webtoon/" rel="tag">Webtoon</a>
					</div>
				</div>
				<div class="series-score-card"><strong>8.8</strong><span><i class="fa-solid fa-star"></i> Score</span></div>
				<ul data-chapter-list>
					<li data-reading-chapter="47576" data-chapter-number="38">
						<a href="https://shirodoujin.com/new-town-massage-bahasa-indonesia-chapter-38-bahasa-indonesia/" title="New Town Massage Bahasa Indonesia Chapter 38 Bahasa Indonesia">
							<strong>Chapter 38</strong>
							<span><i class="fa-regular fa-clock"></i> 1d ago</span>
						</a>
					</li>
					<li data-reading-chapter="12345" data-chapter-number="1">
						<a href="https://shirodoujin.com/new-town-massage-bahasa-indonesia-chapter-1-bahasa-indonesia/" title="New Town Massage Bahasa Indonesia Chapter 1 Bahasa Indonesia">
							<strong>Chapter 1</strong>
							<span><i class="fa-regular fa-clock"></i> 2mo ago</span>
						</a>
					</li>
				</ul>
			</body>
			</html>
		""".trimIndent()
		val doc = Jsoup.parse(html, "https://shirodoujin.com/")
		val seed = Manga(
			id = 1L,
			title = "Fallback",
			altTitles = emptySet(),
			url = "/series/new-town-massage-bahasa-indonesia/",
			publicUrl = "https://shirodoujin.com/series/new-town-massage-bahasa-indonesia/",
			rating = RATING_UNKNOWN,
			contentRating = null,
			coverUrl = null,
			tags = emptySet(),
			state = null,
			authors = emptySet(),
			source = source,
		)

		val details = parser.parseDetails(seed, doc, "https://shirodoujin.com")
		assertEquals("New Town Massage Bahasa Indonesia", details.title)
		assertEquals(setOf("신도시 마사지", "Masajes En La Nueva Ciudad"), details.altTitles)
		assertEquals(MangaState.ONGOING, details.state)
		assertEquals(setOf("Basasak", "Secret Service"), details.authors)
		assertTrue(details.description.orEmpty().contains("Ji Seongmin"))
		assertEquals(0.88f, details.rating, 0.001f)
		assertEquals(ContentRating.ADULT, details.contentRating)
		assertEquals(setOf("full-color", "webtoon"), details.tags.map { it.key }.toSet())

		val chapters = details.chapters.orEmpty()
		assertEquals(2, chapters.size)
		assertEquals(1f, chapters[0].number, 0.001f)
		assertEquals("Chapter 1", chapters[0].title)
		assertEquals(38f, chapters[1].number, 0.001f)
		assertEquals("Chapter 38", chapters[1].title)
		assertTrue(chapters[1].uploadDate > chapters[0].uploadDate)
	}

	@Test
	fun parsePages_extractsReaderAreaImagesAndIgnoresLogo() {
		val html = """
			<html>
			<body>
				<img src="https://link.shirolink.my.id/Untitled499_20220719065956.png" alt="ShiroDoujin">
				<div class="reader-area">
					<p>
						<img src="https://link.shirolink.my.id/cdn-uploads/manga-images/n/new-town-massage-bahasa-indonesia/chapter-1/1.jpeg">
						<img data-src="https://link.shirolink.my.id/cdn-uploads/manga-images/n/new-town-massage-bahasa-indonesia/chapter-1/2.jpeg">
					</p>
				</div>
			</body>
			</html>
		""".trimIndent()
		val doc = Jsoup.parse(html, "https://shirodoujin.com/")
		val pages = parser.parsePages(doc, "https://shirodoujin.com")
		assertEquals(2, pages.size)
		assertEquals(
			"https://link.shirolink.my.id/cdn-uploads/manga-images/n/new-town-massage-bahasa-indonesia/chapter-1/1.jpeg",
			pages[0].url,
		)
		assertEquals(
			"https://link.shirolink.my.id/cdn-uploads/manga-images/n/new-town-massage-bahasa-indonesia/chapter-1/2.jpeg",
			pages[1].url,
		)
	}

	@Test
	fun parseList_parsesFlexbox4Cards() {
		val html = """
			<html>
			<body>
				<div class="flexbox4 latest-grid">
					<div class="flexbox4-item" data-item-type="doujinshi">
						<div class="flexbox4-content">
							<a href="https://shirodoujin.com/series/new-town-massage-bahasa-indonesia/" title="New Town Massage Bahasa Indonesia">
								<div class="flexbox4-thumb">
									<img src="https://i0.wp.com/link.shirolink.my.id/cover.jpg?resize=225,310" alt="New Town Massage Bahasa Indonesia">
								</div>
							</a>
							<div class="flexbox4-side">
								<div class="title"><a href="https://shirodoujin.com/series/new-town-massage-bahasa-indonesia/">New Town Massage Bahasa Indonesia</a></div>
							</div>
						</div>
					</div>
				</div>
			</body>
			</html>
		""".trimIndent()
		val doc = Jsoup.parse(html, "https://shirodoujin.com/")
		val list = parser.parseList(doc, "https://shirodoujin.com")
		assertEquals(1, list.size)
		assertEquals("/series/new-town-massage-bahasa-indonesia/", list[0].url)
		assertEquals("New Town Massage Bahasa Indonesia", list[0].title)
		assertEquals("https://i0.wp.com/link.shirolink.my.id/cover.jpg?resize=225,310", list[0].coverUrl)
		assertEquals(ContentRating.ADULT, list[0].contentRating)
	}

	@Test
	fun bundleOverridesExistingUpstreamShiroDoujinSource() {
		val upstreamSource = MangZennParserSource(
			name = MangZennParsersBundle.SHIRO_DOUJIN_NAME,
			title = "ShiroDoujin",
			locale = "id",
			contentType = ContentType.DOUJINSHI,
			isBroken = false,
		)
		val fakeDelegate = object : ParsersBundle {
			override val apiVersion: Int = 1
			override val version: Long = 1L
			override val revision: String = "test"
			override val sources: List<ParserMangaSource> = listOf(upstreamSource)
			override fun findSource(name: String): ParserMangaSource? = sources.firstOrNull { it.name == name }
			override fun newParser(source: ParserMangaSource, context: MangaLoaderContext): MangaParser {
				error("Delegate parser must not be used when overridden")
			}

			override suspend fun resolveLink(context: MangaLoaderContext, link: HttpUrl): Manga? = null
		}
		val wrapped = MangZennParsersBundle.wrap(fakeDelegate)
		val resolved = wrapped.newParser(upstreamSource, FakeLoaderContext())
		assertTrue(resolved is ShiroDoujinParser)
	}

	private class FakeLoaderContext : MangaLoaderContext() {
		override val httpClient: OkHttpClient = OkHttpClient()
		override val cookieJar: CookieJar = CookieJar.NO_COOKIES
		override val parsers: ParsersBundle get() = error("unused")
		override fun getConfig(source: MangaSource): MangaSourceConfig = object : MangaSourceConfig {
			override fun <T> get(key: ConfigKey<T>): T = key.defaultValue
		}
		override fun getDefaultUserAgent(): String = "MangZennTest/1.0"
		override fun encodeBase64(data: ByteArray): String = ""
		override fun decodeBase64(data: String): ByteArray = ByteArray(0)
		override fun getPreferredLocales(): List<java.util.Locale> = listOf(java.util.Locale.ENGLISH)
		override suspend fun evaluateJs(script: String): String? = null
		override suspend fun evaluateJs(baseUrl: String, script: String, timeout: Long): String? = null
		override fun redrawImageResponse(response: okhttp3.Response, redraw: (org.koitharu.kotatsu.parsers.bitmap.Bitmap) -> org.koitharu.kotatsu.parsers.bitmap.Bitmap): okhttp3.Response = response
		override fun createBitmap(width: Int, height: Int): org.koitharu.kotatsu.parsers.bitmap.Bitmap = error("unused")
		override fun requestBrowserAction(parser: org.koitharu.kotatsu.parsers.MangaParser, url: String): Nothing = error("unused")
	}
}
