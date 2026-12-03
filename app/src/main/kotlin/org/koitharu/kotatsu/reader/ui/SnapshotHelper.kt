package org.koitharu.kotatsu.reader.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import dagger.Reusable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import org.koitharu.kotatsu.BuildConfig
import org.koitharu.kotatsu.core.LocalizedAppContext
import org.koitharu.kotatsu.core.util.ext.toFileNameSafe
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/** Saves a clean reader viewport snapshot bitmap into the device Gallery (`Pictures/MangZenn`). */
@Reusable
class SnapshotHelper @Inject constructor(
	@LocalizedAppContext private val context: Context,
) {

	suspend fun saveSnapshot(
		bitmap: Bitmap,
		mangaTitle: String?,
		chapterNumber: Float?,
		pageNumber: Int?,
	): Uri = withContext(Dispatchers.IO) {
		val fileName = buildSnapshotFileName(
			mangaTitle = mangaTitle,
			chapterNumber = chapterNumber,
			pageNumber = pageNumber,
			timestampMillis = System.currentTimeMillis(),
		)
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
			saveViaMediaStore(bitmap, fileName)
		} else {
			saveLegacy(bitmap, fileName)
		}
	}

	private suspend fun saveViaMediaStore(bitmap: Bitmap, fileName: String): Uri = runInterruptible {
		val resolver = context.contentResolver
		val values = ContentValues().apply {
			put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
			put(MediaStore.Images.Media.MIME_TYPE, MIME_PNG)
			put(MediaStore.Images.Media.RELATIVE_PATH, RELATIVE_PICTURES_DIR)
			put(MediaStore.Images.Media.IS_PENDING, 1)
		}
		val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
			?: throw IOException("Failed to create MediaStore entry for $fileName")
		try {
			resolver.openOutputStream(uri)?.use { out ->
				if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
					throw IOException("Failed to encode snapshot PNG")
				}
			} ?: throw IOException("Failed to open MediaStore output stream")
			values.clear()
			values.put(MediaStore.Images.Media.IS_PENDING, 0)
			resolver.update(uri, values, null, null)
			uri
		} catch (e: Throwable) {
			resolver.delete(uri, null, null)
			throw e
		}
	}

	@Suppress("DEPRECATION")
	private suspend fun saveLegacy(bitmap: Bitmap, fileName: String): Uri = runInterruptible {
		val publicPictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
		val publicDir = File(publicPictures, APP_DIR_NAME)
		val targetDir = if ((publicDir.exists() || publicDir.mkdirs()) && publicDir.canWrite()) {
			publicDir
		} else {
			val fallback = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), APP_DIR_NAME)
			if (!fallback.exists() && !fallback.mkdirs()) {
				throw IOException("Cannot create snapshot directory")
			}
			fallback
		}
		val file = File(targetDir, fileName)
		file.outputStream().use { out ->
			if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
				file.delete()
				throw IOException("Failed to encode snapshot PNG")
			}
		}
		if (targetDir == publicDir) {
			MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(MIME_PNG), null)
		}
		FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.files", file)
	}

	companion object {

		private const val APP_DIR_NAME = "MangZenn"
		private const val MIME_PNG = "image/png"
		private val RELATIVE_PICTURES_DIR = "${Environment.DIRECTORY_PICTURES}/$APP_DIR_NAME"
		private const val MAX_TITLE_LENGTH = 24

		internal fun buildSnapshotFileName(
			mangaTitle: String?,
			chapterNumber: Float?,
			pageNumber: Int?,
			timestampMillis: Long,
		): String {
			val safeTitle = mangaTitle?.trim()
				?.takeIf { it.isNotEmpty() }
				?.toFileNameSafe()
				?.trim('_')
				?.take(MAX_TITLE_LENGTH)
				?.trimEnd('_')
				?.takeIf { it.isNotEmpty() }
				?: "Manga"
			val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(Date(timestampMillis))
			return buildString {
				append(safeTitle)
				if (chapterNumber != null && chapterNumber > 0f) {
					append("-Ch")
					val asInt = chapterNumber.toInt()
					if (chapterNumber == asInt.toFloat()) {
						append(asInt)
					} else {
						append(chapterNumber)
					}
				}
				if (pageNumber != null && pageNumber > 0) {
					append("-P")
					append(pageNumber)
				}
				append('_')
				append(stamp)
				append(".png")
			}
		}
	}
}
