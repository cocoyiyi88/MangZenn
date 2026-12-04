package org.koitharu.kotatsu.stats.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.activityViewModels
import com.google.android.material.chip.Chip
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.ui.sheet.BaseAdaptiveSheet
import org.koitharu.kotatsu.core.util.ShareHelper
import org.koitharu.kotatsu.core.util.ext.consume
import org.koitharu.kotatsu.core.util.ext.observe
import org.koitharu.kotatsu.core.util.ext.viewLifecycleScope
import org.koitharu.kotatsu.databinding.SheetStatsRecapBinding
import org.koitharu.kotatsu.stats.domain.StatsRecapData

@AndroidEntryPoint
class StatsRecapSheet : BaseAdaptiveSheet<SheetStatsRecapBinding>(), View.OnClickListener {

	private val viewModel by activityViewModels<StatsViewModel>()

	override fun onCreateViewBinding(
		inflater: LayoutInflater,
		container: ViewGroup?,
	) = SheetStatsRecapBinding.inflate(inflater, container, false)

	override fun onViewBindingCreated(
		binding: SheetStatsRecapBinding,
		savedInstanceState: Bundle?,
	) {
		super.onViewBindingCreated(binding, savedInstanceState)
		binding.buttonShareCard.setOnClickListener(this)
		viewModel.recapData.observe(viewLifecycleOwner, ::bindRecap)
	}

	override fun onApplyWindowInsets(v: View, insets: WindowInsetsCompat): WindowInsetsCompat {
		val typeMask = WindowInsetsCompat.Type.systemBars()
		viewBinding?.scrollView?.updatePadding(
			bottom = insets.getInsets(typeMask).bottom,
		)
		return insets.consume(v, typeMask, bottom = true)
	}

	private fun bindRecap(recap: StatsRecapData?) {
		val binding = viewBinding ?: return
		if (recap == null) {
			binding.buttonShareCard.isEnabled = false
			return
		}
		val ctx = binding.root.context
		binding.buttonShareCard.isEnabled = true
		binding.textSubtitle.text = buildString {
			append(ctx.getString(recap.period.titleResId))
			append("  •  ")
			append(ctx.getString(RecapCardRenderer.personaTitleRes(recap.persona)))
		}
		binding.textTime.text = RecapCardRenderer.formatDuration(ctx, recap.periodMinutes)
		binding.textPages.text = recap.periodPages.toString()
		binding.textStreakValue.text = ctx.getString(
			R.string.stats_streak_days_short,
			recap.streak.currentStreakDays,
		)
		binding.textTitlesCount.text = recap.uniqueTitlesCount.toString()

		binding.chipGroupGenres.removeAllViews()
		if (recap.topGenres.isEmpty()) {
			binding.chipGroupGenres.isVisible = false
			binding.textGenresEmpty.isVisible = true
		} else {
			binding.chipGroupGenres.isVisible = true
			binding.textGenresEmpty.isVisible = false
			for (genre in recap.topGenres) {
				val chip = Chip(ctx).apply {
					text = genre.title
					isCheckable = false
					isClickable = false
				}
				binding.chipGroupGenres.addView(chip)
			}
		}

		binding.textPeakRhythm.text = RecapCardRenderer.buildPeakSummary(ctx, recap)
		if (recap.topSourceTitle != null) {
			binding.textTopSource.text = ctx.getString(R.string.stats_favorite_source_pattern, recap.topSourceTitle)
			binding.textTopSource.isVisible = true
		} else {
			binding.textTopSource.isVisible = false
		}

		binding.textTopTitles.text = if (recap.topTitles.isEmpty()) {
			ctx.getString(R.string.empty_stats_text)
		} else {
			recap.topTitles.mapIndexed { index, record ->
				val title = record.manga?.title ?: ctx.getString(R.string.other_manga)
				"${index + 1}. $title"
			}.joinToString("\n")
		}
	}

	override fun onClick(v: View) {
		if (v.id == R.id.button_share_card) {
			val recap = viewModel.recapData.value ?: return
			val button = viewBinding?.buttonShareCard
			button?.isEnabled = false
			viewLifecycleScope.launch {
				try {
					val uri = RecapCardRenderer.renderToShareUri(requireContext(), recap)
					ShareHelper(requireContext()).shareImage(uri)
				} catch (ce: CancellationException) {
					throw ce
				} finally {
					button?.isEnabled = true
				}
			}
		}
	}

	companion object {
		private const val TAG = "StatsRecapSheet"

		fun show(fm: FragmentManager) {
			StatsRecapSheet().show(fm, TAG)
		}
	}
}
