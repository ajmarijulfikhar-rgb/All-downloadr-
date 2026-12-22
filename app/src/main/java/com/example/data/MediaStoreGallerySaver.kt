package com.example.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * Saves downloaded media directly into the Android device Gallery / Music / Pictures apps via MediaStore.
 * Uses scoped MediaStore APIs on Android 10+ (zero broad storage permissions) and MediaScanner on Android 9-.
 */
object MediaStoreGallerySaver {
    fun saveToDeviceGallery(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String,
        mediaKind: MediaKind
    ): String? {
        if (!sourceFile.exists()) return null
        val safeMime = mimeType.ifBlank {
            when (mediaKind) {
                MediaKind.VIDEO -> "video/mp4"
                MediaKind.AUDIO -> "audio/mpeg"
                MediaKind.IMAGE -> "image/jpeg"
            }
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveScopedMediaStore(context, sourceFile, fileName, safeMime, mediaKind)
        } else {
            saveLegacyPublicStorage(context, sourceFile, fileName, safeMime, mediaKind)
        }
    }

    private fun saveScopedMediaStore(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String,
        mediaKind: MediaKind
    ): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val (collection, relativePath) = when (mediaKind) {
            MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                "${Environment.DIRECTORY_MOVIES}/AjmeriDownloader"
            MediaKind.AUDIO -> MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                "${Environment.DIRECTORY_MUSIC}/AjmeriDownloader"
            MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                "${Environment.DIRECTORY_PICTURES}/AjmeriDownloader"
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val itemUri: Uri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null
        return try {
            resolver.openOutputStream(itemUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: run {
                resolver.delete(itemUri, null, null)
                return null
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            itemUri.toString()
        } catch (_: Exception) {
            runCatching { resolver.delete(itemUri, null, null) }
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacyPublicStorage(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String,
        mediaKind: MediaKind
    ): String? {
        return runCatching {
            val baseDir = when (mediaKind) {
                MediaKind.VIDEO -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                MediaKind.AUDIO -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
                MediaKind.IMAGE -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            }
            val targetDir = File(baseDir, "AjmeriDownloader").apply { if (!exists()) mkdirs() }
            val dest = File(targetDir, fileName)
            sourceFile.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(
                context,
                arrayOf(dest.absolutePath),
                arrayOf(mimeType),
                null
            )
            Uri.fromFile(dest).toString()
        }.getOrNull()
    }
}
