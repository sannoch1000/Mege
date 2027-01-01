package com.example

import com.example.model.EditorSnapshot
import com.example.model.ExportConfig
import com.example.model.ExportFps
import com.example.model.ExportQuality
import com.example.model.ExportResolution
import com.example.model.VideoClip
import com.example.model.formatMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testVideoClipTrimAndFormattingHelpers() {
        val clip = VideoClip(
            uri = null,
            displayName = "demo_clip.mp4",
            durationMs = 65000L,
            trimStartMs = 5000L,
            trimEndMs = 25000L,
            width = 1920,
            height = 1080,
            sizeBytes = 10 * 1024 * 1024L
        )

        assertTrue(clip.isTrimmed)
        assertEquals(20000L, clip.effectiveDurationMs)
        assertEquals("00:20", clip.durationFormatted)
        assertEquals("01:05", clip.originalDurationFormatted)
        assertEquals("1920x1080", clip.resolutionFormatted)
        assertEquals("10.0 MB", clip.sizeFormatted)
    }

    @Test
    fun testExportResolutionAndEstimationPresets() {
        assertEquals(720, ExportResolution.HD_720P.targetShortSide)
        assertEquals(1080, ExportResolution.FHD_1080P.targetShortSide)
        assertEquals(1440, ExportResolution.QHD_2K.targetShortSide)
        assertEquals(2160, ExportResolution.UHD_4K.targetShortSide)
        assertEquals(0, ExportResolution.ORIGINAL.targetShortSide)

        val lowConfig = ExportConfig(ExportResolution.HD_720P, ExportFps.FPS_24, ExportQuality.LOW)
        val highConfig = ExportConfig(ExportResolution.UHD_4K, ExportFps.FPS_60, ExportQuality.HIGH)

        assertTrue(highConfig.estimateOutputBytes(10_000L) > lowConfig.estimateOutputBytes(10_000L))
    }

    @Test
    fun testEditorSnapshotTotalDuration() {
        val clip1 = VideoClip(
            displayName = "a.mp4",
            durationMs = 10000L,
            trimStartMs = 2000L,
            trimEndMs = 8000L,
            width = 1280,
            height = 720,
            sizeBytes = 1024L
        )
        val clip2 = VideoClip(
            displayName = "b.mp4",
            durationMs = 4000L,
            width = 1280,
            height = 720,
            sizeBytes = 1024L
        )
        assertFalse(clip2.isTrimmed)

        val snapshot = EditorSnapshot(clips = listOf(clip1, clip2))
        assertEquals(10000L, snapshot.totalDurationMs)
        assertEquals("00:10", formatMillis(snapshot.totalDurationMs))
    }
}
