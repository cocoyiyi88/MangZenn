package org.koitharu.kotatsu.sync.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import androidx.work.WorkerParameters
import androidx.work.await
import dagger.Reusable
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.util.ext.awaitUniqueWorkInfoByName
import org.koitharu.kotatsu.core.util.ext.printStackTraceDebug
import org.koitharu.kotatsu.settings.work.PeriodicWorkScheduler
import org.koitharu.kotatsu.sync.domain.CloudSyncController
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltWorker
class CloudSyncWorker @AssistedInject constructor(
	@Assisted context: Context,
	@Assisted workerParams: WorkerParameters,
	private val controller: CloudSyncController,
) : CoroutineWorker(context, workerParams) {

	override suspend fun doWork(): Result {
		if (!controller.isConfigured()) {
			return Result.success()
		}
		return try {
			controller.syncNow()
			Result.success()
		} catch (e: CancellationException) {
			throw e
		} catch (e: IOException) {
			e.printStackTraceDebug()
			if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
		} catch (e: Throwable) {
			e.printStackTraceDebug()
			Result.failure()
		}
	}

	@Reusable
	class Scheduler @Inject constructor(
		private val workManager: WorkManager,
		private val settings: AppSettings,
		private val controller: CloudSyncController,
	) : PeriodicWorkScheduler {

		override suspend fun schedule() {
			val hours = settings.cloudSyncPeriodHours
			if (!settings.isCloudSyncAutoEnabled || !controller.isConfigured() || hours <= 0) {
				unschedule()
				return
			}
			val request = PeriodicWorkRequestBuilder<CloudSyncWorker>(hours.toLong(), TimeUnit.HOURS)
				.setConstraints(createConstraints())
				.addTag(TAG)
				.setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.MINUTES)
				.build()
			workManager
				.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.UPDATE, request)
				.await()
		}

		override suspend fun unschedule() {
			workManager
				.cancelUniqueWork(TAG)
				.await()
		}

		override suspend fun isScheduled(): Boolean {
			return workManager
				.awaitUniqueWorkInfoByName(TAG)
				.any { !it.state.isFinished }
		}

		fun startNow(expedited: Boolean = true) {
			if (!controller.isConfigured()) return
			val builder = OneTimeWorkRequestBuilder<CloudSyncWorker>()
				.setConstraints(createConstraints())
				.addTag(TAG_ONESHOT)
			if (expedited) {
				builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
			}
			workManager.enqueueUniqueWork(TAG_ONESHOT, ExistingWorkPolicy.KEEP, builder.build())
		}

		fun observeIsRunning(): Flow<Boolean> {
			val query = WorkQuery.Builder.fromTags(listOf(TAG, TAG_ONESHOT)).build()
			return workManager.getWorkInfosFlow(query)
				.map { works -> works.any { it.state == WorkInfo.State.RUNNING } }
		}

		private fun createConstraints(): Constraints = Constraints.Builder()
			.setRequiredNetworkType(
				if (settings.isCloudSyncWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED,
			)
			.build()
	}

	private companion object {
		const val TAG = "cloud_sync"
		const val TAG_ONESHOT = "cloud_sync_oneshot"
		const val MAX_RETRIES = 3
	}
}
