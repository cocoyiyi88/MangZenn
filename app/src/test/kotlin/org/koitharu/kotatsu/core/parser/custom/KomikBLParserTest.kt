package org.koitharu.kotatsu.core.parser.custom

import okhttp3.Headers
import okhttp3.OkHttpClient
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.koitharu.kotatsu.core.network.cookies.MutableCookieJar
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.ParsersBundle
import org.koitharu.kotatsu.parsers.bitmap.Bitmap
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.config.MangaSourceConfig
import org.koitharu.kotatsu.parsers.model.ContentRating
import org.koitharu.kotatsu.parsers.model.ContentType
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaSource
import org.koitharu.kotatsu.parsers.model.MangaState
import org.koitharu.kotatsu.parsers.model.RATING_UNKNOWN
import java.util.Locale

class KomikBLParserTest {

	private class FakeConfig : MangaSourceConfig {
		override fun <T> get(key: ConfigKey<T>): T = key.defaultValue
	}

	private class FakeContext : MangaLoaderContext() {
		override val httpClient: OkHttpClient = OkHttpClient()
		override val cookieJar: MutableCookieJar
			get() = throw UnsupportedOperationException()
		override val parsers: ParsersBundle
			get() = throw UnsupportedOperationException()
		override suspend fun evaluateJs(script: String): String? = null
		override suspend fun evaluateJs(baseUrl: String, script: String, timeout: Long): String? = null
		override fun getDefaultUserAgent(): String = "TestAgent"
		override fun getConfig(source: MangaSource): MangaSourceConfig = FakeConfig()
		override fun encodeBase64(data: ByteArray): String = ""
		override fun decodeBase64(data: String): ByteArray = ByteArray(0)
		override fun getPreferredLocales(): List<Locale> = listOf(Locale.ENGLISH)
		override fun redrawImageResponse(
			response: okhttp3.Response,
			redraw: (Bitmap) -> Bitmap,
		): okhttp3.Response = response
		override fun createBitmap(width: Int, height: Int): Bitmap {
			throw UnsupportedOperationException()
		}
	}

	private val source = MangZennParserSource(
		name = "KOMIKBL",
		title = "KomikBL",
		locale = "id",
		contentType = ContentType.MANHWA,
	)

	private val parser = KomikBLParser(FakeContext(), source)

	@Test
	fun `parseList extracts manga cards from listing HTML`() {
		val html = """
			<div class="items">
			  <div class="item">
			    <figure class="clearfix">
			      <div class="image">
			        <a href="https://komikbl.com/manga/eighteens-bed" title="Eighteen's Bed">
			          <img alt="Eighteen's Bed" class="lazy" data-original="https://pawmanga.org/covers/eighteens-bed.webp" src="/public/assets/images/first.webp">
			          <span class="kb-status kb-status--ongoing">Ongoing</span>
			        </a>
			      </div>
			      <figcaption><h3><a href="https://komikbl.com/manga/eighteens-bed">Eighteen's Bed</a></h3></figcaption>
			    </figure>
			  </div>
			  <article class="item">
			    <figure class="clearfix">
			      <div class="image">
			        <a href="https://komikbl.com/manga/bloom-yuri" title="Bloom Yuri">
			          <img alt="Bloom Yuri" src="https://pawmanga.org/covers/bloom-yuri.webp">
			          <span class="kb-status kb-status--completed">Selesai</span>
			        </a>
			      </div>
			    </figure>
			  </article>
			</div>
		""".trimIndent()

		val doc = Jsoup.parse(html, "https://komikbl.com/search/manga")
		val list = parser.parseList(doc, "https://komikbl.com")

		assertEquals(2, list.size)
		assertEquals("Eighteen's Bed", list[0].title)
		assertEquals("/manga/eighteens-bed", list[0].url)
		assertEquals("https://pawmanga.org/covers/eighteens-bed.webp", list[0].coverUrl)
		assertEquals(MangaState.ONGOING, list[0].state)

		assertEquals("Bloom Yuri", list[1].title)
		assertEquals(MangaState.FINISHED, list[1].state)
	}

