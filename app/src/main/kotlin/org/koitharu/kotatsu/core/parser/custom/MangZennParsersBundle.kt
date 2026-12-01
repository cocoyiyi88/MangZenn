package org.koitharu.kotatsu.core.parser.custom

import okhttp3.HttpUrl
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaParser
import org.koitharu.kotatsu.parsers.ParsersBundle
import org.koitharu.kotatsu.parsers.model.ContentType
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.ParserMangaSource

class MangZennParserSource(
	name: String,
	title: String,
	locale: String,
	contentType: ContentType,
	isBroken: Boolean = false,
) : ParserMangaSource(name, title, locale, contentType, isBroken) {

	private companion object {

		private const val serialVersionUID = 1L
	}
}

class MangZennParsersBundle(
	internal val delegate: ParsersBundle,
) : ParsersBundle {

	override val apiVersion: Int
		get() = delegate.apiVersion

	override val version: Long
		get() = delegate.version

	override val revision: String
		get() = delegate.revision

	override val sources: List<ParserMangaSource> by lazy(LazyThreadSafetyMode.PUBLICATION) {
		val existingNames = delegate.sources.mapTo(HashSet(delegate.sources.size)) { it.name }
		val additions = CUSTOM_SOURCES.filterNot { it.name in existingNames }
		if (additions.isEmpty()) delegate.sources else delegate.sources + additions
	}

	override fun findSource(name: String): ParserMangaSource? {
		return delegate.findSource(name) ?: CUSTOM_SOURCES_BY_NAME[name]
	}

	override fun newParser(source: ParserMangaSource, context: MangaLoaderContext): MangaParser {
		if (delegate.findSource(source.name) != null) {
			return delegate.newParser(source, context)
		}
		return when (source.name) {
			KOMIKBL.name -> KomikBLParser(context, source)
			else -> throw IllegalArgumentException("Unknown custom parser source: ${source.name}")
		}
	}

	override suspend fun resolveLink(context: MangaLoaderContext, link: HttpUrl): Manga? {
		val host = link.host.lowercase()
		if (host == "komikbl.com" || host.endsWith(".komikbl.com")) {
			KomikBLParser(context, KOMIKBL).resolveLink(link)?.let { return it }
		}
		return delegate.resolveLink(context, link)
	}

	companion object {

		val KOMIKBL: ParserMangaSource = MangZennParserSource(
			name = "KOMIKBL",
			title = "KomikBL",
			locale = "id",
			contentType = ContentType.MANHWA,
			isBroken = false,
		)

		private val CUSTOM_SOURCES: List<ParserMangaSource> = listOf(KOMIKBL)
		private val CUSTOM_SOURCES_BY_NAME: Map<String, ParserMangaSource> = CUSTOM_SOURCES.associateBy { it.name }

		fun wrap(bundle: ParsersBundle): ParsersBundle =
			if (bundle is MangZennParsersBundle) bundle else MangZennParsersBundle(bundle)
	}
}
