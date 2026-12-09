package org.koitharu.kotatsu.reader.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.core.model.TestMangaSource
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.RATING_UNKNOWN

class ChapterMatcherTest {

	@Test
	fun matchesByExactNumberDespiteBranchAndVolumeMismatch() {
		val target = chapter(id = 1L, number = 42f, volume = 5, branch = "Official", title = "Vol. 5 Ch. 42")
		val candidates = listOf(
			chapter(id = 10L, number = 41f, volume = 0, branch = null, title = "Chapter 41"),
			chapter(id = 11L, number = 42f, volume = 0, branch = "IndoScan", title = "Bab 42"),
			chapter(id = 12L, number = 43f, volume = 0, branch = "IndoScan", title = "Bab 43"),
		)

		val match = ChapterMatcher.findMatchingChapter(target, candidates)
		assertEquals(11L, match?.id)
	}

	@Test
	fun extractsDecimalChapterNumberFromTitleWhenZero() {
		val target = chapter(id = 2L, number = 0f, volume = 0, branch = null, title = "Chapter 12.5: Side Story")
		val candidates = listOf(
			chapter(id = 20L, number = 12f, volume = 0, branch = null, title = "Chapter 12"),
			chapter(id = 21L, number = 12.5f, volume = 0, branch = null, title = "Bab 12.5"),
		)

		val match = ChapterMatcher.findMatchingChapter(target, candidates)
		assertEquals(21L, match?.id)
	}

	@Test
	fun matchesOneShotByNormalizedTitleAndRejectsWrongChapter() {
		val target = chapter(id = 3L, number = 0f, volume = 0, branch = null, title = "Prologue [Colored]")
		val candidates = listOf(
			chapter(id = 30L, number = 1f, volume = 0, branch = null, title = "Chapter 1"),
			chapter(id = 31L, number = 0f, volume = 0, branch = null, title = "Prologue"),
		)
		assertEquals(31L, ChapterMatcher.findMatchingChapter(target, candidates)?.id)

		val missingTarget = chapter(id = 4L, number = 999f, volume = 0, branch = null, title = "Chapter 999")
		assertNull(ChapterMatcher.findMatchingChapter(missingTarget, candidates))
	}

	@Test
	fun detectsSameMangaAcrossBracketedEditionsAndAltTitles() {
		val seed = manga("Solo Leveling (Official)", setOf("Na Honjaman Level Up"))
		val matchingMain = manga("Solo Leveling [ID]", emptySet())
		val matchingAlt = manga("Only I Level Up", setOf("Na Honjaman Level-Up"))
		val unrelated = manga("Solo Farming In The Tower", emptySet())

		assertTrue(ChapterMatcher.isLikelySameManga(seed, matchingMain))
		assertTrue(ChapterMatcher.isLikelySameManga(seed, matchingAlt))
		assertFalse(ChapterMatcher.isLikelySameManga(seed, unrelated))
	}

	@Test
	fun stripsIndonesiaEditionSuffixesAndBuildsCleanQueries() {
		val suffixed = manga(
			"New Town Massage Bahasa Indonesia",
			setOf("신도시 마사지", "New Town Massage Sub Indo"),
		)
		val mirror = manga("New Town Massage", emptySet())

		assertEquals("New Town Massage", ChapterMatcher.stripEditionSuffixes(suffixed.title))
		assertTrue(ChapterMatcher.isLikelySameManga(suffixed, mirror))

		val queries = ChapterMatcher.buildSearchQueries(suffixed)
		assertEquals("New Town Massage", queries.first())
		assertTrue(queries.contains("New Town Massage Bahasa Indonesia"))
	}

	@Test
	fun matchesMultiTitleWithDifferentLeadingArticlesAndSplitsSearchQueries() {
		val seed = manga("The Wealthy Girl", emptySet())
		val komikindoMirror = manga("A Wealthy Girl, A Rich Lady", emptySet())
		val unrelatedShort = manga("The Cat", emptySet())
		val otherShort = manga("A Cat", emptySet())

		assertTrue(ChapterMatcher.isLikelySameManga(seed, komikindoMirror))
		assertFalse(ChapterMatcher.isLikelySameManga(unrelatedShort, otherShort))

		val queries = ChapterMatcher.buildSearchQueries(
			manga = seed,
			extraTitles = listOf("부자 아가씨", "A Wealthy Girl, A Rich Lady"),
		)
		assertEquals("The Wealthy Girl", queries.first())
		assertTrue(queries.contains("A Wealthy Girl"))
		assertTrue(queries.contains("A Rich Lady"))
		assertTrue(queries.indexOf("A Rich Lady") < queries.indexOf("부자 아가씨"))
		assertTrue(queries.size <= 6)
	}

	private fun chapter(
		id: Long,
		number: Float,
		volume: Int,
		branch: String?,
		title: String,
	) = MangaChapter(
		id = id,
		title = title,
		number = number,
		volume = volume,
		url = "/ch/$id",
		scanlator = null,
		uploadDate = 0L,
		branch = branch,
		source = TestMangaSource,
	)

	private fun manga(title: String, altTitles: Set<String>) = Manga(
		id = title.hashCode().toLong(),
		title = title,
		altTitles = altTitles,
		url = "/manga/$title",
		publicUrl = "https://example.com/$title",
		rating = RATING_UNKNOWN,
		contentRating = null,
		coverUrl = null,
		tags = emptySet(),
		state = null,
		authors = emptySet(),
		source = TestMangaSource,
	)
}
