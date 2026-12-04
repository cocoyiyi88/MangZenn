package org.koitharu.kotatsu.sync.domain

import android.app.Activity
import android.app.Application
import dagger.Lazy
import org.koitharu.kotatsu.core.os.NetworkState
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.ui.DefaultActivityLifecycleCallbacks
import org.koitharu.kotatsu.sync.work.CloudSyncWorker
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Triggers a light one-shot cloud sync when MangZenn comes to the foreground, subject to a
 * 20-minute cooldown so devices keep library progress fresh across Google Drive / WebDAV.
 */
@Singleton
class AppOpenCloudSyncTrigger internal constructor(
	private val isConfigured: () -> Boolean,
	private val isAutoSyncEnabled: () -> Boolean,
	private val isNetworkAllowed: () -> Boolean,
	private val getLastCheckAt: () -> Long,
	private val setLastCheckAt: (Long) -> Unit,
	private val enqueueSync: () -> Unit,
	private val clock: () -> Long = System::currentTimeMillis,
) {

	@Inject
	constructor(
		settings: AppSettings,
		networkState: Lazy<NetworkState>,
		controller: CloudSyncController,
		scheduler: CloudSyncWorker.Scheduler,
	) : this(
		isConfigured = { controller.isConfigured() },
		isAutoSyncEnabled = { settings.isCloudSyncAutoEnabled },
		isNetworkAllowed = {
			val net = networkState.get()
			net.isOnline() && (!settings.isCloudSyncWifiOnly || !net.isMetered())
		},
		getLastCheckAt = { settings.cloudSyncLastAutoCheckAt },
		setLastCheckAt = { settings.cloudSyncLastAutoCheckAt = it },
		enqueueSync = { scheduler.startNow() },
	)

	fun start(application: Application) {
		application.registerActivityLifecycleCallbacks(
			object : DefaultActivityLifecycleCallbacks {

				private var started = 0

				override fun onActivityStarted(activity: Activity) {
					if (started++ == 0) {
						onAppForegrounded()
					}
				}

				override fun onActivityStopped(activity: Activity) {
					started = (started - 1).coerceAtLeast(0)
				}
			},
		)
	}

	@Synchronized
	fun onAppForegrounded(): Boolean {
		if (!isConfigured() || !isAutoSyncEnabled() || !isNetworkAllowed()) {
			return false
		}
		val now = clock()
		val last = getLastCheckAt()
		if (last > 0L && now - last < AUTO_SYNC_COOLDOWN_MS) {
			return false
		}
		setLastCheckAt(now)
		enqueueSync()
		return true
	}

	companion object {
		const val AUTO_SYNC_COOLDOWN_MS = 20L * 60L * 1000L
	}
}
