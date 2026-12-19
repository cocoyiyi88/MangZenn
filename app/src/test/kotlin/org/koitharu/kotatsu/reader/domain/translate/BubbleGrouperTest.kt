package org.koitharu.kotatsu.reader.domain.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BubbleGrouperTest {

	@Test
	fun mergesMultiLineHorizontalBubbleAndFixesHyphenation() {
		val lines = listOf(
			OcrLine("Are you re-", BubbleRect(100, 100, 260, 130)),
			OcrLine("ally going", BubbleRect(105, 136, 255, 166)),
			OcrLine("alone tonight?", BubbleRect(98, 172, 264, 202)),
		)
		val blocks = BubbleGrouper.group(lines, viewportWidth = 1080, viewportHeight = 1920)
		assertEquals(1, blocks.size)
		assertEquals("Are you really going alone tonight?", blocks.first().sourceText)
		assertFalse(blocks.first().isVertical)
	}

	@Test
	fun keepsSeparateSideBySideBubblesDistinct() {
		val lines = listOf(
			OcrLine("Wait for me!", BubbleRect(60, 120, 240, 154)),
			OcrLine("Hurry up then!", BubbleRect(560, 124, 760, 158)),
		)
		val blocks = BubbleGrouper.group(lines, viewportWidth = 1080, viewportHeight = 1920)
		assertEquals(2, blocks.size)
		assertEquals("Wait for me!", blocks[0].sourceText)
		assertEquals("Hurry up then!", blocks[1].sourceText)
	}

	@Test
	fun groupsVerticalJapaneseColumnsRightToLeft() {
		val lines = listOf(
			OcrLine("なんだと", BubbleRect(680, 140, 716, 300)),
			OcrLine("おい待て", BubbleRect(732, 138, 768, 302)),
		)
		val blocks = BubbleGrouper.group(lines, viewportWidth = 1080, viewportHeight = 1920)
		assertEquals(1, blocks.size)
		assertTrue(blocks.first().isVertical)
		assertEquals("おい待てなんだと", blocks.first().sourceText)
	}

	@Test
	fun filtersSlantedSfxAndStrayDigitsWhenEnabled() {
		val lines = listOf(
			OcrLine("BOOM!", BubbleRect(120, 400, 320, 460), angle = 38f),
			OcrLine("A", BubbleRect(40, 40, 62, 62), angle = 0f),
			OcrLine("42", BubbleRect(980, 1800, 1020, 1825), angle = 0f),
			OcrLine("Let's go!", BubbleRect(300, 200, 480, 232), angle = 0f),
		)
		val filtered = BubbleGrouper.group(lines, viewportWidth = 1080, viewportHeight = 1920, filterSfx = true)
		assertEquals(1, filtered.size)
		assertEquals("Let's go!", filtered.first().sourceText)

		val unfiltered = BubbleGrouper.group(lines, viewportWidth = 1080, viewportHeight = 1920, filterSfx = false)
		assertEquals(4, unfiltered.size)
	}
}
