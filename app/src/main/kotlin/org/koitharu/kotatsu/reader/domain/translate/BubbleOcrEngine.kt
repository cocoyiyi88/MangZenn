package org.koitharu.kotatsu.reader.domain.translate

import android.graphics.Bitmap
import android.graphics.Color
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.Closeable
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device ML Kit OCR wrapper (Play Services unbundled models for tiny APK footprint)
 * paired with bubble-border color sampling so overlays blend cleanly into white, dark,
 * or tinted comic balloons.
 */
@ActivityRetainedScoped
class BubbleOcrEngine @Inject constructor() : Closeable {

	private var latinRecognizer: TextRecognizer? = null
	private var japaneseRecognizer: TextRecognizer? = null
	private var koreanRecognizer: TextRecognizer? = null

	suspend fun detectBubbles(
		bitmap: Bitmap,
		script: TranslateSourceScript,
		filterSfx: Boolean,
	): Pair<TranslateSourceScript, List<SpeechBubbleBlock>> = withContext(Dispatchers.Default) {
		val image = InputImage.fromBitmap(bitmap, 0)
		val effectiveScript = if (script == TranslateSourceScript.AUTO) TranslateSourceScript.LATIN else script
		val primary = recognizeLines(image, effectiveScript)
		val primaryGrouped = BubbleGrouper.group(
			rawLines = primary,
			viewportWidth = bitmap.width,
			viewportHeight = bitmap.height,
			filterSfx = filterSfx,
		)
		val (chosenScript, chosenBlocks) = if (
			script == TranslateSourceScript.AUTO &&
			primaryGrouped.isEmpty()
		) {
			val jpLines = runCatching { recognizeLines(image, TranslateSourceScript.JAPANESE) }.getOrDefault(emptyList())
			val jpBlocks = BubbleGrouper.group(jpLines, bitmap.width, bitmap.height, filterSfx)
			if (jpBlocks.isNotEmpty()) {
				TranslateSourceScript.JAPANESE to jpBlocks
			} else {
				val krLines = runCatching { recognizeLines(image, TranslateSourceScript.KOREAN) }.getOrDefault(emptyList())
				val krBlocks = BubbleGrouper.group(krLines, bitmap.width, bitmap.height, filterSfx)
				if (krBlocks.isNotEmpty()) TranslateSourceScript.KOREAN to krBlocks else effectiveScript to primaryGrouped
			}
		} else {
			effectiveScript to primaryGrouped
		}
		val colored = chosenBlocks.map { block ->
			val (bg, fg) = sampleBubbleColors(bitmap, block.box)
			block.copy(bgColorArgb = bg, textColorArgb = fg)
		}
		chosenScript to colored
	}

	private suspend fun recognizeLines(
		image: InputImage,
		script: TranslateSourceScript,
	): List<OcrLine> {
		val recognizer = getRecognizer(script)
		val visionText: Text = recognizer.process(image).awaitCancellable()
		val result = ArrayList<OcrLine>()
		for (block in visionText.textBlocks) {
			for (line in block.lines) {
				val box = line.boundingBox ?: continue
				result.add(
					OcrLine(
						text = line.text,
						box = BubbleRect(box.left, box.top, box.right, box.bottom),
						angle = line.angle,
					),
				)
			}
		}
		return result
	}

	@Synchronized
	private fun getRecognizer(script: TranslateSourceScript): TextRecognizer {
		return when (script) {
			TranslateSourceScript.JAPANESE -> japaneseRecognizer ?: TextRecognition.getClient(
				JapaneseTextRecognizerOptions.Builder().build(),
			).also { japaneseRecognizer = it }

			TranslateSourceScript.KOREAN -> koreanRecognizer ?: TextRecognition.getClient(
				KoreanTextRecognizerOptions.Builder().build(),
			).also { koreanRecognizer = it }

			TranslateSourceScript.AUTO,
			TranslateSourceScript.LATIN,
			-> latinRecognizer ?: TextRecognition.getClient(
				TextRecognizerOptions.DEFAULT_OPTIONS,
			).also { latinRecognizer = it }
		}
	}

	/** Samples perimeter pixels around the text box so the pill blends with white, tinted, or dark bubbles. */
	private fun sampleBubbleColors(bitmap: Bitmap, box: BubbleRect): Pair<Int, Int> {
		if (bitmap.isRecycled || bitmap.width <= 2 || bitmap.height <= 2) {
			return SpeechBubbleBlock.DEFAULT_BG_COLOR to SpeechBubbleBlock.DEFAULT_TEXT_COLOR
		}
		val maxX = bitmap.width - 1
		val maxY = bitmap.height - 1
		val left = box.left.coerceIn(0, maxX)
		val right = box.right.coerceIn(0, maxX)
		val top = box.top.coerceIn(0, maxY)
		val bottom = box.bottom.coerceIn(0, maxY)
		val stepX = ((right - left) / 6).coerceAtLeast(1)
		val stepY = ((bottom - top) / 6).coerceAtLeast(1)
		val samples = ArrayList<Int>(28)
		var x = left
		while (x <= right) {
			samples.add(bitmap.getPixel(x, top))
			samples.add(bitmap.getPixel(x, bottom))
			x += stepX
		}
		var y = top
		while (y <= bottom) {
			samples.add(bitmap.getPixel(left, y))
			samples.add(bitmap.getPixel(right, y))
			y += stepY
		}
		if (samples.isEmpty()) {
			return SpeechBubbleBlock.DEFAULT_BG_COLOR to SpeechBubbleBlock.DEFAULT_TEXT_COLOR
		}
		val sortedR = samples.map { Color.red(it) }.sorted()
		val sortedG = samples.map { Color.green(it) }.sorted()
		val sortedB = samples.map { Color.blue(it) }.sorted()
		val mid = samples.size / 2
		val r = sortedR[mid]
		val g = sortedG[mid]
		val b = sortedB[mid]
		val luminance = 0.299 * r + 0.587 * g + 0.114 * b
		return if (luminance >= 140.0) {
			val bg = if (luminance > 220.0) {
				SpeechBubbleBlock.DEFAULT_BG_COLOR
			} else {
				Color.argb(246, r, g, b)
			}
			bg to SpeechBubbleBlock.DEFAULT_TEXT_COLOR
		} else {
			val bg = if (luminance < 45.0) {
				SpeechBubbleBlock.DARK_BG_COLOR
			} else {
				Color.argb(242, r, g, b)
			}
			bg to SpeechBubbleBlock.LIGHT_TEXT_COLOR
		}
	}

	@Synchronized
	override fun close() {
		runCatching { latinRecognizer?.close() }
		runCatching { japaneseRecognizer?.close() }
		runCatching { koreanRecognizer?.close() }
		latinRecognizer = null
		japaneseRecognizer = null
		koreanRecognizer = null
	}

	private suspend fun <T> Task<T>.awaitCancellable(): T = suspendCancellableCoroutine { cont ->
		addOnSuccessListener { result ->
			if (cont.isActive) cont.resume(result)
		}
		addOnFailureListener { error ->
			if (cont.isActive) cont.resumeWithException(error)
		}
		addOnCanceledListener {
			cont.cancel()
		}
	}
}
