package org.koitharu.kotatsu.tracker.domain

import android.app.Activity
import android.app.Application
import dagger.Lazy
import org.koitharu.kotatsu.core.os.NetworkState
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.ui.DefaultActivityLifecycleCallbacks
import org.koitharu.kotatsu.tracker.work.TrackWorker
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Triggers a one-shot [TrackWorker] check when the app comes to the foreground,
 * subject to a 30-minute cooldown so quick app switches do not spam manga sources.
 */
@Singleton
class AppOpenTrackerTrigger internal constructor(
	private val isTrackerEnabled: () -> Boolean,
	private val isAutoOpenEnabled: () -> Boolean,
	private val hasTrackSources: () -> Boolean,
	private val isNetworkAllowed: () -> Boolean,
	private val getLastCheckAt: () -> Long,
	private val setLastCheckAt: (Long) -> Unit,
	private val enqueueCheck: () -> Unit,
	private val clock: () -> Long = System::currentTimeMillis,
) {

	@Inject
	constructor(
		settings: AppSettings,
		networkState: Lazy<NetworkState>,
		scheduler: TrackWorker.Scheduler,
	) : this(
		isTrackerEnabled = { settings.isTrackerEnabled },
		isAutoOpenEnabled = { settings.isTrackerAutoCheckOnOpenEnabled },
		hasTrackSources = { settings.trackSources.isNotEmpty() },
		isNetworkAllowed = {
			val net = networkState.get()
			net.isOnline() && (!settings.isTrackerWifiOnly || !net.isMetered())
		},
		getLastCheckAt = { settings.lastTrackerAutoCheckAt },
		setLastCheckAt = { settings.lastTrackerAutoCheckAt = it },
		enqueueCheck = { scheduler.startAutoCheck() },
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
		if (!isTrackerEnabled() || !isAutoOpenEnabled() || !hasTrackSources() || !isNetworkAllowed()) {
			return false
		}
		val now = clock()
		val last = getLastCheckAt()
		if (last > 0L && now - last < AUTO_CHECK_COOLDOWN_MS) {
			return false
		}
		setLastCheckAt(now)
		enqueueCheck()
		return true
	}

	companion object {

		const val AUTO_CHECK_COOLDOWN_MS = 30 * 60 * 1000L
	}
}
