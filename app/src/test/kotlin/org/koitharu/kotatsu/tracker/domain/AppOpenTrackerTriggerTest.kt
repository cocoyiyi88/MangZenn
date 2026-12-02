package org.koitharu.kotatsu.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppOpenTrackerTriggerTest {

	@Test
	fun `triggers on first foreground and respects 30-minute cooldown`() {
		var now = 1_000_000L
		var lastCheck = 0L
		var runs = 0

		val trigger = AppOpenTrackerTrigger(
			isTrackerEnabled = { true },
			isAutoOpenEnabled = { true },
			hasTrackSources = { true },
			isNetworkAllowed = { true },
			getLastCheckAt = { lastCheck },
			setLastCheckAt = { lastCheck = it },
			enqueueCheck = { runs++ },
			clock = { now },
		)

		assertTrue(trigger.onAppForegrounded())
		assertEquals(1, runs)
		assertEquals(1_000_000L, lastCheck)

		// 10 minutes later -> skipped due to cooldown
		now += 10 * 60 * 1000L
		assertFalse(trigger.onAppForegrounded())
		assertEquals(1, runs)

		// 29 minutes 59 seconds after first run -> still skipped
		now = 1_000_000L + AppOpenTrackerTrigger.AUTO_CHECK_COOLDOWN_MS - 1L
		assertFalse(trigger.onAppForegrounded())
		assertEquals(1, runs)

		// Exactly 30 minutes later -> triggers again
		now = 1_000_000L + AppOpenTrackerTrigger.AUTO_CHECK_COOLDOWN_MS
		assertTrue(trigger.onAppForegrounded())
		assertEquals(2, runs)
		assertEquals(now, lastCheck)
	}

	@Test
	fun `skips when tracker, auto-open, sources, or network are disabled`() {
		var trackerEnabled = true
		var autoOpenEnabled = true
		var hasSources = true
		var networkAllowed = true
		var runs = 0

		val trigger = AppOpenTrackerTrigger(
			isTrackerEnabled = { trackerEnabled },
			isAutoOpenEnabled = { autoOpenEnabled },
			hasTrackSources = { hasSources },
			isNetworkAllowed = { networkAllowed },
			getLastCheckAt = { 0L },
			setLastCheckAt = {},
			enqueueCheck = { runs++ },
			clock = { 5_000_000L },
		)

		trackerEnabled = false
		assertFalse(trigger.onAppForegrounded())
		trackerEnabled = true

		autoOpenEnabled = false
		assertFalse(trigger.onAppForegrounded())
		autoOpenEnabled = true

		hasSources = false
		assertFalse(trigger.onAppForegrounded())
		hasSources = true

		networkAllowed = false
		assertFalse(trigger.onAppForegrounded())
		networkAllowed = true

		assertEquals(0, runs)
		assertTrue(trigger.onAppForegrounded())
		assertEquals(1, runs)
	}
}
