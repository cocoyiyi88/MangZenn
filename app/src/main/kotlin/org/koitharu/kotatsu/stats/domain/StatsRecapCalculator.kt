package org.koitharu.kotatsu.stats.domain

import org.koitharu.kotatsu.stats.data.StatsEntity
import org.koitharu.kotatsu.stats.data.TagDurationStat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

enum class ReaderPersona {
	NIGHT_OWL,
	DAILY_FINISHER,
	MARATHON_READER,
	GENRE_EXPLORER,
	CASUAL_READER,
}

data class StatsStreakSummary(
	val currentStreakDays: Int,
	val longestStreakDays: Int,
	val todayMinutes: Int,
	val todayPages: Int,
	val dailyGoalMinutes: Int,
	val weekActiveDays: Int,
	val totalMinutesAllTime: Int,
	val totalPagesAllTime: Int,
) {
	val isGoalMetToday: Boolean
		get() = dailyGoalMinutes > 0 && todayMinutes >= dailyGoalMinutes

	val goalProgressPercent: Int
		get() = if (dailyGoalMinutes <= 0) 0 else ((todayMinutes * 100) / dailyGoalMinutes).coerceIn(0, 100)
}

data class StatsRecapData(
	val period: StatsPeriod,
	val streak: StatsStreakSummary,
	val periodMinutes: Int,
	val periodPages: Int,
	val uniqueTitlesCount: Int,
	val peakDayOfWeek: DayOfWeek?,
	val peakHourOfDay: Int?,
	val topGenres: List<TagDurationStat>,
	val topSourceTitle: String?,
	val topTitles: List<StatsRecord>,
	val persona: ReaderPersona,
)

/**
 * Pure domain calculator for reading streaks, daily reading goal progress, and MangZenn Recap
 * summaries across sessions, genres, and sources.
 */
object StatsRecapCalculator {

	private const val MIN_ACTIVE_DAY_DURATION_MS = 60_000L
	private const val MIN_ACTIVE_DAY_PAGES = 2

	private data class DayAggregate(
		var durationMs: Long = 0L,
		var pages: Int = 0,
	) {
		val isMeaningful: Boolean
			get() = durationMs >= MIN_ACTIVE_DAY_DURATION_MS || pages >= MIN_ACTIVE_DAY_PAGES
	}

	fun computeStreakSummary(
		sessions: List<StatsEntity>,
		dailyGoalMinutes: Int,
		nowMs: Long = System.currentTimeMillis(),
		zoneId: ZoneId = ZoneId.systemDefault(),
	): StatsStreakSummary {
		val normalizedGoal = dailyGoalMinutes.coerceAtLeast(0)
		val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
		val yesterday = today.minusDays(1)
		val byDay = HashMap<LocalDate, DayAggregate>()
		var totalDuration = 0L
		var totalPages = 0

		for (session in sessions) {
			if (session.startedAt <= 0L) continue
			val day = Instant.ofEpochMilli(session.startedAt).atZone(zoneId).toLocalDate()
			val agg = byDay.getOrPut(day) { DayAggregate() }
			val safeDuration = session.duration.coerceAtLeast(0L)
			val safePages = session.pages.coerceAtLeast(0)
			agg.durationMs += safeDuration
			agg.pages += safePages
			totalDuration += safeDuration
			totalPages += safePages
		}

		val activeDays = byDay.filterValues { it.isMeaningful }.keys.toSortedSet()
		var currentStreak = 0
		var cursor = when {
			today in activeDays -> today
			yesterday in activeDays -> yesterday
			else -> null
		}
		while (cursor != null && cursor in activeDays) {
			currentStreak++
			cursor = cursor.minusDays(1)
		}

		var longestStreak = 0
		var run = 0
		var prevDay: LocalDate? = null
		for (day in activeDays) {
			run = if (prevDay != null && day == prevDay.plusDays(1)) run + 1 else 1
			if (run > longestStreak) longestStreak = run
			prevDay = day
		}

		val todayAgg = byDay[today]
		val weekStart = today.minusDays(6)
		val weekActiveDays = activeDays.count { !it.isBefore(weekStart) && !it.isAfter(today) }

		return StatsStreakSummary(
			currentStreakDays = currentStreak,
			longestStreakDays = maxOf(longestStreak, currentStreak),
			todayMinutes = TimeUnit.MILLISECONDS.toMinutes(todayAgg?.durationMs ?: 0L).toInt(),
			todayPages = todayAgg?.pages ?: 0,
			dailyGoalMinutes = normalizedGoal,
			weekActiveDays = weekActiveDays,
			totalMinutesAllTime = TimeUnit.MILLISECONDS.toMinutes(totalDuration).toInt(),
			totalPagesAllTime = totalPages,
		)
	}

