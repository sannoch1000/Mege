package com.example.service

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.model.AspectRatioMode
import com.example.model.BackgroundMusic
import com.example.model.ExportConfig
import com.example.model.ExportResolution
import com.example.model.VideoClip
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
class VideoMergerEngine(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private var progressJob: Job? = null

    sealed interface MergeResult {
        data class Success(val file: File, val uri: Uri, val resolutionLabel: String) : MergeResult
        data class Failure(val message: String, val throwable: Throwable? = null) : MergeResult
        data object Cancelled : MergeResult
    }

    suspend fun mergeVideos(
        clips: List<VideoClip>,
        config: ExportConfig,
        aspectRatio: AspectRatioMode,
        backgroundMusic: BackgroundMusic?,
        videoVolume: Float,
        musicVolume: Float,
        smoothTransitions: Boolean,
        onProgress: (percent: Int, phase: String) -> Unit
    ): MergeResult = withContext(Dispatchers.Main) {
        if (clips.isEmpty()) {
            return@withContext MergeResult.Failure("No video clips selected to merge.")
        }

        val outputFileName = "merged_${System.currentTimeMillis()}.mp4"
        val outputFile = File(context.cacheDir, outputFileName)
        if (outputFile.exists()) {
            outputFile.delete()
        }

        onProgress(0, "Analyzing clips, trims, and audio tracks...")

        val deferredResult = CompletableDeferred<MergeResult>()

        try {
            val (targetWidth, targetHeight) = resolveOutputDimensions(
                clips = clips,
                resolution = config.resolution,
                aspectRatio = aspectRatio
            )

            // Video effects shared across clips so resolution, aspect ratio, and FPS are uniform
            val videoEffects = mutableListOf<Effect>()
            if (targetWidth > 0 && targetHeight > 0) {
                videoEffects.add(
                    Presentation.createForWidthAndHeight(
                        targetWidth,
                        targetHeight,
                        Presentation.LAYOUT_SCALE_TO_FIT
                    )
                )
            }
            if (smoothTransitions && clips.size > 1) {
                // Subtle color polish when smooth transition enhancement is enabled
                videoEffects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1.02f)
                        .setGreenScale(1.02f)
                        .setBlueScale(1.04f)
                        .build()
                )
            }
            videoEffects.add(
                FrameDropEffect.createDefaultFrameDropEffect(config.fps.fps.toFloat())
            )

            val shouldRemoveClipAudio = videoVolume <= 0.01f
            val clipAudioProcessors = if (!shouldRemoveClipAudio && videoVolume < 0.99f) {
                listOf(createVolumeProcessor(videoVolume))
            } else {
                emptyList()
            }

            val itemEffects = Effects(clipAudioProcessors, videoEffects)

            val editedItems = clips.mapNotNull { clip ->
                val clipUri = clip.uri ?: return@mapNotNull null
                val mediaItemBuilder = MediaItem.Builder().setUri(clipUri)

                if (clip.isTrimmed) {
                    mediaItemBuilder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 100L))
                            .build()
                    )
                }

                EditedMediaItem.Builder(mediaItemBuilder.build())
                    .setRemoveAudio(shouldRemoveClipAudio)
                    .setEffects(itemEffects)
                    .build()
            }

            if (editedItems.isEmpty()) {
                return@withContext MergeResult.Failure("No valid playable video clips found.")
            }

            val videoSequence = EditedMediaItemSequence.Builder(editedItems).build()

            val sequences = mutableListOf<EditedMediaItemSequence>(videoSequence)

            // Add looping background music track if selected
            if (backgroundMusic != null && musicVolume > 0.01f) {
                val musicAudioProcessors = if (musicVolume < 0.99f) {
                    listOf(createVolumeProcessor(musicVolume))
                } else {
                    emptyList()
                }
                val musicItem = EditedMediaItem.Builder(MediaItem.fromUri(backgroundMusic.uri))
                    .setRemoveVideo(true)
                    .setEffects(Effects(musicAudioProcessors, emptyList()))
                    .build()

                val musicSequence = EditedMediaItemSequence.Builder(listOf(musicItem))
                    .setIsLooping(true)
                    .build()
                sequences.add(musicSequence)
            }

            val composition = Composition.Builder(sequences).build()

            val videoEncoderSettings = VideoEncoderSettings.Builder()
                .setBitrate(config.targetBitrateBps())
                .build()

            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(videoEncoderSettings)
                .setEnableFallback(true)
                .build()

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    Log.d("VideoMergerEngine", "Export completed: ${outputFile.length()} bytes")
                    progressJob?.cancel()
                    onProgress(100, "Finalizing MP4...")
                    if (outputFile.exists() && outputFile.length() > 0L) {
                        val resLabel = "${targetWidth}×${targetHeight}"
                        deferredResult.complete(
                            MergeResult.Success(outputFile, Uri.fromFile(outputFile), resLabel)
                        )
                    } else {
                        deferredResult.complete(
                            MergeResult.Failure("Export finished, but the output file was empty.")
                        )
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    Log.e("VideoMergerEngine", "Export error", exportException)
                    progressJob?.cancel()
                    deferredResult.complete(
                        MergeResult.Failure(
                            exportException.message ?: "Video transcoding failed.",
                            exportException
                        )
                    )
                }
            }

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(listener)
                .build()

            activeTransformer = transformer

            onProgress(4, "Preparing ${targetWidth}×${targetHeight} @ ${config.fps.fps}fps pipeline...")
            transformer.start(composition, outputFile.absolutePath)

            val progressHolder = ProgressHolder()
            progressJob = CoroutineScope(Dispatchers.Main).launch {
                while (isActive && !deferredResult.isCompleted) {
                    delay(200)
                    try {
                        val state = transformer.getProgress(progressHolder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            val percent = progressHolder.progress.coerceIn(5, 99)
                            val phase = when {
                                percent < 25 -> "Decoding & aligning video streams ($percent%)..."
                                percent < 70 -> "Rendering ${config.resolution.shortLabel} & mixing audio ($percent%)..."
                                else -> "Muxing final MP4 container ($percent%)..."
                            }
                            onProgress(percent, phase)
                        }
                    } catch (e: Exception) {
                        Log.w("VideoMergerEngine", "Error querying progress: ${e.message}")
                    }
                }
            }

            deferredResult.await()
        } catch (e: Exception) {
            Log.e("VideoMergerEngine", "Failed to start merge process", e)
            progressJob?.cancel()
            MergeResult.Failure(e.message ?: "Failed to initiate video merger.", e)
        } finally {
            progressJob?.cancel()
            activeTransformer = null
        }
    }

    private fun createVolumeProcessor(volume: Float): AudioProcessor {
        val processor = ChannelMixingAudioProcessor()
        val safeVol = volume.coerceIn(0f, 1.5f)
        for (channels in 1..6) {
            val coefficients = FloatArray(channels * channels)
            for (c in 0 until channels) {
                coefficients[c * channels + c] = safeVol
            }
            processor.putChannelMixingMatrix(
                ChannelMixingMatrix(channels, channels, coefficients)
            )
        }
        return processor
    }

    private fun resolveOutputDimensions(
        clips: List<VideoClip>,
        resolution: ExportResolution,
        aspectRatio: AspectRatioMode
    ): Pair<Int, Int> {
        val first = clips.firstOrNull()
        val sourceW = (first?.width ?: 1280).coerceAtLeast(320)
        val sourceH = (first?.height ?: 720).coerceAtLeast(320)
        val sourceRatio = sourceW.toFloat() / sourceH.toFloat()

        val targetRatio = aspectRatio.ratio ?: sourceRatio

        if (resolution == ExportResolution.ORIGINAL) {
            val w = if (aspectRatio.ratio != null) {
                (sourceH * targetRatio).roundToInt()
            } else {
                sourceW
            }
            return makeEven(w) to makeEven(sourceH)
        }

        val shortSide = resolution.targetShortSide
        return if (targetRatio >= 1f) {
            val h = shortSide
            val w = (shortSide * targetRatio).roundToInt()
            makeEven(w) to makeEven(h)
        } else {
            val w = shortSide
            val h = (shortSide / targetRatio).roundToInt()
            makeEven(w) to makeEven(h)
        }
    }

    private fun makeEven(value: Int): Int {
        val clamped = value.coerceAtLeast(16)
        return if (clamped % 2 == 0) clamped else clamped - 1
    }

    fun cancelMerge() {
        try {
            progressJob?.cancel()
            activeTransformer?.cancel()
            activeTransformer = null
        } catch (e: Exception) {
            Log.w("VideoMergerEngine", "Exception while canceling transformer: ${e.message}")
        }
    }
}
