package org.koitharu.kotatsu.sync.domain

import org.koitharu.kotatsu.history.data.HistoryEntity
import org.koitharu.kotatsu.stats.data.StatsEntity

/**
 * Pure timestamp-aware conflict resolution helpers used when merging cloud snapshots so newer
 * local reading progress, explicit deletions, and reading sessions are never lost.
 */
object SyncMergeResolver {

	fun shouldApplyRemoteHistory(local: HistoryEntity?, remoteUpdatedAt: Long): Boolean {
		if (local == null) return true
		val localTombstoneOrUpdate = maxOf(local.updatedAt, local.deletedAt)
		return remoteUpdatedAt > localTombstoneOrUpdate
	}

	fun mergeStatsEntity(local: StatsEntity?, remote: StatsEntity): StatsEntity {
		if (local == null) return remote
		return StatsEntity(
			mangaId = local.mangaId,
			startedAt = local.startedAt,
			duration = maxOf(local.duration, remote.duration),
			pages = maxOf(local.pages, remote.pages),
		)
	}
}
