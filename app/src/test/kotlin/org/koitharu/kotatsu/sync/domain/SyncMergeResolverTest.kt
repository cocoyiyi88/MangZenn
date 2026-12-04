package org.koitharu.kotatsu.sync.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.history.data.HistoryEntity
import org.koitharu.kotatsu.stats.data.StatsEntity

class SyncMergeResolverTest {

	@Test
	fun preservesNewerLocalProgressAndTombstones() {
		assertTrue(SyncMergeResolver.shouldApplyRemoteHistory(local = null, remoteUpdatedAt = 1_000L))

		val localActive = HistoryEntity(
			mangaId = 1L,
			createdAt = 100L,
			updatedAt = 5_000L,
			chapterId = 50L,
			page = 3,
			scroll = 0f,
			percent = 0.8f,
			deletedAt = 0L,
			chaptersCount = 60,
		)
		assertFalse(SyncMergeResolver.shouldApplyRemoteHistory(localActive, remoteUpdatedAt = 4_999L))
		assertFalse(SyncMergeResolver.shouldApplyRemoteHistory(localActive, remoteUpdatedAt = 5_000L))
		assertTrue(SyncMergeResolver.shouldApplyRemoteHistory(localActive, remoteUpdatedAt = 5_001L))

		val localDeleted = localActive.copy(deletedAt = 8_000L)
		assertFalse(SyncMergeResolver.shouldApplyRemoteHistory(localDeleted, remoteUpdatedAt = 7_500L))
		assertTrue(SyncMergeResolver.shouldApplyRemoteHistory(localDeleted, remoteUpdatedAt = 8_500L))
	}

	@Test
	fun mergesStatsByKeepingLargerDurationAndPageCount() {
		val local = StatsEntity(mangaId = 7L, startedAt = 1234L, duration = 60_000L, pages = 12)
		val remote = StatsEntity(mangaId = 7L, startedAt = 1234L, duration = 90_000L, pages = 10)
		val merged = SyncMergeResolver.mergeStatsEntity(local, remote)

		assertEquals(90_000L, merged.duration)
		assertEquals(12, merged.pages)
	}
}
