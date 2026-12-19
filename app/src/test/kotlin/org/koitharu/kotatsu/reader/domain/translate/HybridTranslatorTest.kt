package org.koitharu.kotatsu.reader.domain.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class HybridTranslatorTest {

	@Test
	fun parsesMultiSegmentGoogleTranslateResponse() {
		val json = """[[["Halo, ", "Hello, ", null, null, 1],["apa kabar?", "how are you?", null, null, 1]], null, "en"]"""
		assertEquals("Halo, apa kabar?", HybridTranslator.parseGoogleTranslateJson(json))
		assertNull(HybridTranslator.parseGoogleTranslateJson("not json"))
		assertNull(HybridTranslator.parseGoogleTranslateJson(""))
	}

	@Test
	fun parsesMyMemoryResponseAndIgnoresWarnings() {
		val ok = """{"responseData":{"translatedText":"Ayo berangkat!"}}"""
		val warning = """{"responseData":{"translatedText":"MYMEMORY WARNING: YOU USED ALL AVAILABLE FREE TRANSLATIONS"}}"""
		assertEquals("Ayo berangkat!", HybridTranslator.parseMyMemoryJson(ok))
		assertNull(HybridTranslator.parseMyMemoryJson(warning))
	}

	@Test
	fun detectsScriptHintFromTitleAndLocale() {
		assertEquals(
			TranslateSourceScript.KOREAN,
			HybridTranslator.detectScriptHint(TranslateSourceScript.AUTO, Locale.ENGLISH, "나 혼자만 레벨업"),
		)
		assertEquals(
			TranslateSourceScript.JAPANESE,
			HybridTranslator.detectScriptHint(TranslateSourceScript.AUTO, Locale.ENGLISH, "ワンピース"),
		)
		assertEquals(
			TranslateSourceScript.JAPANESE,
			HybridTranslator.detectScriptHint(TranslateSourceScript.AUTO, Locale.JAPANESE, "One Piece Raw"),
		)
		assertEquals(
			TranslateSourceScript.LATIN,
			HybridTranslator.detectScriptHint(TranslateSourceScript.AUTO, Locale.ENGLISH, "The Wealthy Girl"),
		)
		assertEquals(
			TranslateSourceScript.KOREAN,
			HybridTranslator.detectScriptHint(TranslateSourceScript.KOREAN, Locale.ENGLISH, "English Title"),
		)
	}

	@Test
	fun normalizesCacheKey() {
		assertEquals(
			HybridTranslator.buildCacheKey("EN", "ID", "  Hello World "),
			HybridTranslator.buildCacheKey("en", "id", "hello world"),
		)
	}
}