	@Test
	fun `parseDetails extracts metadata tags and ascending chapters`() {
		val html = """
			<h1 class="title-detail">Eighteen's Bed</h1>
			<div class="col-image col-xs-4"><img alt="Eighteen's Bed" src="https://pawmanga.org/covers/eighteens-bed.webp"></div>
			<ul class="list-info">
			  <li class="othername row"><p class="col-xs-4 name">Other name</p><p class="col-xs-8">18's Bed, Ranjang 18</p></li>
			  <li class="author row"><p class="col-xs-4 name">Penulis</p><p class="col-xs-8">Cheongdam, Munseullo</p></li>
			  <li class="row status"><p class="col-xs-4 name">Status</p><p class="col-xs-8"><span class="kb-status">Ongoing</span></p></li>
			  <li class="kind row"><p class="col-xs-4 name">Genre</p><p class="col-xs-8">
			    <a href="https://komikbl.com/search/manga?genre=BL">BL</a> -
			    <a href="https://komikbl.com/search/manga?genre=Yaoi">Yaoi</a> -
			    <a href="https://komikbl.com/search/manga?genre=Smut">Smut</a>
			  </p></li>
			</ul>
			<div class="detail-content">
			  <h3 class="list-title">Deskripsi</h3>
			  <div class="desc-text">Sinopsis singkat komik.</div>
			</div>
			<div class="has-teams list-chapter" id="nt_listchapter">
			  <nav><ul>
			    <li class="row"><div class="chapter col-xs-8"><a href="https://komikbl.com/manga/eighteens-bed/chapter-2">Chapter 2</a></div></li>
			    <li class="has-team row" data-team="CTeam"><div class="chapter col-xs-8"><a href="https://komikbl.com/manga/eighteens-bed/chapter-1">Chapter 1</a></div></li>
			  </ul></nav>
			</div>
		""".trimIndent()

		val seed = Manga(
			id = 1L,
			title = "Eighteen's Bed",
			altTitles = emptySet(),
			url = "/manga/eighteens-bed",
			publicUrl = "https://komikbl.com/manga/eighteens-bed",
			rating = RATING_UNKNOWN,
			contentRating = null,
			coverUrl = null,
			tags = emptySet(),
			state = null,
			authors = emptySet(),
			source = source,
		)

		val doc = Jsoup.parse(html, "https://komikbl.com/manga/eighteens-bed")
		val details = parser.parseDetails(seed, doc, "https://komikbl.com")

		assertEquals(setOf("18's Bed", "Ranjang 18"), details.altTitles)
		assertEquals(setOf("Cheongdam", "Munseullo"), details.authors)
		assertEquals(MangaState.ONGOING, details.state)
		assertEquals(ContentRating.ADULT, details.contentRating)
		assertEquals(setOf("BL", "Yaoi", "Smut"), details.tags.mapTo(HashSet()) { it.title })
		assertEquals("Sinopsis singkat komik.", details.description)
		val chapters = details.chapters
		assertNotNull(chapters)
		assertEquals(2, chapters!!.size)
		assertEquals("/manga/eighteens-bed/chapter-1", chapters[0].url)
		assertEquals(1f, chapters[0].number, 0.01f)
		assertEquals("CTeam", chapters[0].scanlator)
		assertEquals("/manga/eighteens-bed/chapter-2", chapters[1].url)
		assertEquals(2f, chapters[1].number, 0.01f)
	}

	@Test
	fun `parsePages extracts chapter images filtering placeholders`() {
		val html = """
			<div class="page-chapter" id="page_1"><img src="/public/assets/images/first.webp" data-original="https://pawmanga.org/eighteens-bed/chapter-70/1.webp"></div>
			<div class="page-chapter" id="page_2"><img src="https://pawmanga.org/eighteens-bed/chapter-70/2.webp"></div>
		""".trimIndent()

		val doc = Jsoup.parse(html, "https://komikbl.com/manga/eighteens-bed/chapter-70")
		val pages = parser.parsePages(doc, "https://komikbl.com")

		assertEquals(2, pages.size)
		assertEquals("https://pawmanga.org/eighteens-bed/chapter-70/1.webp", pages[0].url)
		assertEquals("https://pawmanga.org/eighteens-bed/chapter-70/2.webp", pages[1].url)
	}
}
