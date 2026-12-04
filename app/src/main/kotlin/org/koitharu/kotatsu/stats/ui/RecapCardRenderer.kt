package org.koitharu.kotatsu.stats.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import org.koitharu.kotatsu.BuildConfig
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.util.ext.use
import org.koitharu.kotatsu.stats.domain.ReaderPersona
import org.koitharu.kotatsu.stats.domain.StatsRecapData
import java.io.File
import java.time.format.TextStyle
import java.util.Locale

/**
 * Renders an off-screen 1080x1350 MangZenn Recap card PNG and returns a shareable FileProvider Uri.
 */
object RecapCardRenderer {

	private const val CARD_WIDTH = 1080
	private const val CARD_HEIGHT = 1350
	private const val PADDING = 72f

	suspend fun renderToShareUri(
		context: Context,
		recap: StatsRecapData,
	): Uri = runInterruptible(Dispatchers.IO) {
		val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
		try {
			drawCard(context, Canvas(bitmap), recap)
			val dir = File(context.cacheDir, "recap").apply { mkdirs() }
			val outFile = File(dir, "mangzenn-recap.png")
			outFile.outputStream().use { stream ->
				bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
				stream.flush()
			}
			FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.files", outFile)
		} finally {
			bitmap.recycle()
		}
	}

	private fun drawCard(context: Context, canvas: Canvas, recap: StatsRecapData) {
		val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
			shader = LinearGradient(
				0f,
				0f,
				CARD_WIDTH.toFloat(),
				CARD_HEIGHT.toFloat(),
				intArrayOf(0xFF14090D.toInt(), 0xFF1D0D13.toInt(), 0xFF0E0B10.toInt()),
				null,
				Shader.TileMode.CLAMP,
			)
		}
		canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

