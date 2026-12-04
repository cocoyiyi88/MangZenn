package org.koitharu.kotatsu.sync.domain

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.backups.data.BackupRepository
import org.koitharu.kotatsu.backups.domain.BackupUtils
import org.koitharu.kotatsu.core.exceptions.BadBackupFormatException
import org.koitharu.kotatsu.core.os.NetworkState
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.util.CompositeResult
import org.koitharu.kotatsu.core.util.ext.getDisplayMessage
import org.koitharu.kotatsu.sync.data.cloud.CloudSyncProvider
import org.koitharu.kotatsu.sync.data.cloud.WebDavClient
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudSyncController @Inject constructor(
	@ApplicationContext private val context: Context,
	private val settings: AppSettings,
	private val networkState: NetworkState,
	private val backupRepository: BackupRepository,
	private val webDavClient: WebDavClient,
) {

	data class SyncOutcome(
		val provider: CloudSyncProvider,
		val pulledRemote: Boolean,
		val mergeResult: CompositeResult,
		val timestampMs: Long,
	)

	private val mutex = Mutex()

	fun isConfigured(): Boolean = when (settings.cloudSyncProvider) {
		CloudSyncProvider.NONE -> false
		CloudSyncProvider.GOOGLE_DRIVE -> settings.cloudSyncDriveUri != null
		CloudSyncProvider.WEBDAV -> currentWebDavConfig().isConfigured
	}

	fun currentWebDavConfig(): WebDavClient.WebDavConfig = WebDavClient.WebDavConfig(
		serverUrl = settings.cloudSyncWebDavUrl.orEmpty(),
		folderPath = settings.cloudSyncWebDavFolder,
		username = settings.cloudSyncWebDavUser,
		password = settings.cloudSyncWebDavPass,
	)

	suspend fun syncNow(): SyncOutcome = mutex.withLock {
		val provider = settings.cloudSyncProvider
		if (provider == CloudSyncProvider.NONE || !isConfigured()) {
			throw IllegalStateException(context.getString(R.string.cloud_sync_not_configured))
		}
		if (!networkState.isOnline()) {
			throw IOException(context.getString(R.string.network_error))
		}

		val remoteTemp = BackupUtils.createTempFile(context)
		val localTemp = BackupUtils.createTempFile(context)
		try {
			val hasRemote = when (provider) {
				CloudSyncProvider.NONE -> false
				CloudSyncProvider.GOOGLE_DRIVE -> {
					val uri = checkNotNull(settings.cloudSyncDriveUri) { "Google Drive sync file not linked" }
					downloadFromDocumentUri(uri, remoteTemp)
				}

				CloudSyncProvider.WEBDAV -> {
					webDavClient.downloadSnapshot(currentWebDavConfig(), remoteTemp)
				}
			}

			val mergeResult = if (hasRemote && remoteTemp.length() > 0L) {
				if (!isZipArchive(remoteTemp)) {
					throw BadBackupFormatException(IOException("Remote sync file is not a valid MangZenn archive"))
				}
				withContext(Dispatchers.IO) {
					ZipInputStream(remoteTemp.inputStream()).use { zipIn ->
						backupRepository.mergeBackupForSync(zipIn)
					}
				}
			} else {
				CompositeResult.EMPTY
			}

			withContext(Dispatchers.IO) {
				ZipOutputStream(localTemp.outputStream()).use { zipOut ->
					backupRepository.createBackup(zipOut, null)
				}
			}

			when (provider) {
				CloudSyncProvider.NONE -> Unit
				CloudSyncProvider.GOOGLE_DRIVE -> {
					val uri = checkNotNull(settings.cloudSyncDriveUri) { "Google Drive sync file not linked" }
					uploadToDocumentUri(uri, localTemp)
				}

				CloudSyncProvider.WEBDAV -> {
					webDavClient.uploadSnapshot(currentWebDavConfig(), localTemp)
				}
			}

			val now = System.currentTimeMillis()
			settings.cloudSyncLastAt = now
			settings.cloudSyncLastStatus = context.getString(R.string.cloud_sync_status_ok)
			SyncOutcome(
				provider = provider,
				pulledRemote = hasRemote,
				mergeResult = mergeResult,
				timestampMs = now,
			)
		} catch (ce: CancellationException) {
			throw ce
		} catch (e: Throwable) {
			settings.cloudSyncLastStatus = e.getDisplayMessage(context.resources)
			throw e
		} finally {
			remoteTemp.delete()
			localTemp.delete()
		}
	}

	private suspend fun downloadFromDocumentUri(uri: Uri, dest: File): Boolean = runInterruptible(Dispatchers.IO) {
		val input = context.contentResolver.openInputStream(uri)
			?: throw IOException("Cannot read selected Drive sync file")
		input.use { src ->
			dest.outputStream().use { out ->
				src.copyTo(out)
			}
		}
		dest.length() > 0L
	}

	private suspend fun uploadToDocumentUri(uri: Uri, source: File) = runInterruptible(Dispatchers.IO) {
		val resolver = context.contentResolver
		val output = resolver.openOutputStream(uri, "wt")
			?: resolver.openOutputStream(uri, "w")
			?: throw IOException("Cannot write to selected Drive sync file")
		output.use { out ->
			source.inputStream().use { src ->
				src.copyTo(out)
			}
			out.flush()
		}
	}

	private suspend fun isZipArchive(file: File): Boolean = runInterruptible(Dispatchers.IO) {
		if (file.length() < 4L) return@runInterruptible false
		file.inputStream().use { input ->
			val header = ByteArray(2)
			input.read(header) == 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
		}
	}
}
