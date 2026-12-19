package org.koitharu.kotatsu.reader.domain.translate

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.koitharu.kotatsu.core.network.BaseHttpClient
import org.koitharu.kotatsu.parsers.util.runCatchingCancellable
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hybrid cloud translator for OCR-extracted comic speech bubbles.
 * Uses Google Translate's fast public endpoint with an in-memory LRU cache and graceful fallback
 * to MyMemory when rate-limited, requiring zero API keys from end users.
 */
@Singleton
class HybridTranslator @Inject constructor(
	@BaseHttpClient private val baseHttpClient: OkHttpClient,
) {

	private val httpClient: OkHttpClient by lazy {
		baseHttpClient.newBuilder()
			.connectTimeout(6, TimeUnit.SECONDS)
			.readTimeout(8, TimeUnit.SECONDS)
			.callTimeout(10, TimeUnit.SECONDS)
			.build()
	}

	private val semaphore = Semaphore(MAX_CONCURRENT_REQUESTS)
	private val cache = object : LinkedHashMap<String, String>(CACHE_CAPACITY, 0.75f, true) {
		override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
			return size > CACHE_CAPACITY
		}
	}

	suspend fun translateBlocks(
		blocks: List<SpeechBubbleBlock>,
		sourceLang: String,
		targetLang: String,
	): List<SpeechBubbleBlock> = coroutineScope {
		if (blocks.isEmpty()) return@coroutineScope emptyList()
		val sl = normalizeLangCode(sourceLang, default = "auto")
		val tl = normalizeLangCode(targetLang, default = "id")
		blocks.map { block ->
			async(Dispatchers.IO) {
				val translated = translateSingle(block.sourceText, sl, tl)
				block.copy(translatedText = translated ?: block.sourceText)
			}
		}.awaitAll()
	}

	private suspend fun translateSingle(
		text: String,
		sourceLang: String,
		targetLang: String,
	): String? {
		val cleaned = text.trim()
		if (cleaned.isEmpty()) return null
		val key = buildCacheKey(sourceLang, targetLang, cleaned)
		synchronized(cache) {
			cache[key]?.let { return it }
		}
		val result = semaphore.withPermit {
			withContext(Dispatchers.IO) {
				callGoogleGtx(cleaned, sourceLang, targetLang)
					?: callMyMemory(cleaned, sourceLang, targetLang)
			}
		}
		if (!result.isNullOrBlank()) {
			synchronized(cache) {
				cache[key] = result
			}
		}
		return result
	}

	private fun callGoogleGtx(text: String, sourceLang: String, targetLang: String): String? {
		val url = "https://translate.googleapis.com/translate_a/single".toHttpUrl().newBuilder()
			.addQueryParameter("client", "gtx")
			.addQueryParameter("sl", sourceLang)
			.addQueryParameter("tl", targetLang)
			.addQueryParameter("dt", "t")
			.addQueryParameter("q", text)
			.build()
		val request = Request.Builder()
			.url(url)
			.get()
			.header("User-Agent", "Mozilla/5.0")
			.build()
		return runCatchingCancellable {
			httpClient.newCall(request).execute().use { response ->
				if (!response.isSuccessful) return@use null
				val body = response.body.string()
				parseGoogleTranslateJson(body)
			}
		}.getOrNull()
	}

	private fun callMyMemory(text: String, sourceLang: String, targetLang: String): String? {
		val effectiveSource = if (sourceLang == "auto") "en" else sourceLang
		if (effectiveSource.equals(targetLang, ignoreCase = true)) return null
		val url = "https://api.mymemory.translated.net/get".toHttpUrl().newBuilder()
			.addQueryParameter("q", text)
			.addQueryParameter("langpair", "$effectiveSource|$targetLang")
			.build()
		val request = Request.Builder()
			.url(url)
			.get()
			.build()
		return runCatchingCancellable {
			httpClient.newCall(request).execute().use { response ->
				if (!response.isSuccessful) return@use null
				val body = response.body.string()
				parseMyMemoryJson(body)
			}
		}.getOrNull()
	}

	companion object {
		private const val MAX_CONCURRENT_REQUESTS = 4
		private const val CACHE_CAPACITY = 250
		private val HIRAGANA_KATAKANA_REGEX = Regex("""[\u3040-\u30FF]""")
		private val HANGUL_REGEX = Regex("""[\uAC00-\uD7AF]""")
		private val CJK_REGEX = Regex("""[\u3400-\u9FFF]""")

		fun buildCacheKey(sourceLang: String, targetLang: String, text: String): String {
			return "${sourceLang.lowercase(Locale.ROOT)}|${targetLang.lowercase(Locale.ROOT)}|${text.trim().lowercase(Locale.ROOT)}"
		}

		fun normalizeLangCode(code: String?, default: String): String {
			val cleaned = code?.trim()?.lowercase(Locale.ROOT).orEmpty()
			return if (cleaned.isEmpty()) default else cleaned
		}

		/** Detects the best initial OCR script from the manga's source locale and title Unicode blocks. */
		fun detectScriptHint(
			preferred: TranslateSourceScript,
			sourceLocale: Locale?,
			mangaTitle: String?,
		): TranslateSourceScript {
			if (preferred != TranslateSourceScript.AUTO) {
				return preferred
			}
			val title = mangaTitle.orEmpty()
			if (HANGUL_REGEX.containsMatchIn(title)) return TranslateSourceScript.KOREAN
			if (HIRAGANA_KATAKANA_REGEX.containsMatchIn(title)) return TranslateSourceScript.JAPANESE
			when (sourceLocale?.language?.lowercase(Locale.ROOT)) {
				"ko" -> return TranslateSourceScript.KOREAN
				"ja" -> return TranslateSourceScript.JAPANESE
			}
			if (CJK_REGEX.containsMatchIn(title)) return TranslateSourceScript.JAPANESE
			return TranslateSourceScript.LATIN
		}

		fun parseGoogleTranslateJson(json: String): String? {
			if (json.isBlank()) return null
			return runCatching {
				val root = JSONArray(json)
				val segments = root.optJSONArray(0) ?: return null
				val sb = StringBuilder()
				for (i in 0 until segments.length()) {
					val item = segments.optJSONArray(i) ?: continue
					val piece = item.optString(0, "")
					if (piece.isNotEmpty() && piece != "null") {
						sb.append(piece)
					}
				}
				sb.toString().trim().takeIf { it.isNotEmpty() }
			}.getOrNull()
		}

		fun parseMyMemoryJson(json: String): String? {
			if (json.isBlank()) return null
			return runCatching {
				val root = JSONObject(json)
				val data = root.optJSONObject("responseData") ?: return null
				val text = data.optString("translatedText", "").trim()
				text.takeIf { it.isNotEmpty() && !it.startsWith("MYMEMORY WARNING", ignoreCase = true) }
			}.getOrNull()
		}
	}
}
