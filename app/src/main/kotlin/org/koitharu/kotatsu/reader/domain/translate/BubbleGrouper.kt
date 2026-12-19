package org.koitharu.kotatsu.reader.domain.translate

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Groups raw OCR lines into coherent speech-bubble blocks using orientation-aware proximity
 * clustering so each balloon is translated as a complete sentence rather than disconnected lines.
 */
object BubbleGrouper {

	private const val MIN_BOX_SIDE_PX = 6
	private const val MAX_SFX_ANGLE_DEG = 24f
	private val MULTI_SPACE_REGEX = Regex("""\s+""")
	private val HYPHEN_JOIN_REGEX = Regex("""([A-Za-z])-\s+([A-Za-z])""")
	private val HAS_LETTER_OR_DIGIT_REGEX = Regex("""[\p{L}\p{N}]""")
	private val HAS_CJK_OR_HANGUL_REGEX = Regex("""[\u3040-\u30FF\u3400-\u9FFF\uAC00-\uD7AF]""")
	private val HAS_JAPANESE_REGEX = Regex("""[\u3040-\u30FF\u3400-\u9FFF]""")
	private val HAS_HANGUL_REGEX = Regex("""[\uAC00-\uD7AF]""")

	fun group(
		rawLines: List<OcrLine>,
		viewportWidth: Int,
		viewportHeight: Int,
		filterSfx: Boolean = true,
	): List<SpeechBubbleBlock> {
		val lines = rawLines.mapNotNull { line ->
			val cleaned = line.text.trim().replace(MULTI_SPACE_REGEX, " ")
			if (cleaned.isEmpty()) return@mapNotNull null
			if (line.box.width < MIN_BOX_SIDE_PX || line.box.height < MIN_BOX_SIDE_PX) return@mapNotNull null
			if (!HAS_LETTER_OR_DIGIT_REGEX.containsMatchIn(cleaned)) return@mapNotNull null
			if (filterSfx) {
				if (abs(line.angle) > MAX_SFX_ANGLE_DEG) return@mapNotNull null
				if (cleaned.length == 1 && !HAS_CJK_OR_HANGUL_REGEX.containsMatchIn(cleaned)) return@mapNotNull null
				if (cleaned.all { it.isDigit() }) return@mapNotNull null
			}
			line.copy(text = cleaned)
		}
		if (lines.isEmpty()) {
			return emptyList()
		}

		val parent = IntArray(lines.size) { it }
		fun find(x: Int): Int {
			var cur = x
			while (parent[cur] != cur) {
				parent[cur] = parent[parent[cur]]
				cur = parent[cur]
			}
			return cur
		}
		fun union(a: Int, b: Int) {
			val ra = find(a)
			val rb = find(b)
			if (ra != rb) parent[rb] = ra
		}

		for (i in lines.indices) {
			for (j in i + 1 until lines.size) {
				if (shouldMerge(lines[i], lines[j])) {
					union(i, j)
				}
			}
		}

		val clusters = LinkedHashMap<Int, MutableList<OcrLine>>()
		for (i in lines.indices) {
			clusters.getOrPut(find(i)) { ArrayList() }.add(lines[i])
		}

		val blocks = clusters.values.mapIndexedNotNull { index, cluster ->
			val isVertical = isClusterVertical(cluster)
			val ordered = if (isVertical) {
				cluster.sortedWith(
					compareByDescending<OcrLine> { it.box.centerX }
						.thenBy { it.box.top },
				)
			} else {
				cluster.sortedWith(
					compareBy<OcrLine> { it.box.top }
						.thenBy { it.box.left },
				)
			}
			val joinedText = joinClusterText(ordered, isVertical)
			if (joinedText.isBlank()) return@mapIndexedNotNull null
			val minLeft = ordered.minOf { it.box.left }
			val minTop = ordered.minOf { it.box.top }
			val maxRight = ordered.maxOf { it.box.right }
			val maxBottom = ordered.maxOf { it.box.bottom }
			val padX = ((maxRight - minLeft) * 0.06f).toInt().coerceIn(4, 14)
			val padY = ((maxBottom - minTop) * 0.08f).toInt().coerceIn(4, 14)
			val padded = BubbleRect(
				left = (minLeft - padX).coerceAtLeast(0),
				top = (minTop - padY).coerceAtLeast(0),
				right = (maxRight + padX).coerceAtMost(viewportWidth.coerceAtLeast(maxRight)),
				bottom = (maxBottom + padY).coerceAtMost(viewportHeight.coerceAtLeast(maxBottom)),
			)
			SpeechBubbleBlock(
				id = index,
				sourceText = joinedText,
				box = padded,
				isVertical = isVertical,
			)
		}

		// Reading order: top-to-bottom bands, left-to-right (or right-to-left for vertical Japanese).
		return blocks.sortedWith(
			compareBy<SpeechBubbleBlock> { it.box.top / 64 }
				.thenBy { if (it.isVertical) -it.box.centerX else it.box.centerX },
		).mapIndexed { newId, block -> block.copy(id = newId) }
	}

