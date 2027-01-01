package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import com.example.model.BackgroundMusic
import com.example.model.VideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

object VideoUtils {
    private const val TAG = "VideoUtils"

    suspend fun extractVideoInfo(
        context: Context,
        uri: Uri,
        fallbackName: String? = null
    ): VideoClip? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)

            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val fps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                ?.toFloatOrNull() ?: 30f

            if (rotation == 90 || rotation == 270) {
                val temp = width
                width = height
                height = temp
            }

            val thumbnail = extractScaledThumbnail(retriever, width, height)

            var displayName = fallbackName
            var sizeBytes = 0L

            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (displayName == null && nameIndex >= 0) {
                            displayName = cursor.getString(nameIndex)
                        }
                        if (sizeIndex >= 0) {
                            sizeBytes = cursor.getLong(sizeIndex)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Content resolver query failed: ${e.message}")
            }

            if (displayName.isNullOrBlank()) {
                displayName = uri.lastPathSegment ?: "clip_${UUID.randomUUID().toString().take(6)}.mp4"
            }

            if (sizeBytes <= 0L && uri.scheme == "file") {
                uri.path?.let { p ->
                    val f = File(p)
                    if (f.exists()) sizeBytes = f.length()
                }
            }

            val formatLabel = detectFormatLabel(context, uri, displayName!!)

            VideoClip(
                uri = uri,
                displayName = displayName!!,
                durationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs,
                width = width,
                height = height,
                fps = fps,
                sizeBytes = sizeBytes,
                formatLabel = formatLabel,
                thumbnailBitmap = thumbnail
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to inspect video $uri", e)
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun extractThumbnailOnly(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 320
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 180
            extractScaledThumbnail(retriever, width, height)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractScaledThumbnail(
        retriever: MediaMetadataRetriever,
        width: Int,
        height: Int
    ): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && width > 0 && height > 0) {
                val targetW = 320
                val targetH = ((320.0 / width) * height).toInt().coerceIn(140, 480)
                retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetW, targetH)
            } else {
                retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not extract thumbnail frame: ${e.message}")
            null
        }
    }

    private fun detectFormatLabel(context: Context, uri: Uri, displayName: String): String {
        val ext = displayName.substringAfterLast('.', "").uppercase(Locale.US)
        if (ext in listOf("MP4", "MOV", "MKV", "AVI", "WEBM", "3GP", "M4V")) {
            return ext
        }
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        return when {
            mime.contains("quicktime") -> "MOV"
            mime.contains("matroska") -> "MKV"
            mime.contains("webm") -> "WEBM"
            mime.contains("3gpp") -> "3GP"
            else -> "MP4"
        }
    }

    suspend fun extractAudioInfo(
        context: Context,
        uri: Uri,
        fallbackName: String? = null,
        isDemo: Boolean = false
    ): BackgroundMusic? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            var displayName = fallbackName
            if (displayName.isNullOrBlank()) {
                runCatching {
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (cursor.moveToFirst() && nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)
                        }
                    }
                }
            }
            if (displayName.isNullOrBlank()) {
                displayName = uri.lastPathSegment ?: "Background Track"
            }

            BackgroundMusic(
                uri = uri,
                displayName = displayName!!,
                durationMs = durationMs,
                isDemo = isDemo
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to inspect audio $uri", e)
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun copyRawResourceToCache(context: Context, resId: Int, filename: String): Uri =
        withContext(Dispatchers.IO) {
            val destination = File(context.cacheDir, filename)
            if (!destination.exists() || destination.length() == 0L) {
                context.resources.openRawResource(resId).use { input ->
                    FileOutputStream(destination).use { output ->
                        input.copyTo(output)
                    }
                }
            }
            Uri.fromFile(destination)
        }

    suspend fun saveVideoToGallery(context: Context, sourceFile: File, title: String): Uri? =
        withContext(Dispatchers.IO) {
            try {
                val safeTitle = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "VideoMerger" }
                val filename = "${safeTitle}_${System.currentTimeMillis()}.mp4"

                val contentValues = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.TITLE, safeTitle)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/VideoMerger")
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                }

                val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }

                val itemUri = context.contentResolver.insert(collectionUri, contentValues)
                    ?: return@withContext null

                context.contentResolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Video.Media.IS_PENDING, 0)
                    context.contentResolver.update(itemUri, contentValues, null, null)
                }

                itemUri
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save video to gallery", e)
                null
            }
        }

    fun shareVideo(context: Context, videoFile: File) {
        try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                videoFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(shareIntent, "Share Merged Video"))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share video", e)
        }
    }

    suspend fun getTempCacheSizeBytes(context: Context): Long = withContext(Dispatchers.IO) {
        context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun clearTempCache(context: Context) = withContext(Dispatchers.IO) {
        context.cacheDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("merged_") || file.name.startsWith("demo_")) {
                runCatching { file.deleteRecursively() }
            }
        }
    }
}
