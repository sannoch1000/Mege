package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.AspectRatioMode
import com.example.model.EditorSnapshot
import com.example.model.VideoClip
import com.example.model.formatMillis
import com.example.ui.components.TimelinePreviewPlayer
import com.example.ui.components.TrimClipDialog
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
import kotlin.math.roundToInt

@Composable
fun VideoEditorScreen(
    projectTitle: String,
    editorState: EditorSnapshot,
    selectedClipId: String?,
    canUndo: Boolean,
    canRedo: Boolean,
    onUpdateTitle: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectClip: (String) -> Unit,
    onMoveClip: (Int, Int) -> Unit,
    onMoveSelectedLeft: () -> Unit,
    onMoveSelectedRight: () -> Unit,
    onTrimClip: (String, Long, Long) -> Unit,
    onDuplicateClip: (String) -> Unit,
    onRemoveClip: (String) -> Unit,
    onAddMoreVideos: () -> Unit,
    onPickMusicUri: (Uri) -> Unit,
    onLoadDemoMusic: () -> Unit,
    onRemoveMusic: () -> Unit,
    onVideoVolumeLive: (Float) -> Unit,
    onMusicVolumeLive: (Float) -> Unit,
    onCommitVolumeChange: (EditorSnapshot) -> Unit,
    onSetAspectRatio: (AspectRatioMode) -> Unit,
    onSetSmoothTransitions: (Boolean) -> Unit,
    onProceedToExport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clips = editorState.clips
    val selectedIndex = clips.indexOfFirst { it.id == selectedClipId }.takeIf { it >= 0 } ?: 0
    val selectedClip = clips.getOrNull(selectedIndex)

    var showRenameDialog by remember { mutableStateOf(false) }
    var clipToTrim by remember { mutableStateOf<VideoClip?>(null) }
    var preVolumeSnapshot by remember { mutableStateOf<EditorSnapshot?>(null) }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickMusicUri(uri)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MainBackground,
        bottomBar = {
            if (clips.isNotEmpty()) {
                Surface(
                    color = CardBackground,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onAddMoreVideos,
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("editor_add_more_bottom_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MainText,
                                containerColor = ElevatedSurface
                            ),
                            border = BorderStroke(1.dp, SubtleBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add more videos",
                                tint = SecondaryCyan
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = onProceedToExport,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("editor_merge_export_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryViolet,
                                contentColor = MainText
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Merge & Export (${formatMillis(editorState.totalDurationMs)})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Editor Top Bar with Back, Title, Undo, Redo
            Surface(
                color = CardBackground,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("editor_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MainText
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showRenameDialog = true }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = projectTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MainText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Rename project",
                                tint = SecondaryText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onUndo,
                            enabled = canUndo,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("editor_undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) MainText else MutedText.copy(alpha = 0.4f)
                            )
                        }

                        IconButton(
                            onClick = onRedo,
                            enabled = canRedo,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("editor_redo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) MainText else MutedText.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }

            if (clips.isEmpty()) {
                // Empty Timeline State
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Your Timeline is Empty",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MainText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Add two or more video clips to arrange, trim, and merge them together.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = onAddMoreVideos,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Select Videos", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Large Video Preview Player
                    item {
                        TimelinePreviewPlayer(
                            clips = clips,
                            backgroundMusic = editorState.backgroundMusic,
                            videoVolume = editorState.videoVolume,
                            musicVolume = editorState.musicVolume,
                            aspectRatio = editorState.aspectRatio,
                            selectedClipId = selectedClip?.id,
                            onActiveClipChanged = onSelectClip
                        )
                    }

                    // 2. Horizontal Timeline with Thumbnails + Drag & Drop
                    item {
                        HorizontalClipTimelineCard(
                            clips = clips,
                            selectedIndex = selectedIndex,
                            selectedClip = selectedClip,
                            totalDurationMs = editorState.totalDurationMs,
                            onSelectClip = onSelectClip,
                            onMoveClip = onMoveClip,
                            onMoveLeft = onMoveSelectedLeft,
                            onMoveRight = onMoveSelectedRight,
                            onTrimClick = { selectedClip?.let { clipToTrim = it } },
                            onDuplicateClick = { selectedClip?.let { onDuplicateClip(it.id) } },
                            onDeleteClick = { selectedClip?.let { onRemoveClip(it.id) } }
                        )
                    }

                    // 3. Background Music & Volume Mixing Card
                    item {
                        AudioMixingCard(
                            editorState = editorState,
                            onPickMusic = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            onLoadDemoMusic = onLoadDemoMusic,
                            onRemoveMusic = onRemoveMusic,
                            onVideoVolumeChanging = { v ->
                                if (preVolumeSnapshot == null) preVolumeSnapshot = editorState
                                onVideoVolumeLive(v)
                            },
                            onMusicVolumeChanging = { v ->
                                if (preVolumeSnapshot == null) preVolumeSnapshot = editorState
                                onMusicVolumeLive(v)
                            },
                            onVolumeChangeFinished = {
                                preVolumeSnapshot?.let { snap ->
                                    onCommitVolumeChange(snap)
                                    preVolumeSnapshot = null
                                }
                            }
                        )
                    }

                    // 4. Merge Settings Card (Aspect Ratio & Smooth Transitions)
                    item {
                        MergeSettingsCard(
                            aspectRatio = editorState.aspectRatio,
                            smoothTransitions = editorState.smoothTransitions,
                            onSelectAspectRatio = onSetAspectRatio,
                            onToggleTransitions = onSetSmoothTransitions
                        )
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    // Rename Project Dialog
    if (showRenameDialog) {
        var draftTitle by remember(projectTitle) { mutableStateOf(projectTitle) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = CardBackground,
            title = { Text("Rename Project", color = MainText) },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    singleLine = true,
                    label = { Text("Project Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryViolet,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = MainText,
                        unfocusedTextColor = MainText,
                        focusedLabelColor = SecondaryCyan,
                        unfocusedLabelColor = SecondaryText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateTitle(draftTitle.trim().ifBlank { "Untitled Project" })
                        showRenameDialog = false
                    }
                ) {
                    Text("Save", color = SecondaryCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = SecondaryText)
                }
            }
        )
    }

    // Trim Clip Dialog
    clipToTrim?.let { targetClip ->
        TrimClipDialog(
            clip = targetClip,
            onApplyTrim = { startMs, endMs ->
                onTrimClip(targetClip.id, startMs, endMs)
                clipToTrim = null
            },
            onDismiss = { clipToTrim = null }
        )
    }
}

@Composable
private fun HorizontalClipTimelineCard(
    clips: List<VideoClip>,
    selectedIndex: Int,
    selectedClip: VideoClip?,
    totalDurationMs: Long,
    onSelectClip: (String) -> Unit,
    onMoveClip: (Int, Int) -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onTrimClick: () -> Unit,
    onDuplicateClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val cardStridePx = with(density) { 116.dp.toPx() }

    var draggingClipId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DragIndicator,
                        contentDescription = null,
                        tint = SecondaryCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Timeline (${clips.size} clips)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MainText
                    )
                }

                Text(
                    text = "Hold & drag to reorder • ${formatMillis(totalDurationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText
                )
            }

            // Horizontal Strip of Thumbnails with Drag-and-Drop
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("horizontal_timeline"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = clips,
                    key = { _, item -> item.id }
                ) { index, clip ->
                    val isSelected = clip.id == selectedClip?.id
                    val isDragging = draggingClipId == clip.id
                    val borderColor by animateColorAsState(
                        targetValue = when {
                            isDragging -> SecondaryCyan
                            isSelected -> PrimaryViolet
                            else -> SubtleBorder
                        },
                        label = "clipBorder"
                    )

                    Box(
                        modifier = Modifier
                            .zIndex(if (isDragging) 10f else 0f)
                            .offset {
                                IntOffset(if (isDragging) dragOffsetX.roundToInt() else 0, 0)
                            }
                            .width(108.dp)
                            .height(82.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ElevatedSurface)
                            .pointerInput(clip.id, clips.size) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingClipId = clip.id
                                        dragOffsetX = 0f
                                        onSelectClip(clip.id)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetX += dragAmount.x
                                        val currentIdx = clips.indexOfFirst { it.id == clip.id }
                                        if (currentIdx >= 0) {
                                            if (dragOffsetX > cardStridePx * 0.65f && currentIdx < clips.lastIndex) {
                                                onMoveClip(currentIdx, currentIdx + 1)
                                                dragOffsetX -= cardStridePx
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else if (dragOffsetX < -cardStridePx * 0.65f && currentIdx > 0) {
                                                onMoveClip(currentIdx, currentIdx - 1)
                                                dragOffsetX += cardStridePx
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        draggingClipId = null
                                        dragOffsetX = 0f
                                    },
                                    onDragCancel = {
                                        draggingClipId = null
                                        dragOffsetX = 0f
                                    }
                                )
                            }
                            .clickable { onSelectClip(clip.id) }
                            .testTag("timeline_clip_$index")
                    ) {
                        if (clip.thumbnailBitmap != null) {
                            Image(
                                bitmap = clip.thumbnailBitmap.asImageBitmap(),
                                contentDescription = clip.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = MutedText
                                )
                            }
                        }

                        // Border overlay
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            border = BorderStroke(if (isSelected || isDragging) 2.5.dp else 1.dp, borderColor)
                        ) {}

                        // Top-left Order Number
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) PrimaryViolet else MainBackground.copy(alpha = 0.78f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(5.dp)
                        ) {
                            Text(
                                text = "#${index + 1}",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MainText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }

                        // Top-right TRIM pill if trimmed
                        if (clip.isTrimmed) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SecondaryCyan,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                            ) {
                                Text(
                                    text = "TRIM",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MainBackground,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }

                        // Bottom duration pill
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.78f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(5.dp)
                        ) {
                            Text(
                                text = clip.durationFormatted,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = MainText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Selected Clip Quick Action Strip (Touch-Friendly Controls)
            if (selectedClip != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElevatedSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onMoveLeft,
                                enabled = selectedIndex > 0,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("clip_move_left_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Move clip left",
                                    tint = if (selectedIndex > 0) SecondaryCyan else MutedText.copy(alpha = 0.35f)
                                )
                            }

                            IconButton(
                                onClick = onMoveRight,
                                enabled = selectedIndex < clips.lastIndex,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("clip_move_right_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Move clip right",
                                    tint = if (selectedIndex < clips.lastIndex) SecondaryCyan else MutedText.copy(alpha = 0.35f)
                                )
                            }
                        }

                        Button(
                            onClick = onTrimClick,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryViolet.copy(alpha = 0.22f),
                                contentColor = MainText
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("trim_selected_clip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCut,
                                contentDescription = "Trim",
                                tint = SecondaryCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Trim", style = MaterialTheme.typography.labelLarge)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onDuplicateClick,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("duplicate_selected_clip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Duplicate clip",
                                    tint = SecondaryText
                                )
                            }

                            IconButton(
                                onClick = onDeleteClick,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_selected_clip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Remove clip",
                                    tint = ErrorRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioMixingCard(
    editorState: EditorSnapshot,
    onPickMusic: () -> Unit,
    onLoadDemoMusic: () -> Unit,
    onRemoveMusic: () -> Unit,
    onVideoVolumeChanging: (Float) -> Unit,
    onMusicVolumeChanging: (Float) -> Unit,
    onVolumeChangeFinished: () -> Unit
) {
    val bgm = editorState.backgroundMusic

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LibraryMusic,
                    contentDescription = null,
                    tint = SecondaryCyan,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Audio & Background Music",
                    style = MaterialTheme.typography.titleMedium,
                    color = MainText
                )
            }

            if (bgm == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onPickMusic,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_music_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MainText,
                            containerColor = ElevatedSurface
                        ),
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = PrimaryViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Music", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onLoadDemoMusic,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_demo_music_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = SecondaryCyan,
                            containerColor = SecondaryCyan.copy(alpha = 0.08f)
                        ),
                        border = BorderStroke(1.dp, SecondaryCyan.copy(alpha = 0.35f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Demo Beat", fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PrimaryViolet.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, PrimaryViolet.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = PrimaryViolet,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = MainText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = bgm.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MainText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Loops automatically • ${bgm.durationFormatted}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryText
                                )
                            }
                        }

                        IconButton(
                            onClick = onRemoveMusic,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("remove_music_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove music",
                                tint = ErrorRed
                            )
                        }
                    }
                }
            }

            // Video Volume Slider
            VolumeSliderRow(
                label = "Video Volume",
                value = editorState.videoVolume,
                accentColor = SecondaryCyan,
                onValueChange = onVideoVolumeChanging,
                onValueChangeFinished = onVolumeChangeFinished,
                testTag = "video_volume_slider"
            )

            // Music Volume Slider (active when BGM added)
            if (bgm != null) {
                VolumeSliderRow(
                    label = "Music Volume",
                    value = editorState.musicVolume,
                    accentColor = PrimaryViolet,
                    onValueChange = onMusicVolumeChanging,
                    onValueChangeFinished = onVolumeChangeFinished,
                    testTag = "music_volume_slider"
                )
            }
        }
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    value: Float,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MainText
                )
            }
            Text(
                text = "${(value * 100).roundToInt()}%",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = ElevatedSurface
            )
        )
    }
}

