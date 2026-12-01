package org.koitharu.kotatsu.explore.domain

import org.koitharu.kotatsu.core.parser.bundle.ActiveParsers
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.util.ext.printStackTraceDebug
import org.koitharu.kotatsu.explore.data.MangaSourcesRepository
import org.koitharu.kotatsu.explore.data.SourcePresetsRepository
import org.koitharu.kotatsu.parsers.util.runCatchingCancellable
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlGlStarterSeeder @Inject constructor(
	private val settings: AppSettings,
	private val presetsRepository: SourcePresetsRepository,
	private val sourcesRepository: MangaSourcesRepository,
) {

	suspend fun seedIfNeeded() {
		if (settings.isBlGlStarterSeeded) {
			return
		}
		runCatchingCancellable {
			// Ensure all built-in and custom sources (including KOMIKBL) are inserted into DB first.
			sourcesRepository.getEnabledSources()

			val existingTitles = presetsRepository.getAll().mapTo(HashSet()) { it.title }

			val glSources = GL_PRESET_SOURCES.filter { ActiveParsers.findSource(it) != null }.toSet()
			if (GL_PRESET_TITLE !in existingTitles && glSources.isNotEmpty()) {
				presetsRepository.createPreset(
					title = GL_PRESET_TITLE,
					languages = setOf("id", "en"),
					sources = glSources,
				)
			}

			val blSources = BL_PRESET_SOURCES.filter { ActiveParsers.findSource(it) != null }.toSet()
			if (BL_PRESET_TITLE !in existingTitles && blSources.isNotEmpty()) {
				presetsRepository.createPreset(
					title = BL_PRESET_TITLE,
					languages = setOf("id", "en"),
					sources = blSources,
				)
			}

			val starterSources = STARTER_ENABLED_SOURCES.mapNotNull { ActiveParsers.findSource(it) }
			if (starterSources.isNotEmpty()) {
				sourcesRepository.setSourcesEnabled(starterSources, true)
			}

			settings.isBlGlStarterSeeded = true
		}.onFailure {
			it.printStackTraceDebug()
		}
	}

	private companion object {

		const val GL_PRESET_TITLE = "Yuri / GL (ID & EN)"
		const val BL_PRESET_TITLE = "Yaoi / BL (ID & EN)"

		val GL_PRESET_SOURCES = listOf(
			"KOMIKBL",
			"YURILAB",
			"DYNASTYSCANS",
			"LILYMANGA",
			"HENTAIXYURI",
			"MANGADEX",
			"MANGAGO",
			"KIRYUU",
			"KOMIKINDO_CH",
			"BACAKOMIK",
			"WESTMANGA",
		)

		val BL_PRESET_SOURCES = listOf(
			"KOMIKBL",
			"MANGAGO",
			"YAOISCAN",
			"YAOIMANGAONLINE",
			"MYREADINGMANGA",
			"MANGADEX",
			"KIRYUU",
			"KOMIKINDO_CH",
			"BACAKOMIK",
			"MANHWAINDO",
			"DOUJINDESU",
		)

		val STARTER_ENABLED_SOURCES = listOf(
			"KOMIKBL",
			"YURILAB",
			"DYNASTYSCANS",
			"LILYMANGA",
			"HENTAIXYURI",
			"MANGAGO",
			"YAOISCAN",
			"YAOIMANGAONLINE",
			"MYREADINGMANGA",
			"MANGADEX",
		)
	}
}