		val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
			shader = LinearGradient(
				0f,
				0f,
				640f,
				520f,
				0x55D32F4F,
				Color.TRANSPARENT,
				Shader.TileMode.CLAMP,
			)
		}
		canvas.drawCircle(200f, 160f, 440f, glowPaint)

		val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
			color = 0xFFFF6B86.toInt()
			textSize = 36f
			typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
		}
		val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
			color = Color.WHITE
			textSize = 68f
			typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
		}
		val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
			color = 0xFFD9C6CD.toInt()
			textSize = 32f
		}
		val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
			color = 0xFFB8A2AA.toInt()
			textSize = 26f
			typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
		}
		val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
			color = Color.WHITE
			textSize = 54f
			typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
		}
		val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
			color = Color.WHITE
			textSize = 32f
			typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
		}

		canvas.drawText(context.getString(R.string.app_name).uppercase(Locale.ROOT), PADDING, 120f, brandPaint)
		canvas.drawText(context.getString(R.string.stats_recap_title), PADDING, 200f, titlePaint)
		canvas.drawText(
			context.getString(recap.period.titleResId) + "  •  " + context.getString(personaTitleRes(recap.persona)),
			PADDING,
			256f,
			subtitlePaint,
		)

		val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
			color = 0x1AFFFFFF
		}
		val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
			color = 0x33FF6B86
			style = Paint.Style.STROKE
			strokeWidth = 2f
		}

		val boxWidth = (CARD_WIDTH - PADDING * 2f - 24f) / 2f
		val boxHeight = 176f
		val topRowY = 310f
		val secondRowY = topRowY + boxHeight + 24f

		drawStatTile(
			canvas, PADDING, topRowY, boxWidth, boxHeight, cardBgPaint, cardStrokePaint,
			label = context.getString(R.string.stats_recap_time),
			value = formatDuration(context, recap.periodMinutes),
			labelPaint = labelPaint, valuePaint = valuePaint,
		)
		drawStatTile(
			canvas, PADDING + boxWidth + 24f, topRowY, boxWidth, boxHeight, cardBgPaint, cardStrokePaint,
			label = context.getString(R.string.stats_recap_pages),
			value = recap.periodPages.toString(),
			labelPaint = labelPaint, valuePaint = valuePaint,
		)
		drawStatTile(
			canvas, PADDING, secondRowY, boxWidth, boxHeight, cardBgPaint, cardStrokePaint,
			label = context.getString(R.string.stats_streak_label),
			value = context.getString(R.string.stats_streak_days_short, recap.streak.currentStreakDays),
			labelPaint = labelPaint, valuePaint = valuePaint,
		)
		drawStatTile(
			canvas, PADDING + boxWidth + 24f, secondRowY, boxWidth, boxHeight, cardBgPaint, cardStrokePaint,
			label = context.getString(R.string.stats_recap_titles),
			value = recap.uniqueTitlesCount.toString(),
			labelPaint = labelPaint, valuePaint = valuePaint,
		)

		var y = secondRowY + boxHeight + 56f
		val wideRect = RectF(PADDING, y, CARD_WIDTH - PADDING, y + 250f)
		canvas.drawRoundRect(wideRect, 28f, 28f, cardBgPaint)
		canvas.drawRoundRect(wideRect, 28f, 28f, cardStrokePaint)

		canvas.drawText(context.getString(R.string.stats_top_genres), PADDING + 32f, y + 54f, labelPaint)
		val genresText = if (recap.topGenres.isEmpty()) {
			context.getString(R.string.stats_recap_no_genres)
		} else {
			recap.topGenres.joinToString("  •  ") { it.title }
		}
		canvas.drawText(
			ellipsize(genresText, itemPaint, CARD_WIDTH - PADDING * 2f - 64f),
			PADDING + 32f,
			y + 106f,
			itemPaint,
		)

		val peakText = buildPeakSummary(context, recap)
		canvas.drawText(context.getString(R.string.stats_peak_rhythm), PADDING + 32f, y + 166f, labelPaint)
		canvas.drawText(
			ellipsize(peakText, subtitlePaint, CARD_WIDTH - PADDING * 2f - 64f),
			PADDING + 32f,
			y + 214f,
			subtitlePaint,
		)

		y += 280f
		val titlesRect = RectF(PADDING, y, CARD_WIDTH - PADDING, CARD_HEIGHT - 120f)
		canvas.drawRoundRect(titlesRect, 28f, 28f, cardBgPaint)
		canvas.drawRoundRect(titlesRect, 28f, 28f, cardStrokePaint)
		canvas.drawText(context.getString(R.string.stats_top_titles), PADDING + 32f, y + 54f, labelPaint)

		var lineY = y + 114f
		if (recap.topTitles.isEmpty()) {
			canvas.drawText(context.getString(R.string.empty_stats_text), PADDING + 32f, lineY, subtitlePaint)
		} else {
			recap.topTitles.forEachIndexed { index, record ->
				val title = record.manga?.title ?: context.getString(R.string.other_manga)
				val row = "${index + 1}. $title"
				canvas.drawText(
					ellipsize(row, itemPaint, CARD_WIDTH - PADDING * 2f - 64f),
					PADDING + 32f,
					lineY,
					itemPaint,
				)
				lineY += 58f
			}
		}

		val footer = recap.topSourceTitle?.let {
			context.getString(R.string.stats_favorite_source_pattern, it)
		} ?: context.getString(R.string.app_name)
		canvas.drawText(
			ellipsize(footer, labelPaint, CARD_WIDTH - PADDING * 2f),
			PADDING,
			CARD_HEIGHT - 54f,
			labelPaint,
		)
	}

	private fun drawStatTile(
		canvas: Canvas,
		x: Float,
		y: Float,
		w: Float,
		h: Float,
		bg: Paint,
		stroke: Paint,
		label: String,
		value: String,
		labelPaint: TextPaint,
		valuePaint: TextPaint,
	) {
		val rect = RectF(x, y, x + w, y + h)
		canvas.drawRoundRect(rect, 26f, 26f, bg)
		canvas.drawRoundRect(rect, 26f, 26f, stroke)
		canvas.drawText(ellipsize(label, labelPaint, w - 56f), x + 28f, y + 58f, labelPaint)
		canvas.drawText(ellipsize(value, valuePaint, w - 56f), x + 28f, y + 130f, valuePaint)
	}

	private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
		return TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
	}

	fun personaTitleRes(persona: ReaderPersona): Int = when (persona) {
		ReaderPersona.NIGHT_OWL -> R.string.stats_persona_night_owl
		ReaderPersona.DAILY_FINISHER -> R.string.stats_persona_daily_finisher
		ReaderPersona.MARATHON_READER -> R.string.stats_persona_marathon
		ReaderPersona.GENRE_EXPLORER -> R.string.stats_persona_genre_explorer
		ReaderPersona.CASUAL_READER -> R.string.stats_persona_casual
	}

	fun formatDuration(context: Context, totalMinutes: Int): String {
		val hours = totalMinutes / 60
		val mins = totalMinutes % 60
		return if (hours > 0) {
			context.getString(R.string.stats_duration_hm, hours, mins)
		} else {
			context.getString(R.string.stats_duration_m, mins)
		}
	}

	fun buildPeakSummary(context: Context, recap: StatsRecapData): String {
		val day = recap.peakDayOfWeek?.getDisplayName(TextStyle.FULL, Locale.getDefault())
		val hour = recap.peakHourOfDay?.let { String.format(Locale.US, "%02d:00", it) }
		return when {
			day != null && hour != null -> "$day • $hour"
			day != null -> day
			hour != null -> hour
			else -> context.getString(R.string.stats_peak_none)
		}
	}
}