@Composable
private fun MergeSettingsCard(
    aspectRatio: AspectRatioMode,
    smoothTransitions: Boolean,
    onSelectAspectRatio: (AspectRatioMode) -> Unit,
    onToggleTransitions: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MovieFilter,
                    contentDescription = null,
                    tint = PrimaryViolet,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Merge & Frame Settings",
                    style = MaterialTheme.typography.titleMedium,
                    color = MainText
                )
            }

            Text(
                text = "Output Aspect Ratio",
                style = MaterialTheme.typography.labelLarge,
                color = SecondaryText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AspectRatioMode.entries.forEach { mode ->
                    val selected = mode == aspectRatio
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectAspectRatio(mode) }
                            .testTag("aspect_ratio_${mode.name}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) PrimaryViolet.copy(alpha = 0.22f) else ElevatedSurface,
                        border = BorderStroke(1.dp, if (selected) PrimaryViolet else SubtleBorder)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) SecondaryCyan else SecondaryText
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElevatedSurface.copy(alpha = 0.7f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Smooth Transitions",
                        style = MaterialTheme.typography.titleSmall,
                        color = MainText
                    )
                    Text(
                        text = "Harmonizes brightness & frame pacing across mixed clips",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                }
                Switch(
                    checked = smoothTransitions,
                    onCheckedChange = onToggleTransitions,
                    modifier = Modifier.testTag("smooth_transitions_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MainText,
                        checkedTrackColor = PrimaryViolet,
                        uncheckedThumbColor = SecondaryText,
                        uncheckedTrackColor = CardBackground
                    )
                )
            }
        }
    }
}
