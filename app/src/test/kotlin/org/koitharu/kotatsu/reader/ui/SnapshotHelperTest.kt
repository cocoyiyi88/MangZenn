package org.koitharu.kotatsu.reader.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotHelperTest {

	@Test
	fun `buildSnapshotFileName formats integer chapter and page cleanly`() {
		val name = SnapshotHelper.buildSnapshotFileName(
			mangaTitle = "Solo Leveling",
			chapterNumber = 12f,
			pageNumber = 5,
			timestampMillis = 1_700_000_000_000L,
		)
		assertTrue(name.startsWith("Solo_Leveling-Ch12-P5_"))
		assertTrue(name.endsWith(".png"))
	}

	@Test
	fun `buildSnapshotFileName preserves fractional chapter and strips illegal filename chars`() {
		val name = SnapshotHelper.buildSnapshotFileName(
			mangaTitle = "Title/With:Bad*Chars?",
			chapterNumber = 12.5f,
			pageNumber = 1,
			timestampMillis = 1_700_000_000_000L,
		)
		assertTrue(name.contains("-Ch12.5-P1_"))
		assertTrue(!name.contains('/'))
		assertTrue(!name.contains(':'))
		assertTrue(!name.contains('*'))
		assertTrue(!name.contains('?'))
	}

	@Test
	fun `buildSnapshotFileName handles missing metadata with Manga fallback`() {
		val name = SnapshotHelper.buildSnapshotFileName(
			mangaTitle = "   ",
			chapterNumber = null,
			pageNumber = null,
			timestampMillis = 1_700_000_000_000L,
		)
		assertEquals(25, name.length)
		assertTrue(name.startsWith("Manga_"))
		assertTrue(name.endsWith(".png"))
	}
}
