package org.koitharu.kotatsu.sync.data.cloud

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.buffer
import okio.sink
import org.koitharu.kotatsu.core.network.MangaHttpClient
import org.koitharu.kotatsu.parsers.util.await
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WebDavClient @Inject constructor(
	@MangaHttpClient private val okHttpClient: OkHttpClient,
) {

	data class WebDavConfig(
		val serverUrl: String,
		val folderPath: String,
		val username: String?,
		val password: String?,
	) {
		val isConfigured: Boolean
			get() = normalizeServerUrl(serverUrl) != null
	}

	data class RemoteEntry(
		val href: String,
		val contentLength: Long,
		val isCollection: Boolean,
	)

	suspend fun testConnection(config: WebDavConfig): Unit = withContext(Dispatchers.IO) {
		ensureDirectory(config)
		val auth = basicAuthHeader(config.username, config.password)
		val dirUrl = buildDirectoryUrl(config.serverUrl, config.folderPath)
			?: throw IOException("Invalid WebDAV server URL")
		val propfindBody = PROPFIND_ALL_BODY.toRequestBody(MEDIA_TYPE_XML)
		val request = Request.Builder()
			.url(dirUrl)
			.method("PROPFIND", propfindBody)
			.header("Depth", "0")
			.applyAuth(auth)
			.build()
		okHttpClient.newCall(request).await().use { response ->
			if (!response.isSuccessful && response.code != HTTP_MULTI_STATUS) {
				throw IOException("WebDAV HTTP ${response.code}: ${response.message}")
			}
		}
	}

	suspend fun downloadSnapshot(
		config: WebDavConfig,
		targetFile: File,
		fileName: String = DEFAULT_SNAPSHOT_NAME,
	): Boolean = withContext(Dispatchers.IO) {
		val fileUrl = buildFileUrl(config.serverUrl, config.folderPath, fileName)
			?: throw IOException("Invalid WebDAV server URL")
		val auth = basicAuthHeader(config.username, config.password)
		val request = Request.Builder()
			.url(fileUrl)
			.get()
			.applyAuth(auth)
			.build()
		okHttpClient.newCall(request).await().use { response ->
			when (response.code) {
				HttpURLConnection.HTTP_NOT_FOUND,
				HttpURLConnection.HTTP_GONE -> return@withContext false
			}
			if (!response.isSuccessful) {
				throw IOException("WebDAV download failed: HTTP ${response.code}")
			}
			val body = response.body
			targetFile.sink().buffer().use { sink ->
				sink.writeAll(body.source())
			}
			targetFile.length() > 0L
		}
	}

	suspend fun uploadSnapshot(
		config: WebDavConfig,
		sourceFile: File,
		fileName: String = DEFAULT_SNAPSHOT_NAME,
	): Unit = withContext(Dispatchers.IO) {
		ensureDirectory(config)
		val fileUrl = buildFileUrl(config.serverUrl, config.folderPath, fileName)
			?: throw IOException("Invalid WebDAV server URL")
		val auth = basicAuthHeader(config.username, config.password)
		val body: RequestBody = sourceFile.asRequestBody(MEDIA_TYPE_ZIP)
		val request = Request.Builder()
			.url(fileUrl)
			.put(body)
			.applyAuth(auth)
			.build()
		okHttpClient.newCall(request).await().use { response ->
			if (!response.isSuccessful &&
				response.code != HttpURLConnection.HTTP_CREATED &&
				response.code != HttpURLConnection.HTTP_NO_CONTENT
			) {
				throw IOException("WebDAV upload failed: HTTP ${response.code}")
			}
		}
	}

	private suspend fun ensureDirectory(config: WebDavConfig) {
		val baseUrl = normalizeServerUrl(config.serverUrl)
			?: throw IOException("Invalid WebDAV server URL")
		val segments = cleanFolderSegments(config.folderPath)
		if (segments.isEmpty()) return
		val auth = basicAuthHeader(config.username, config.password)
		val builder = baseUrl.newBuilder()
		for (segment in segments) {
			builder.addPathSegment(segment)
			val segmentUrl = builder.build()
			val mkcolRequest = Request.Builder()
				.url(segmentUrl)
				.method("MKCOL", EMPTY_REQUEST_BODY)
				.applyAuth(auth)
				.build()
			okHttpClient.newCall(mkcolRequest).await().use { response ->
				when (response.code) {
					HttpURLConnection.HTTP_CREATED,
					HttpURLConnection.HTTP_OK,
					HttpURLConnection.HTTP_NO_CONTENT,
					HTTP_METHOD_NOT_ALLOWED,
					HttpURLConnection.HTTP_MOVED_PERM,
					HttpURLConnection.HTTP_MOVED_TEMP -> Unit
					else -> if (!response.isSuccessful) {
						throw IOException("WebDAV MKCOL failed (${segment}): HTTP ${response.code}")
					}
				}
			}
		}
	}

	private fun Request.Builder.applyAuth(auth: String?): Request.Builder {
		if (!auth.isNullOrBlank()) {
			header("Authorization", auth)
		}
		return this
	}

	companion object {
		const val DEFAULT_FOLDER = "/MangZenn"
		const val DEFAULT_SNAPSHOT_NAME = "mangzenn-cloud-sync.bk.zip"

		private const val HTTP_MULTI_STATUS = 207
		private const val HTTP_METHOD_NOT_ALLOWED = 405
		private val MEDIA_TYPE_XML = "application/xml; charset=utf-8".toMediaType()
		private val MEDIA_TYPE_ZIP = "application/zip".toMediaType()
		private val EMPTY_REQUEST_BODY = ByteArray(0).toRequestBody(null, 0, 0)
		private val RESPONSE_TAG_REGEX = Regex("""<(?:\w+:)?response\b[^>]*>(.*?)</(?:\w+:)?response>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
		private val HREF_TAG_REGEX = Regex("""<(?:\w+:)?href\b[^>]*>(.*?)</(?:\w+:)?href>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
		private val LENGTH_TAG_REGEX = Regex("""<(?:\w+:)?getcontentlength\b[^>]*>(\d+)</(?:\w+:)?getcontentlength>""", RegexOption.IGNORE_CASE)
		private val COLLECTION_TAG_REGEX = Regex("""<(?:\w+:)?collection\b""", RegexOption.IGNORE_CASE)

		private const val PROPFIND_ALL_BODY =
			"""<?xml version="1.0" encoding="utf-8" ?><D:propfind xmlns:D="DAV:"><D:prop><D:getcontentlength/><D:resourcetype/></D:prop></D:propfind>"""

		fun normalizeServerUrl(raw: String?): HttpUrl? {
			val trimmed = raw?.trim()?.trimEnd('/') ?: return null
			if (trimmed.isEmpty()) return null
			val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
				trimmed.startsWith("https://", ignoreCase = true)
			) {
				trimmed
			} else {
				"https://$trimmed"
			}
			return withScheme.toHttpUrlOrNull()
		}

		fun cleanFolderSegments(folderPath: String?): List<String> {
			if (folderPath.isNullOrBlank()) return emptyList()
			return folderPath.replace('\\', '/')
				.split('/')
				.map { it.trim() }
				.filter { it.isNotEmpty() && it != "." && it != ".." }
		}

		fun buildDirectoryUrl(serverUrl: String?, folderPath: String?): HttpUrl? {
			val base = normalizeServerUrl(serverUrl) ?: return null
			val builder = base.newBuilder()
			cleanFolderSegments(folderPath).forEach { builder.addPathSegment(it) }
			builder.addPathSegment("")
			return builder.build()
		}

		fun buildFileUrl(serverUrl: String?, folderPath: String?, fileName: String): HttpUrl? {
			val base = normalizeServerUrl(serverUrl) ?: return null
			val builder = base.newBuilder()
			cleanFolderSegments(folderPath).forEach { builder.addPathSegment(it) }
			builder.addPathSegment(fileName.trim('/'))
			return builder.build()
		}

		fun basicAuthHeader(username: String?, password: String?): String? {
			val u = username?.trim().orEmpty()
			val p = password.orEmpty()
			if (u.isEmpty() && p.isEmpty()) return null
			return Credentials.basic(u, p)
		}

		fun parsePropfindEntries(xml: String): List<RemoteEntry> {
			return RESPONSE_TAG_REGEX.findAll(xml).mapNotNull { match ->
				val block = match.groupValues[1]
				val href = HREF_TAG_REGEX.find(block)?.groupValues?.get(1)?.trim() ?: return@mapNotNull null
				val length = LENGTH_TAG_REGEX.find(block)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
				val isCollection = COLLECTION_TAG_REGEX.containsMatchIn(block)
				RemoteEntry(href = href, contentLength = length, isCollection = isCollection)
			}.toList()
		}
	}
}
