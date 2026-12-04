package org.koitharu.kotatsu.stats.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.stats.data.StatsEntity
import org.koitharu.kotatsu.stats.data.TagDurationStat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

class StatsRecapCalculatorTest {

	private val zone = ZoneOffset.UTC

	private fun epochAt(date: LocalDate, hour: Int = 14): Long {
		return date.atTime(hour, 0).toInstant(zone).toEpochMilli()
	}

	@Test
	fun computesCurrentStreakPreservingYesterdayBeforeTodaySession() {
		val today = LocalDate.of(2026, 12, 4)
		val sessions = listOf(
			StatsEntity(1L, epochAt(today.minusDays(4), 22), duration = 120_000L, pages = 10),
			StatsEntity(1L, epochAt(today.minusDays(2), 21), duration = 180_000L, pages = 12),
			StatsEntity(1L, epochAt(today.minusDays(1), 21), duration = 240_000L, pages = 15),
		)

		val summary = StatsRecapCalculator.computeStreakSummary(
			sessions = sessions,
			dailyGoalMinutes = 15,
			nowMs = epochAt(today, 9),
			zoneId = zone,
		)

		assertEquals(2, summary.currentStreakDays)
		assertEquals(2, summary.longestStreakDays)
		assertEquals(0, summary.todayMinutes)
		assertFalse(summary.isGoalMetToday)
	}

	@Test
	fun computesTodayGoalProgressLongestStreakAndIgnoresGlanceOpens() {
		val today = LocalDate.of(2026, 12, 4)
		val sessions = listOf(
			// Old 3-day streak
			StatsEntity(1L, epochAt(today.minusDays(12)), duration = 300_000L, pages = 15),
			StatsEntity(1L, epochAt(today.minusDays(11)), duration = 300_000L, pages = 15),
			StatsEntity(1L, epochAt(today.minusDays(10)), duration = 300_000L, pages = 15),
			// Sub-threshold 5-second accidental open on day -2 (ignored)
			StatsEntity(1L, epochAt(today.minusDays(2)), duration = 5_000L, pages = 0),
			// Yesterday + Today active
			StatsEntity(1L, epochAt(today.minusDays(1)), duration = 600_000L, pages = 20),
			StatsEntity(2L, epochAt(today), duration = 900_000L, pages = 30),
		)

		val summary = StatsRecapCalculator.computeStreakSummary(
			sessions = sessions,
			dailyGoalMinutes = 15,
			nowMs = epochAt(today, 18),
			zoneId = zone,
		)

		assertEquals(2, summary.currentStreakDays)
		assertEquals(3, summary.longestStreakDays)
		assertEquals(15, summary.todayMinutes)
		assertEquals(100, summary.goalProgressPercent)
		assertTrue(summary.isGoalMetToday)
		assertEquals(2, summary.weekActiveDays)
	}

	@Test
	fun buildsRecapWithPeakHourDayGenresAndPersona() {
		val saturdayNight = LocalDate.of(2026, 11, 28) // Saturday
		val sundayDay = LocalDate.of(2026, 11, 29)
		val nowMs = epochAt(sundayDay, 20)
		val sessions = listOf(
			StatsEntity(10L, epochAt(saturdayNight, 23), duration = 3_600_000L, pages = 120),
			StatsEntity(11L, epochAt(sundayDay, 15), duration = 600_000L, pages = 25),
		)
		val recap = StatsRecapCalculator.buildRecap(
			period = StatsPeriod.MONTH,
			allSessions = sessions,
			topTitles = emptyList(),
			topGenres = listOf(
				TagDurationStat("Yuri", 2_000_000L),
				TagDurationStat("Romance", 1_600_000L),
			),
			topSourceTitle = "KomikBL",
			dailyGoalMinutes = 20,
			nowMs = nowMs,
			zoneId = zone,
		)

		assertEquals(70, recap.periodMinutes)
		assertEquals(145, recap.periodPages)
		assertEquals(2, recap.uniqueTitlesCount)
		assertEquals(DayOfWeek.SATURDAY, recap.peakDayOfWeek)
		assertEquals(23, recap.peakHourOfDay)
		assertEquals(ReaderPersona.NIGHT_OWL, recap.persona)
		assertEquals(2, recap.topGenres.size)
	}
}
