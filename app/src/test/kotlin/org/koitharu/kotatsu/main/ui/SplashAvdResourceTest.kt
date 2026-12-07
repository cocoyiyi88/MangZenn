package org.koitharu.kotatsu.main.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class SplashAvdResourceTest {

	@Test
	fun splashVectorAndAvdTargetsMatchAndContainNoLegacyLogo() {
		val resDir = resolveMainResDir()
		val vectorFile = File(resDir, "drawable/ic_splash_mangzenn.xml")
		val dayAvdFile = File(resDir, "drawable/avd_splash.xml")
		val nightAvdFile = File(resDir, "drawable-night/avd_splash.xml")

		assertTrue("Missing ic_splash_mangzenn.xml", vectorFile.isFile)
		assertTrue("Missing drawable/avd_splash.xml", dayAvdFile.isFile)
		assertTrue("Missing drawable-night/avd_splash.xml", nightAvdFile.isFile)

		val vectorRaw = vectorFile.readText(Charsets.UTF_8)
		val dayAvdRaw = dayAvdFile.readText(Charsets.UTF_8)
		val nightAvdRaw = nightAvdFile.readText(Charsets.UTF_8)
		for ((label, content) in listOf("vector" to vectorRaw, "dayAvd" to dayAvdRaw, "nightAvd" to nightAvdRaw)) {
			assertFalse("Legacy mascot reference found in $label", content.contains("totoro", ignoreCase = true))
			assertFalse("Legacy mascot path found in $label", content.contains("242.26"))
		}

		val dbFactory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
		val vectorDoc = dbFactory.newDocumentBuilder().parse(vectorFile)
		val definedNames = HashSet<String>()
		for (tagName in listOf("group", "path")) {
			val nodes = vectorDoc.getElementsByTagName(tagName)
			for (i in 0 until nodes.length) {
				val el = nodes.item(i) as? Element ?: continue
				val name = el.getAttributeNS(ANDROID_NS, "name").ifEmpty { el.getAttribute("android:name") }
				if (name.isNotEmpty()) {
					definedNames += name
				}
			}
		}

		assertTrue(
			definedNames.containsAll(
				listOf(
					"medallion_group",
					"ambient_ring",
					"medallion_bg",
					"halo_group",
					"halo_ring",
					"m_group",
					"m_path",
					"z_group",
					"z_path",
					"slash_glint",
				),
			),
		)

		for ((label, avdFile) in listOf("day" to dayAvdFile, "night" to nightAvdFile)) {
			val avdDoc = dbFactory.newDocumentBuilder().parse(avdFile)
			val targets = avdDoc.getElementsByTagName("target")
			assertTrue("$label avd_splash must declare targets", targets.length > 0)
			for (i in 0 until targets.length) {
				val el = targets.item(i) as? Element ?: continue
				val targetName = el.getAttributeNS(ANDROID_NS, "name").ifEmpty { el.getAttribute("android:name") }
				assertTrue("Unknown target '$targetName' in $label avd_splash", targetName in definedNames)
			}
		}
	}

	private fun resolveMainResDir(): File {
		val candidates = listOf(
			File("src/main/res"),
			File("app/src/main/res"),
		)
		return candidates.firstOrNull { it.isDirectory }
			?: error("Unable to locate app main res directory from ${File(".").absolutePath}")
	}

	private companion object {
		const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
	}
}
