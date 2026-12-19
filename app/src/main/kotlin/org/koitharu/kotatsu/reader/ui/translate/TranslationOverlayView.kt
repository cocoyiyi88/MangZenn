package org.koitharu.kotatsu.reader.ui.translate

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.core.view.isVisible
import org.koitharu.kotatsu.reader.domain.translate.SpeechBubbleBlock
import kotlin.math.max
import kotlin.math.min

/**
 * Renders translated comic dialogue pills directly on top of detected speech bubbles.
 * Touches outside any bubble pass straight through to the reader underneath.
 */
class TranslationOverlayView @JvmOverloads constructor(
	context: Context,
	attrs: AttributeSet? = null,
	defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

	private data class RenderedBubble(
		val block: SpeechBubbleBlock,
		val drawRect: RectF,
		val cornerRadius: Float,
		val textLayout: StaticLayout,
		val textY: Float,
		val borderColor: Int,
	)

	var onBubbleTapListener: ((SpeechBubbleBlock) -> Unit)? = null

	private var bubbles: List<SpeechBubbleBlock> = emptyList()
	private var rendered: List<RenderedBubble> = emptyList()
	private var isPeekingOriginal = false

	private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
	private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		style = Paint.Style.STROKE
		strokeWidth = dp(1f)
	}
	private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
		typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
	}
	private val touchSlop = dp(8f)

	private val gestureDetector = GestureDetector(
		context,
		object : GestureDetector.SimpleOnGestureListener() {
			override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
				val hit = findBubbleAt(e.x, e.y) ?: return false
				onBubbleTapListener?.invoke(hit.block)
				return true
			}

			override fun onLongPress(e: MotionEvent) {
				if (findBubbleAt(e.x, e.y) != null) {
					isPeekingOriginal = true
					invalidate()
				}
			}
		},
	)

	fun hasBubbles(): Boolean = bubbles.isNotEmpty()

	fun setBubbles(newBubbles: List<SpeechBubbleBlock>) {
		bubbles = newBubbles
		isPeekingOriginal = false
		isVisible = newBubbles.isNotEmpty()
		rebuildLayouts()
		invalidate()
	}

	fun setOverlayShown(shown: Boolean) {
		if (bubbles.isEmpty()) {
			isVisible = false
			return
		}
		isPeekingOriginal = false
		isVisible = shown
		invalidate()
	}

	fun clear() {
		bubbles = emptyList()
		rendered = emptyList()
		isPeekingOriginal = false
		isVisible = false
		invalidate()
	}

	override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
		super.onSizeChanged(w, h, oldw, oldh)
		if (bubbles.isNotEmpty()) {
			rebuildLayouts()
		}
	}

	override fun onDraw(canvas: Canvas) {
		super.onDraw(canvas)
		if (isPeekingOriginal || rendered.isEmpty()) {
			return
		}
		for (item in rendered) {
			bgPaint.color = item.block.bgColorArgb
			canvas.drawRoundRect(item.drawRect, item.cornerRadius, item.cornerRadius, bgPaint)
			borderPaint.color = item.borderColor
			canvas.drawRoundRect(item.drawRect, item.cornerRadius, item.cornerRadius, borderPaint)
			canvas.save()
			canvas.translate(item.drawRect.left, item.textY)
			item.textLayout.draw(canvas)
			canvas.restore()
		}
	}

	override fun onTouchEvent(event: MotionEvent): Boolean {
		if (!isVisible || rendered.isEmpty()) {
			return false
		}
		if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
			if (isPeekingOriginal) {
				isPeekingOriginal = false
				invalidate()
				return true
			}
		}
		val hit = findBubbleAt(event.x, event.y)
		if (event.actionMasked == MotionEvent.ACTION_DOWN && hit == null) {
			return false
		}
		gestureDetector.onTouchEvent(event)
		return hit != null || isPeekingOriginal
	}

	private fun findBubbleAt(x: Float, y: Float): RenderedBubble? {
		for (i in rendered.lastIndex downTo 0) {
			val r = rendered[i].drawRect
			if (x >= r.left - touchSlop && x <= r.right + touchSlop && y >= r.top - touchSlop && y <= r.bottom + touchSlop) {
				return rendered[i]
			}
		}
		return null
	}

	private fun rebuildLayouts() {
		if (width <= 0 || height <= 0 || bubbles.isEmpty()) {
			rendered = emptyList()
			return
		}
		val minSize = sp(8.5f)
		val maxSize = sp(19f)
		val padMin = dp(4f)
		val minVerticalExpandW = dp(96f)
		val items = ArrayList<RenderedBubble>(bubbles.size)

		for (block in bubbles) {
			val text = block.translatedText?.takeIf { it.isNotBlank() } ?: block.sourceText
			val baseLeft = block.box.left.toFloat()
			val baseTop = block.box.top.toFloat()
			val baseRight = block.box.right.toFloat()
			val baseBottom = block.box.bottom.toFloat()
			var rectW = max(dp(36f), baseRight - baseLeft)
			var rectH = max(dp(24f), baseBottom - baseTop)
			val cx = (baseLeft + baseRight) / 2f
			val cy = (baseTop + baseBottom) / 2f

			// Vertical Japanese bubbles are narrow & tall; gently widen so Latin/ID text stays legible.
			if (block.isVertical && rectW < minVerticalExpandW) {
				rectW = min(width * 0.62f, max(rectW * 1.9f, minVerticalExpandW))
			} else if (text.length > 28 && rectW < dp(120f)) {
				rectW = min(width * 0.72f, max(rectW, dp(120f)))
			}

			var left = (cx - rectW / 2f).coerceIn(dp(4f), max(dp(4f), width - rectW - dp(4f)))
			var top = (cy - rectH / 2f).coerceIn(dp(4f), max(dp(4f), height - rectH - dp(4f)))
			var right = (left + rectW).coerceAtMost(width - dp(4f))
			var bottom = (top + rectH).coerceAtMost(height - dp(4f))

			val innerPad = min(padMin * 1.5f, min(rectW, rectH) * 0.08f)
			val targetW = max(dp(20f), (right - left) - innerPad * 2f).toInt()
			val targetH = max(dp(16f), (bottom - top) - innerPad * 2f)

			val fittedLayout = fitStaticLayout(text, targetW, targetH, minSize, maxSize, block.textColorArgb)
			// Slightly grow box vertically if even min font needs a bit more breathing room.
			if (fittedLayout.height + innerPad * 2f > bottom - top) {
				val desiredH = min(height - dp(8f), fittedLayout.height + innerPad * 2f)
				top = (cy - desiredH / 2f).coerceIn(dp(4f), max(dp(4f), height - desiredH - dp(4f)))
				bottom = (top + desiredH).coerceAtMost(height - dp(4f))
			}
			// Keep horizontal padding aligned with fitted text width.
			val actualRect = RectF(left, top, right, bottom)
			val cornerRadius = min(dp(14f), min(actualRect.width(), actualRect.height()) * 0.28f)
			val textY = actualRect.top + (actualRect.height() - fittedLayout.height) / 2f
			val isLightBg = Color.luminance(block.bgColorArgb) >= 0.5f
			val borderColor = if (isLightBg) Color.argb(36, 0, 0, 0) else Color.argb(46, 255, 255, 255)

			items.add(
				RenderedBubble(
					block = block,
					drawRect = actualRect,
					cornerRadius = cornerRadius,
					textLayout = fittedLayout,
					textY = textY,
					borderColor = borderColor,
				),
			)
		}
		rendered = items
	}

	private fun fitStaticLayout(
		text: String,
		maxWidthPx: Int,
		maxHeightPx: Float,
		minSizePx: Float,
		maxSizePx: Float,
		textColor: Int,
	): StaticLayout {
		textPaint.color = textColor
		var lo = minSizePx
		var hi = maxSizePx
		var best = minSizePx
		repeat(8) {
			val mid = (lo + hi) / 2f
			val layout = buildLayout(text, maxWidthPx, mid)
			if (layout.height <= maxHeightPx && !hasLongOverflow(layout, maxWidthPx)) {
				best = mid
				lo = mid
			} else {
				hi = mid
			}
		}
		return buildLayout(text, maxWidthPx, best)
	}

	private fun hasLongOverflow(layout: StaticLayout, maxWidthPx: Int): Boolean {
		for (i in 0 until layout.lineCount) {
			if (layout.getLineWidth(i) > maxWidthPx * 1.05f) {
				return true
			}
		}
		return false
	}

	private fun buildLayout(text: String, widthPx: Int, textSizePx: Float): StaticLayout {
		textPaint.textSize = textSizePx
		return StaticLayout.Builder.obtain(text, 0, text.length, textPaint, widthPx.coerceAtLeast(1))
			.setAlignment(Layout.Alignment.ALIGN_CENTER)
			.setLineSpacing(0f, 1.06f)
			.setIncludePad(false)
			.build()
	}

	private fun dp(value: Float): Float = TypedValue.applyDimension(
		TypedValue.COMPLEX_UNIT_DIP,
		value,
		resources.displayMetrics,
	)

	private fun sp(value: Float): Float = TypedValue.applyDimension(
		TypedValue.COMPLEX_UNIT_SP,
		value,
		resources.displayMetrics,
	)
}
