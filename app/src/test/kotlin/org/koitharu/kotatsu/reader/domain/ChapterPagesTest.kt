package org.koitharu.kotatsu.reader.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.core.model.TestMangaSource
import org.koitharu.kotatsu.reader.ui.pager.ReaderPage
import kotlin.random.Random

class ChapterPagesTest {

	@Test
	fun getChaptersSize() {
		val pages = ChapterPages()
		pages.addFirst(1L, List(12) { page(1L) })
		pages.addFirst(2L, List(17) { page(2L) })
		assertEquals(2, pages.chaptersSize)
	}

	@Test
	fun removeFirst() {
		val pages = ChapterPages()
		pages.addLast(1L, List(12) { page(1L) })
		pages.addLast(2L, List(17) { page(2L) })
		pages.addLast(4L, List(2) { page(4L) })
		pages.removeFirst()
		assertEquals(2, pages.chaptersSize)
		assertEquals(17 + 2, pages.size)
	}

	@Test
	fun removeLast() {
		val pages = ChapterPages()
		pages.addLast(1L, List(12) { page(1L) })
		pages.addLast(2L, List(17) { page(2L) })
		pages.addLast(4L, List(2) { page(4L) })
		pages.removeLast()
		assertEquals(2, pages.chaptersSize)
		assertEquals(12 + 17, pages.size)
	}

	@Test
	fun clear() {
		val pages = ChapterPages()
		pages.addLast(1L, List(12) { page(1L) })
		pages.addLast(2L, List(17) { page(2L) })
		pages.addLast(4L, List(2) { page(4L) })
		pages.clear()
		assertEquals(0, pages.chaptersSize)
		assertEquals(0, pages.size)
		assertEquals(0, pages.size(1L))
		assertEquals(0, pages.size(2L))
		assertEquals(0, pages.size(4L))
	}

	@Test
	fun subList() {
		val pages = ChapterPages()
		pages.addLast(1L, List(12) { page(1L) })
		pages.addLast(2L, List(17) { page(2L) })
		pages.addFirst(4L, List(2) { page(4L) })
		val subList = pages.subList(2L)
		assertEquals(17, subList.size)
		assertEquals(2L, subList.first().chapterId)
		assertEquals(2L, subList.last().chapterId)
		assertTrue(subList.all { it.chapterId == 2L })
		assertEquals(subList.size, pages.size(2L))
	}

	@Test
	fun replaceShrinksAndGrowsMiddleChapterWhileKeepingNeighborRangesIntact() {
		val pages = ChapterPages()
		pages.addLast(100L, makePages(chapterId = 100L, count = 10, idOffset = 1_000L))
		pages.addLast(200L, makePages(chapterId = 200L, count = 16, idOffset = 2_000L))
		pages.addLast(300L, makePages(chapterId = 300L, count = 8, idOffset = 3_000L))

		assertEquals(34, pages.size)
		assertEquals(16, pages.size(200L))

		val shrunk = makePages(chapterId = 200L, count = 14, idOffset = 20_000L)
		assertTrue(pages.replace(200L, shrunk))
		assertEquals(32, pages.size)
		assertEquals(10, pages.size(100L))
		assertEquals(14, pages.size(200L))
		assertEquals(8, pages.size(300L))
		assertEquals(1_000L, pages.subList(100L).first().id)
		assertEquals(20_000L, pages.subList(200L).first().id)
		assertEquals(20_013L, pages.subList(200L).last().id)
		assertEquals(3_000L, pages.subList(300L).first().id)
		assertEquals(3_007L, pages.subList(300L).last().id)

		val grown = makePages(chapterId = 200L, count = 122, idOffset = 200_000L)
		assertTrue(pages.replace(200L, grown))
		assertEquals(140, pages.size)
		assertEquals(10, pages.size(100L))
		assertEquals(122, pages.size(200L))
		assertEquals(8, pages.size(300L))
		assertEquals(1_009L, pages.subList(100L).last().id)
		assertEquals(200_000L, pages.subList(200L).first().id)
		assertEquals(200_121L, pages.subList(200L).last().id)
		assertEquals(3_000L, pages.subList(300L).first().id)
		assertEquals(3_007L, pages.subList(300L).last().id)

		assertFalse(pages.replace(999L, shrunk))
		assertFalse(pages.replace(200L, emptyList()))
	}

	private fun makePages(chapterId: Long, count: Int, idOffset: Long): List<ReaderPage> =
		List(count) { index ->
			ReaderPage(
				id = idOffset + index,
				url = "https://mirror.example/ch/$chapterId/$index.webp",
				preview = null,
				chapterId = chapterId,
				index = index,
				source = TestMangaSource,
			)
		}

	private fun page(chapterId: Long) = ReaderPage(
		id = Random.nextLong(),
		url = "http://localhost",
		preview = null,
		chapterId = chapterId,
		index = Random.nextInt(),
		source = TestMangaSource,
	)
}
