package org.koitharu.kotatsu.reader.domain.translate

/** Pure integer bounds (JVM unit-testable without android.graphics.Rect). */
data class BubbleRect(
	val left: Int,
	val top: Int,
	val right: Int,
	val bottom: Int,
) {
	val width: Int get() = (right - left).coerceAtLeast(0)
	val height: Int get() = (bottom - top).coerceAtLeast(0)
	val centerX: Float get() = (left + right) / 2f
	val centerY: Float get() = (top + bottom) / 2f

	fun contains(x: Float, y: Float, slop: Float = 0f): Boolean {
		return x >= left - slop && x <= right + slop && y >= top - slop && y <= bottom + slop
	}
}

/** Single OCR text line returned by ML Kit prior to speech-bubble grouping. */
data class OcrLine(
	val text: String,
	val box: BubbleRect,
	val angle: Float = 0f,
)

/** Grouped comic speech bubble ready for translation and overlay rendering. */
data class SpeechBubbleBlock(
	val id: Int,
	val sourceText: String,
	val box: BubbleRect,
	val isVertical: Boolean = false,
	val bgColorArgb: Int = DEFAULT_BG_COLOR,
	val textColorArgb: Int = DEFAULT_TEXT_COLOR,
	val translatedText: String? = null,
) {
	companion object {
		const val DEFAULT_BG_COLOR: Int = 0xF7FFFFFF.toInt()
		const val DEFAULT_TEXT_COLOR: Int = 0xFF141414.toInt()
		const val DARK_BG_COLOR: Int = 0xF0181818.toInt()
		const val LIGHT_TEXT_COLOR: Int = 0xFFF5F5F5.toInt()
	}
}

enum class TranslateSourceScript(val prefValue: String, val langCode: String) {
	AUTO("auto", "auto"),
	LATIN("latin", "en"),
	JAPANESE("ja", "ja"),
	KOREAN("ko", "ko"),
	;

	companion object {
		fun fromPref(value: String?): TranslateSourceScript {
			return entries.firstOrNull { it.prefValue.equals(value, ignoreCase = true) } ?: AUTO
		}
	}
}

enum class TranslateTargetLang(val code: String) {
	INDONESIAN("id"),
	ENGLISH("en"),
	;

	companion object {
		fun fromPref(value: String?): TranslateTargetLang {
			return entries.firstOrNull { it.code.equals(value, ignoreCase = true) } ?: INDONESIAN
		}
	}
}
