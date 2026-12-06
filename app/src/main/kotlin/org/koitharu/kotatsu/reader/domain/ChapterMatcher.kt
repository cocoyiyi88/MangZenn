package org.koitharu.kotatsu.reader.domain

import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaChapter
import java.util.Locale
import kotlin.math.abs

/**
 * Pure matching helpers used by Smart Reader Auto-Failover Mirror to pair a manga title and
 * chapter across different catalog sources without altering the user's primary history entry.
 */
object ChapterMatcher {

	private val BRACKET_SUFFIX_REGEX = Regex("""\s*[\[(][^\]\)]*[\])]\s*""")
	private val TRAILING_EDITION_REGEX = Regex(
		"""(?:\s+[-–:|/]\s*|\s+)(?:bahasa\s+indonesia|sub\s+indo(?:nesia)?|terjemahan\s+indonesia|indo(?:nesia)?|english\s+version|official\s+english|uncensored|full\s+color)+\s*$""",
		RegexOption.IGNORE_CASE,
	)
	private val MULTI_SPACE_REGEX = Regex("""\s+""")
	private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}]+""")
	private val EXPLICIT_CHAPTER_REGEX = Regex(
		"""(?:chapter|chap|ch|episode|ep|bab|bagian)\.?\s*#?\s*(\d+(?:[.,]\d+)?)""",
		RegexOption.IGNORE_CASE,
	)
	private val FALLBACK_NUMBER_REGEX = Regex("""(\d+(?:[.,]\d+)?)""")

	fun stripEditionSuffixes(raw: String?): String {
		if (raw.isNullOrBlank()) return ""
		var current = raw.replace(BRACKET_SUFFIX_REGEX, " ").replace(MULTI_SPACE_REGEX, " ").trim()
		while (current.isNotEmpty()) {
			val stripped = TRAILING_EDITION_REGEX.replace(current, "").trim()
			if (stripped.isEmpty() || stripped == current) break
			current = stripped
		}
		return current
	}

	fun normalizeTitle(raw: String?): String {
		if (raw.isNullOrBlank()) return ""
		val stripped = raw.replace(BRACKET_SUFFIX_REGEX, " ")
		return stripped
			.lowercase(Locale.ROOT)
			.replace(NON_ALNUM_REGEX, " ")
			.trim()
	}

	fun canonicalTitleVariants(raw: String?): Set<String> {
		if (raw.isNullOrBlank()) return emptySet()
		return buildSet {
			normalizeTitle(raw).takeIf { it.isNotEmpty() }?.let(::add)
			normalizeTitle(stripEditionSuffixes(raw)).takeIf { it.isNotEmpty() }?.let(::add)
		}
	}

	fun buildSearchQueries(manga: Manga): List<String> {
		val seen = HashSet<String>()
		val queries = ArrayList<String>(4)
		fun addUnique(candidate: String?) {
			val cleaned = candidate?.trim()?.replace(MULTI_SPACE_REGEX, " ").orEmpty()
			if (cleaned.length >= 2 && seen.add(cleaned.lowercase(Locale.ROOT))) {
				queries += cleaned
			}
		}
		val strippedMain = stripEditionSuffixes(manga.title)
		if (strippedMain.length >= 3) {
			addUnique(strippedMain)
		}
		addUnique(manga.title)
		val firstAlt = manga.altTitles.firstOrNull {
			it.isNotBlank() && !it.equals(manga.title, ignoreCase = true)
		}
		if (firstAlt != null) {
			val strippedAlt = stripEditionSuffixes(firstAlt)
			if (strippedAlt.length >= 3) {
				addUnique(strippedAlt)
			}
			addUnique(firstAlt)
		}
		return queries
	}

	fun isLikelySameManga(seed: Manga, candidate: Manga): Boolean {
		val seedNames = buildSet {
			addAll(canonicalTitleVariants(seed.title))
			seed.altTitles.forEach { alt ->
				addAll(canonicalTitleVariants(alt))
			}
		}
		if (seedNames.isEmpty()) return false
		val candidateNames = buildSet {
			addAll(canonicalTitleVariants(candidate.title))
			candidate.altTitles.forEach { alt ->
				addAll(canonicalTitleVariants(alt))
			}
		}
		if (candidateNames.isEmpty()) return false
		if (seedNames.any { it in candidateNames }) {
			return true
		}
		for (a in seedNames) {
			for (b in candidateNames) {
				if (titlesOverlapStrongly(a, b)) {
					return true
				}
			}
		}
		return false
	}

	private fun titlesOverlapStrongly(a: String, b: String): Boolean {
		val shorter = if (a.length <= b.length) a else b
		val longer = if (a.length <= b.length) b else a
		if (shorter.length >= 6 && longer.contains(shorter)) {
			val ratio = shorter.length.toFloat() / longer.length.toFloat()
			if (ratio >= 0.72f) return true
		}
		val tokensA = a.split(' ').filter { it.length >= 2 }.toSet()
		val tokensB = b.split(' ').filter { it.length >= 2 }.toSet()
		if (tokensA.size < 2 || tokensB.size < 2) return false
		val intersection = tokensA.intersect(tokensB).size
		val union = (tokensA.size + tokensB.size - intersection).coerceAtLeast(1)
		return intersection.toFloat() / union.toFloat() >= 0.8f
	}

	fun extractChapterNumber(chapter: MangaChapter): Float? {
		if (chapter.number > 0f && chapter.number.isFinite()) {
			return chapter.number
		}
		val title = chapter.title ?: return null
		val explicit = EXPLICIT_CHAPTER_REGEX.find(title)?.groupValues?.getOrNull(1)
		val raw = explicit ?: FALLBACK_NUMBER_REGEX.find(title)?.groupValues?.getOrNull(1)
		return raw?.replace(',', '.')?.toFloatOrNull()?.takeIf { it > 0f && it.isFinite() }
	}

	fun findMatchingChapter(
		target: MangaChapter,
		candidateChapters: List<MangaChapter>,
	): MangaChapter? {
		if (candidateChapters.isEmpty()) return null

		if (target.number > 0f) {
			candidateChapters.firstOrNull {
				it.volume == target.volume &&
					abs(it.number - target.number) < 0.001f &&
					it.branch == target.branch
			}?.let { return it }

			candidateChapters.firstOrNull {
				it.volume == target.volume && abs(it.number - target.number) < 0.001f
			}?.let { return it }
		}

		val targetNum = extractChapterNumber(target)
		if (targetNum != null) {
			val numberMatches = candidateChapters.filter { candidate ->
				val candNum = extractChapterNumber(candidate)
				candNum != null && abs(candNum - targetNum) < 0.001f
			}
			if (numberMatches.isNotEmpty()) {
				return numberMatches.firstOrNull { it.volume == target.volume }
					?: numberMatches.firstOrNull { it.branch == target.branch }
					?: numberMatches.first()
			}
		}

		val normalizedTargetTitle = normalizeTitle(target.title)
		if (normalizedTargetTitle.isNotEmpty()) {
			candidateChapters.firstOrNull {
				normalizeTitle(it.title) == normalizedTargetTitle
			}?.let { return it }
		}

		return null
	}
}
