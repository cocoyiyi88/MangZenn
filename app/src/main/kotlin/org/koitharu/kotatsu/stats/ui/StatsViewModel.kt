package org.koitharu.kotatsu.stats.ui

import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.take
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.prefs.observeAsFlow
import org.koitharu.kotatsu.core.model.FavouriteCategory
import org.koitharu.kotatsu.core.ui.BaseViewModel
import org.koitharu.kotatsu.core.ui.util.ReversibleAction
import org.koitharu.kotatsu.core.util.ext.MutableEventFlow
import org.koitharu.kotatsu.core.util.ext.call
import org.koitharu.kotatsu.favourites.domain.FavouritesRepository
import org.koitharu.kotatsu.stats.data.StatsRepository
import org.koitharu.kotatsu.stats.domain.StatsPeriod
import org.koitharu.kotatsu.stats.domain.StatsRecapData
import org.koitharu.kotatsu.stats.domain.StatsRecord
import org.koitharu.kotatsu.stats.domain.StatsStreakSummary
import javax.inject.Inject

@HiltViewModel
class StatsViewModel @Inject constructor(
	private val repository: StatsRepository,
	private val settings: AppSettings,
	favouritesRepository: FavouritesRepository,
) : BaseViewModel() {

	val period = MutableStateFlow(StatsPeriod.WEEK)
	val onActionDone = MutableEventFlow<ReversibleAction>()
	val selectedCategories = MutableStateFlow<Set<Long>>(emptySet())
	val favoriteCategories = favouritesRepository.observeCategories()
		.take(1)

	val readingStats = MutableStateFlow<List<StatsRecord>>(emptyList())
	val streakSummary = MutableStateFlow<StatsStreakSummary?>(null)
	val recapData = MutableStateFlow<StatsRecapData?>(null)

	init {
		launchJob(Dispatchers.Default) {
			combine(
				period,
				selectedCategories,
				settings.observeAsFlow(AppSettings.KEY_STATS_DAILY_GOAL_MINUTES) { statsDailyGoalMinutes },
			) { p, cats, _ -> p to cats }
				.collectLatest { (p, cats) ->
					val (stats, streak, recap) = withLoading {
						val s = repository.getReadingStats(p, cats)
						val st = repository.getStreakSummary()
						val rc = repository.getRecapData(p, cats)
						Triple(s, st, rc)
					}
					readingStats.value = stats
					streakSummary.value = streak
					recapData.value = recap
				}
		}
	}

	fun setCategoryChecked(category: FavouriteCategory, checked: Boolean) {
		val snapshot = selectedCategories.value.toMutableSet()
		if (checked) {
			snapshot.add(category.id)
		} else {
			snapshot.remove(category.id)
		}
		selectedCategories.value = snapshot
	}

	fun setDailyGoalMinutes(minutes: Int) {
		settings.statsDailyGoalMinutes = minutes
	}

	fun clearStats() {
		launchLoadingJob(Dispatchers.Default) {
			repository.clearStats()
			readingStats.value = emptyList()
			streakSummary.value = repository.getStreakSummary()
			recapData.value = repository.getRecapData(period.value, selectedCategories.value)
			onActionDone.call(ReversibleAction(R.string.stats_cleared, null))
		}
	}
}