	fun buildRecap(
		period: StatsPeriod,
		allSessions: List<StatsEntity>,
		topTitles: List<StatsRecord>,
		topGenres: List<TagDurationStat>,
		topSourceTitle: String?,
		dailyGoalMinutes: Int,
		nowMs: Long = System.currentTimeMillis(),
		zoneId: ZoneId = ZoneId.systemDefault(),
	): StatsRecapData {
		val fromEpochMs = if (period == StatsPeriod.ALL) {
			0L
		} else {
			nowMs - TimeUnit.DAYS.toMillis(period.days.toLong())
		}
		val periodSessions = allSessions.filter { it.startedAt >= fromEpochMs }
		val streak = computeStreakSummary(allSessions, dailyGoalMinutes, nowMs, zoneId)

		var periodDurationMs = 0L
		var periodPages = 0
		val uniqueMangaIds = HashSet<Long>()
		val durationByDayOfWeek = HashMap<DayOfWeek, Long>()
		val durationByHour = LongArray(24)

		for (session in periodSessions) {
			val safeDuration = session.duration.coerceAtLeast(0L)
			val safePages = session.pages.coerceAtLeast(0)
			periodDurationMs += safeDuration
			periodPages += safePages
			uniqueMangaIds.add(session.mangaId)
			val zoned = Instant.ofEpochMilli(session.startedAt).atZone(zoneId)
			val weight = if (safeDuration > 0L) safeDuration else (safePages * 15_000L)
			durationByDayOfWeek[zoned.dayOfWeek] = (durationByDayOfWeek[zoned.dayOfWeek] ?: 0L) + weight
			durationByHour[zoned.hour] += weight
		}

		val peakDay = durationByDayOfWeek.maxByOrNull { it.value }?.key
		val peakHour = durationByHour.indices.maxByOrNull { durationByHour[it] }
			?.takeIf { durationByHour[it] > 0L }
		val periodMinutes = TimeUnit.MILLISECONDS.toMinutes(periodDurationMs).toInt()
		val filteredTitles = topTitles.filter { it.manga != null }.take(3)
		val persona = determinePersona(
			peakHour = peakHour,
			currentStreak = streak.currentStreakDays,
			periodMinutes = periodMinutes,
			periodPages = periodPages,
			genresCount = topGenres.size,
		)

		return StatsRecapData(
			period = period,
			streak = streak,
			periodMinutes = periodMinutes,
			periodPages = periodPages,
			uniqueTitlesCount = uniqueMangaIds.size,
			peakDayOfWeek = peakDay,
			peakHourOfDay = peakHour,
			topGenres = topGenres.take(3),
			topSourceTitle = topSourceTitle,
			topTitles = filteredTitles,
			persona = persona,
		)
	}

	fun determinePersona(
		peakHour: Int?,
		currentStreak: Int,
		periodMinutes: Int,
		periodPages: Int,
		genresCount: Int,
	): ReaderPersona = when {
		peakHour != null && (peakHour >= 21 || peakHour <= 4) -> ReaderPersona.NIGHT_OWL
		currentStreak >= 7 -> ReaderPersona.DAILY_FINISHER
		periodMinutes >= 300 || periodPages >= 500 -> ReaderPersona.MARATHON_READER
		genresCount >= 3 -> ReaderPersona.GENRE_EXPLORER
		else -> ReaderPersona.CASUAL_READER
	}
}
