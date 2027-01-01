package com.example.model

import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import java.util.Locale
import java.util.UUID

data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri? = null,
    val displayName: String,
    val durationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val width: Int,
    val height: Int,
    val fps: Float = 30f,
    val sizeBytes: Long,
    val formatLabel: String = "MP4",
    val thumbnailBitmap: Bitmap? = null,
    val isSample: Boolean = false
) {
    val isTrimmed: Boolean
        get() = trimStartMs > 100L || (durationMs > 0L && trimEndMs < durationMs - 100L)

    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)

    val durationFormatted: String
        get() = formatMillis(effectiveDurationMs)

    val originalDurationFormatted: String
        get() = formatMillis(durationMs)

    val sizeFormatted: String
        get() = formatFileSize(sizeBytes)

    val resolutionFormatted: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "Auto"
}

data class StagedVideo(
    val clip: VideoClip,
    val isSelected: Boolean = true
)

data class BackgroundMusic(
    val uri: Uri,
    val displayName: String,
    val durationMs: Long = 0L,
    val isDemo: Boolean = false
) {
    val durationFormatted: String
        get() = if (durationMs > 0L) formatMillis(durationMs) else "Audio"
}

enum class AspectRatioMode(val label: String, val ratio: Float?) {
    AUTO_FIT("Auto", null),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    PORTRAIT_9_16("9:16", 9f / 16f),
    SQUARE_1_1("1:1", 1f),
    SOCIAL_4_5("4:5", 4f / 5f)
}

enum class ExportResolution(
    val title: String,
    val shortLabel: String,
    val subtitle: String,
    val targetShortSide: Int,
    val baseBitrateMbps: Float
) {
    HD_720P("720p HD", "720p", "1280×720 • Fast & Light", 720, 4.5f),
    FHD_1080P("1080p FHD", "1080p", "1920×1080 • Crisp Standard", 1080, 9.0f),
    QHD_2K("2K QHD", "2K", "2560×1440 • High Clarity", 1440, 16.0f),
    UHD_4K("4K UHD", "4K", "3840×2160 • Ultra Detail", 2160, 32.0f),
    ORIGINAL("Original", "Source", "Keep native clip size", 0, 10.0f)
}

enum class ExportFps(val fps: Int, val label: String) {
    FPS_24(24, "24 FPS"),
    FPS_30(30, "30 FPS"),
    FPS_60(60, "60 FPS")
}

enum class ExportQuality(val label: String, val bitrateMultiplier: Float, val description: String) {
    LOW("Low", 0.55f, "Smaller file size"),
    MEDIUM("Medium", 1.0f, "Balanced quality"),
    HIGH("High", 1.65f, "Maximum crispness")
}

data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.FHD_1080P,
    val fps: ExportFps = ExportFps.FPS_30,
    val quality: ExportQuality = ExportQuality.HIGH
) {
    fun estimateOutputBytes(totalDurationMs: Long): Long {
        if (totalDurationMs <= 0L) return 0L
        val fpsScale = when (fps) {
            ExportFps.FPS_24 -> 0.85f
            ExportFps.FPS_30 -> 1.0f
            ExportFps.FPS_60 -> 1.45f
        }
        val videoBps = (resolution.baseBitrateMbps * 1_000_000f * quality.bitrateMultiplier * fpsScale).toLong()
        val audioBps = 192_000L
        val seconds = totalDurationMs / 1000.0
        return (((videoBps + audioBps) / 8.0) * seconds).toLong()
    }

    fun targetBitrateBps(): Int {
        val fpsScale = when (fps) {
            ExportFps.FPS_24 -> 0.85f
            ExportFps.FPS_30 -> 1.0f
            ExportFps.FPS_60 -> 1.45f
        }
        return (resolution.baseBitrateMbps * 1_000_000f * quality.bitrateMultiplier * fpsScale).toInt()
            .coerceIn(1_000_000, 60_000_000)
    }
}

data class EditorSnapshot(
    val clips: List<VideoClip> = emptyList(),
    val backgroundMusic: BackgroundMusic? = null,
    val videoVolume: Float = 1.0f,
    val musicVolume: Float = 0.45f,
    val smoothTransitions: Boolean = false,
    val aspectRatio: AspectRatioMode = AspectRatioMode.AUTO_FIT
) {
    val totalDurationMs: Long
        get() = clips.sumOf { it.effectiveDurationMs }
}

data class ProjectSummary(
    val id: String,
    val title: String,
    val clipCount: Int,
    val totalDurationMs: Long,
    val thumbnailPath: String?,
    val updatedAt: Long
) {
    val durationFormatted: String
        get() = formatMillis(totalDurationMs)
}

data class AppSettings(
    val defaultResolution: ExportResolution = ExportResolution.FHD_1080P,
    val defaultFps: ExportFps = ExportFps.FPS_30,
    val defaultQuality: ExportQuality = ExportQuality.HIGH,
    val defaultTransitions: Boolean = false
)

sealed interface MergeState {
    data object Idle : MergeState
    data class Merging(
        val progressPercent: Int,
        val phaseMessage: String,
        val elapsedSeconds: Int = 0
    ) : MergeState
    data class Success(
        val outputUri: Uri,
        val outputFile: File,
        val totalDurationMs: Long,
        val outputSizeBytes: Long,
        val resolutionText: String,
        val fpsText: String
    ) : MergeState
    data class Error(val errorMessage: String) : MergeState
}

fun formatMillis(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatMillisPrecise(millis: Long): String {
    val clamped = millis.coerceAtLeast(0)
    val totalSeconds = clamped / 1000
    val tenths = (clamped % 1000) / 100
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
}

fun formatFileSize(sizeBytes: Long): String {
    if (sizeBytes <= 0L) return "0 KB"
    val kb = sizeBytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}