	private fun isLineVertical(line: OcrLine): Boolean {
		return line.box.height > line.box.width * 1.45f && HAS_JAPANESE_REGEX.containsMatchIn(line.text)
	}

	private fun isClusterVertical(lines: List<OcrLine>): Boolean {
		val verticalCount = lines.count(::isLineVertical)
		return verticalCount > 0 && verticalCount * 2 >= lines.size
	}

	private fun shouldMerge(a: OcrLine, b: OcrLine): Boolean {
		val verticalA = isLineVertical(a)
		val verticalB = isLineVertical(b)
		if (verticalA && verticalB) {
			return shouldMergeVertical(a.box, b.box)
		}
		if (!verticalA && !verticalB) {
			return shouldMergeHorizontal(a.box, b.box)
		}
		return false
	}

	private fun shouldMergeHorizontal(a: BubbleRect, b: BubbleRect): Boolean {
		val lineH = min(a.height, b.height).coerceAtLeast(1)
		val maxLineH = max(a.height, b.height).coerceAtLeast(1)
		// Avoid merging dramatically different font sizes (e.g. SFX next to dialogue).
		if (maxLineH > lineH * 2.4f) {
			return false
		}
		val verticalGap = max(0, max(a.top, b.top) - min(a.bottom, b.bottom))
		if (verticalGap > lineH * 0.95f) {
			return false
		}
		val overlapX = min(a.right, b.right) - max(a.left, b.left)
		val minWidth = min(a.width, b.width).coerceAtLeast(1)
		val centersClose = abs(a.centerX - b.centerX) <= max(a.width, b.width) * 0.55f
		if (overlapX > 0) {
			val overlapRatio = overlapX.toFloat() / minWidth.toFloat()
			return overlapRatio >= 0.25f || centersClose
		}
		val horizGap = -overlapX
		return horizGap <= lineH * 0.45f && centersClose
	}

	private fun shouldMergeVertical(a: BubbleRect, b: BubbleRect): Boolean {
		val colW = min(a.width, b.width).coerceAtLeast(1)
		val maxColW = max(a.width, b.width).coerceAtLeast(1)
		if (maxColW > colW * 2.2f) {
			return false
		}
		val horizGap = max(0, max(a.left, b.left) - min(a.right, b.right))
		if (horizGap > colW * 0.95f) {
			return false
		}
		val overlapY = min(a.bottom, b.bottom) - max(a.top, b.top)
		val minHeight = min(a.height, b.height).coerceAtLeast(1)
		if (overlapY <= 0) {
			return false
		}
		return overlapY.toFloat() / minHeight.toFloat() >= 0.35f
	}

	private fun joinClusterText(ordered: List<OcrLine>, isVertical: Boolean): String {
		if (ordered.size == 1) {
			return ordered.first().text
		}
		val hasHangul = ordered.any { HAS_HANGUL_REGEX.containsMatchIn(it.text) }
		val hasJapanese = ordered.any { HAS_JAPANESE_REGEX.containsMatchIn(it.text) }
		val raw = if (isVertical || (hasJapanese && !hasHangul)) {
			ordered.joinToString(separator = "") { it.text }
		} else {
			ordered.joinToString(separator = " ") { it.text }
		}
		return HYPHEN_JOIN_REGEX.replace(raw, "$1$2")
			.replace(MULTI_SPACE_REGEX, " ")
			.trim()
	}
}
