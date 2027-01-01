package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AspectRatioMode
import com.example.model.EditorSnapshot
import com.example.model.ExportConfig
import com.example.model.ExportFps
import com.example.model.ExportQuality
import com.example.model.ExportResolution
import com.example.model.MergeState
import com.example.model.formatFileSize
import com.example.model.formatMillis
import com.example.ui.components.VideoPlayerView
import com.example.ui.theme.CardBackground
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MainBackground
import com.example.ui.theme.MainText
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedText
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.SecondaryCyan
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SuccessGreen

@Composable
fun ExportScreen(
    projectTitle: String,
    editorState: EditorSnapshot,
    exportConfig: ExportConfig,
    mergeState: MergeState,
    onSelectResolution: (ExportResolution) -> Unit,
    onSelectFps: (ExportFps) -> Unit,
    onSelectQuality: (ExportQuality) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onResetMergeState: () -> Unit,
    onSaveToGallery: (onSuccess: (String) -> Unit, onError: (String) -> Unit) -> Unit,
    onShareVideo: () -> Unit,
    onBackToEditor: () -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val estimatedBytes = remember(editorState.totalDurationMs, exportConfig) {
        exportConfig.estimateOutputBytes(editorState.totalDurationMs)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MainBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Surface(
                color = CardBackground,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (mergeState is MergeState.Merging) {
                                    onCancelExport()
                                } else {
                                    onResetMergeState()
                                    onBackToEditor()
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("export_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MainText
                            )
                        }
                        Text(
                            text = "Export Video",
                            style = MaterialTheme.typography.titleLarge,
                            color = MainText
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ElevatedSurface,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = "MP4 • H.264",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            when (mergeState) {
                is MergeState.Merging -> {
                    ExportProgressContent(
                        state = mergeState,
                        onCancel = onCancelExport
                    )
                }

                is MergeState.Success -> {
                    ExportCompletedContent(
                        state = mergeState,
                        onSaveToGallery = {
                            onSaveToGallery(
                                { msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() },
                                { err -> Toast.makeText(context, err, Toast.LENGTH_LONG).show() }
                            )
                        },
                        onShare = onShareVideo,
                        onExportAgain = onResetMergeState,
                        onDoneHome = {
                            onResetMergeState()
                            onBackToHome()
                        }
                    )
                }

                is MergeState.Error -> {
                    ExportErrorContent(
                        errorMessage = mergeState.errorMessage,
                        onRetry = onStartExport,
                        onBack = onResetMergeState
                    )
                }

                MergeState.Idle -> {
                    ExportConfigurationContent(
                        projectTitle = projectTitle,
                        clipCount = editorState.clips.size,
                        totalDurationMs = editorState.totalDurationMs,
                        aspectRatio = editorState.aspectRatio,
                        hasMusic = editorState.backgroundMusic != null,
                        estimatedBytes = estimatedBytes,
                        exportConfig = exportConfig,
                        onSelectResolution = onSelectResolution,
                        onSelectFps = onSelectFps,
                        onSelectQuality = onSelectQuality,
                        onStartExport = onStartExport
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportConfigurationContent(
    projectTitle: String,
    clipCount: Int,
    totalDurationMs: Long,
    aspectRatio: AspectRatioMode,
    hasMusic: Boolean,
    estimatedBytes: Long,
    exportConfig: ExportConfig,
    onSelectResolution: (ExportResolution) -> Unit,
    onSelectFps: (ExportFps) -> Unit,
    onSelectQuality: (ExportQuality) -> Unit,
    onStartExport: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Project Summary & Estimated Size Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardBackground,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = projectTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MainText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SummaryMetric(label = "CLIPS", value = "$clipCount")
                        SummaryMetric(label = "DURATION", value = formatMillis(totalDurationMs))
                        SummaryMetric(label = "ASPECT", value = aspectRatio.label)
                        SummaryMetric(
                            label = "EST. SIZE",
                            value = "~${formatFileSize(estimatedBytes)}",
                            highlight = true
                        )
                    }
                    if (hasMusic) {
                        Text(
                            text = "Includes mixed background music & synchronized audio tracks.",
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryCyan
                        )
                    }
                }
            }
        }

        // Resolution Selection
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardBackground,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MovieCreation,
                            contentDescription = null,
                            tint = SecondaryCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Resolution",
                            style = MaterialTheme.typography.titleMedium,
                            color = MainText
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val firstRow = listOf(
                            ExportResolution.HD_720P,
                            ExportResolution.FHD_1080P,
                            ExportResolution.QHD_2K
                        )
                        val secondRow = listOf(
                            ExportResolution.UHD_4K,
                            ExportResolution.ORIGINAL
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            firstRow.forEach { res ->
                                ResolutionOptionChip(
                                    res = res,
                                    selected = exportConfig.resolution == res,
                                    onClick = { onSelectResolution(res) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            secondRow.forEach { res ->
                                ResolutionOptionChip(
                                    res = res,
                                    selected = exportConfig.resolution == res,
                                    onClick = { onSelectResolution(res) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Text(
                        text = exportConfig.resolution.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                }
            }
        }

        // Frame Rate Selection
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardBackground,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = PrimaryViolet,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Frame Rate",
                            style = MaterialTheme.typography.titleMedium,
                            color = MainText
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExportFps.entries.forEach { fps ->
                            val selected = exportConfig.fps == fps
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectFps(fps) }
                                    .testTag("export_fps_${fps.fps}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) PrimaryViolet.copy(alpha = 0.22f) else ElevatedSurface,
                                border = BorderStroke(1.5.dp, if (selected) PrimaryViolet else SubtleBorder)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = fps.label,
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) SecondaryCyan else MainText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quality Selection
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardBackground,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = SecondaryCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Encoding Quality",
                            style = MaterialTheme.typography.titleMedium,
                            color = MainText
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExportQuality.entries.forEach { quality ->
                            val selected = exportConfig.quality == quality
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectQuality(quality) }
                                    .testTag("export_quality_${quality.name}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) PrimaryViolet.copy(alpha = 0.22f) else ElevatedSurface,
                                border = BorderStroke(1.5.dp, if (selected) PrimaryViolet else SubtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = quality.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) SecondaryCyan else MainText
                                    )
                                    Text(
                                        text = quality.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SecondaryText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Start Export Button
        item {
            Button(
                onClick = onStartExport,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("start_export_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryViolet,
                    contentColor = MainText
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MovieCreation,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Export MP4 (${exportConfig.resolution.shortLabel} • ${exportConfig.fps.fps} FPS)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun ResolutionOptionChip(
    res: ExportResolution,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("export_res_${res.name}"),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) PrimaryViolet.copy(alpha = 0.22f) else ElevatedSurface,
        border = BorderStroke(1.5.dp, if (selected) PrimaryViolet else SubtleBorder)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = res.shortLabel,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) SecondaryCyan else MainText
            )
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SecondaryText
        )
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlight) SecondaryCyan else MainText
        )
    }
}

@Composable
private fun ExportProgressContent(
    state: MergeState.Merging,
    onCancel: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (state.progressPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "exportProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardBackground,
            border = BorderStroke(1.dp, PrimaryViolet.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("export_progress_card")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Rendering Merged Video",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MainText
                )

                Text(
                    text = state.phaseMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                    textAlign = TextAlign.Center
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(132.dp)
                ) {
                    CircularProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.size(132.dp),
                        color = SecondaryCyan,
                        trackColor = ElevatedSurface,
                        strokeWidth = 9.dp,
                        strokeCap = StrokeCap.Round
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${state.progressPercent}%",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MainText
                        )
                        Text(
                            text = "${state.elapsedSeconds}s elapsed",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryText
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = PrimaryViolet,
                    trackColor = ElevatedSurface,
                    strokeCap = StrokeCap.Round
                )

                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("cancel_export_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Default.Close, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel Export", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ExportCompletedContent(
    state: MergeState.Success,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit,
    onExportAgain: () -> Unit,
    onDoneHome: () -> Unit
) {
    var savedToGallery by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .testTag("export_completed_view"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SuccessGreen.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = SuccessGreen,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(
                            text = "Export Complete!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MainText
                        )
                        Text(
                            text = "Your MP4 video is merged and ready to save or share.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryText
                        )
                    }
                }
            }
        }

        item {
            VideoPlayerView(
                videoUri = state.outputUri,
                autoPlay = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardBackground,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SummaryMetric(label = "RESOLUTION", value = state.resolutionText)
                    SummaryMetric(label = "FRAME RATE", value = state.fpsText)
                    SummaryMetric(label = "DURATION", value = formatMillis(state.totalDurationMs))
                    SummaryMetric(
                        label = "FILE SIZE",
                        value = formatFileSize(state.outputSizeBytes),
                        highlight = true
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        savedToGallery = true
                        onSaveToGallery()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_to_gallery_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (savedToGallery) SuccessGreen else PrimaryViolet,
                        contentColor = MainText
                    )
                ) {
                    Icon(
                        imageVector = if (savedToGallery) Icons.Default.CheckCircle else Icons.Default.Download,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (savedToGallery) "Saved to Android Gallery" else "Save to Android Gallery",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("share_exported_video_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MainText,
                            containerColor = CardBackground
                        ),
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = SecondaryCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onDoneHome,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("export_done_home_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MainText,
                            containerColor = CardBackground
                        ),
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            tint = PrimaryViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Home", fontWeight = FontWeight.SemiBold)
                    }
                }

                OutlinedButton(
                    onClick = onExportAgain,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SubtleBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SecondaryText)
                ) {
                    Text("Change Export Settings & Re-export")
                }
            }
        }
    }
}

@Composable
private fun ExportErrorContent(
    errorMessage: String,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardBackground,
            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = "Error",
                    tint = ErrorRed,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Export Interrupted",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MainText
                )
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SubtleBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MainText)
                    ) {
                        Text("Adjust Settings")
                    }
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
