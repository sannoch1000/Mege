package com.example.ui.components

import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.model.AspectRatioMode
import com.example.model.BackgroundMusic
import com.example.model.VideoClip
import com.example.model.formatMillis
import com.example.ui.theme.CardBackground
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.MainBackground
import com.example.ui.theme.MainText
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.SecondaryCyan
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@OptIn(UnstableApi::class)
@Composable
fun TimelinePreviewPlayer(
    clips: List<VideoClip>,
    backgroundMusic: BackgroundMusic?,
    videoVolume: Float,
    musicVolume: Float,
    aspectRatio: AspectRatioMode,
    selectedClipId: String?,
    onActiveClipChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Key only on clip URIs + trim points so volume tweaks update live without rebuilding players
    val playlistKey = remember(clips) {
        clips.map { "${it.id}:${it.uri}:${it.trimStartMs}:${it.trimEndMs}" }
    }

    val videoPlayer = remember(playlistKey) {
        ExoPlayer.Builder(context).build().apply {
            val mediaItems = clips.mapNotNull { clip ->
                val uri = clip.uri ?: return@mapNotNull null
                val builder = MediaItem.Builder().setUri(uri)
                if (clip.isTrimmed) {
                    builder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 100L))
                            .build()
                    )
                }
                builder.build()
            }
            setMediaItems(mediaItems)
            prepare()
            playWhenReady = false
        }
    }

    val musicPlayer = remember(backgroundMusic?.uri) {
        backgroundMusic?.let { music ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(music.uri))
                repeatMode = Player.REPEAT_MODE_ALL
                prepare()
                playWhenReady = false
            }
        }
    }

    // Live volume sync
    LaunchedEffect(videoPlayer, videoVolume) {
        videoPlayer.volume = videoVolume.coerceIn(0f, 1f)
    }
    LaunchedEffect(musicPlayer, musicVolume) {
        musicPlayer?.volume = musicVolume.coerceIn(0f, 1f)
    }

    val totalTimelineDurationMs = remember(clips) {
        clips.sumOf { it.effectiveDurationMs }.coerceAtLeast(1L)
    }

    var isPlaying by remember { mutableStateOf(false) }
    var isEnded by remember { mutableStateOf(false) }
    var currentMediaIndex by remember { mutableIntStateOf(0) }
    var globalPositionMs by remember { mutableLongStateOf(0L) }

    // Jump to selected clip when user taps a clip on the timeline while paused
    LaunchedEffect(selectedClipId, playlistKey) {
        if (!isPlaying && selectedClipId != null) {
            val idx = clips.indexOfFirst { it.id == selectedClipId }
            if (idx >= 0 && idx != videoPlayer.currentMediaItemIndex) {
                videoPlayer.seekTo(idx, 0L)
                currentMediaIndex = idx
                val prefixMs = clips.take(idx).sumOf { it.effectiveDurationMs }
                globalPositionMs = prefixMs
                isEnded = false
            }
        }
    }

    DisposableEffect(videoPlayer, musicPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (musicPlayer != null) {
                    if (playing) {
                        if (!musicPlayer.isPlaying) musicPlayer.play()
                    } else {
                        if (musicPlayer.isPlaying) musicPlayer.pause()
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = videoPlayer.currentMediaItemIndex
                if (idx in clips.indices) {
                    currentMediaIndex = idx
                    onActiveClipChanged(clips[idx].id)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    isEnded = true
                    isPlaying = false
                    musicPlayer?.pause()
                }
            }
        }
        videoPlayer.addListener(listener)

        onDispose {
            videoPlayer.removeListener(listener)
            videoPlayer.release()
            musicPlayer?.release()
        }
    }

    LaunchedEffect(videoPlayer, playlistKey) {
        while (isActive) {
            val idx = videoPlayer.currentMediaItemIndex.coerceIn(0, (clips.size - 1).coerceAtLeast(0))
            currentMediaIndex = idx
            val prefixMs = clips.take(idx).sumOf { it.effectiveDurationMs }
            val localPos = videoPlayer.currentPosition.coerceAtLeast(0L)
            globalPositionMs = (prefixMs + localPos).coerceAtMost(totalTimelineDurationMs)
            delay(100)
        }
    }

    val togglePlayPause = {
        if (isEnded) {
            videoPlayer.seekTo(0, 0L)
            musicPlayer?.seekTo(0L)
            videoPlayer.play()
            isEnded = false
        } else if (isPlaying) {
            videoPlayer.pause()
        } else {
            videoPlayer.play()
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = togglePlayPause
                    ),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = videoPlayer
                            useController = false
                            keepScreenOn = true
                        }
                    },
                    update = { view ->
                        if (view.player !== videoPlayer) {
                            view.player = videoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Top overlay badges
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeClip = clips.getOrNull(currentMediaIndex)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MainBackground.copy(alpha = 0.72f),
                        border = BorderStroke(0.5.dp, SubtleBorder)
                    ) {
                        Text(
                            text = if (activeClip != null) {
                                "Clip ${currentMediaIndex + 1}/${clips.size} • ${activeClip.displayName}"
                            } else {
                                "Timeline Preview"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MainText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (backgroundMusic != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PrimaryViolet.copy(alpha = 0.85f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = MainText,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "BGM",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MainText
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MainBackground.copy(alpha = 0.72f),
                            border = BorderStroke(0.5.dp, SecondaryCyan.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = aspectRatio.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SecondaryCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Center Play/Replay icon when paused
                if (!isPlaying) {
                    Surface(
                        shape = CircleShape,
                        color = MainBackground.copy(alpha = 0.78f),
                        border = BorderStroke(1.5.dp, PrimaryViolet),
                        modifier = Modifier.size(62.dp)
                    ) {
                        IconButton(
                            onClick = togglePlayPause,
                            modifier = Modifier.testTag("editor_center_play_button")
                        ) {
                            Icon(
                                imageVector = if (isEnded) Icons.Default.Replay else Icons.Default.PlayArrow,
                                contentDescription = if (isEnded) "Replay" else "Play",
                                tint = MainText,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
            }

            // Bottom scrubber row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = togglePlayPause,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = SecondaryCyan
                    )
                }

                val progress = (globalPositionMs.toFloat() / totalTimelineDurationMs.toFloat()).coerceIn(0f, 1f)
                var isDragging by remember { mutableStateOf(false) }
                var dragFraction by remember { mutableFloatStateOf(0f) }

                Slider(
                    value = if (isDragging) dragFraction else progress,
                    onValueChange = {
                        isDragging = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        val targetMs = (dragFraction * totalTimelineDurationMs).toLong()
                        var acc = 0L
                        var targetIdx = 0
                        var localOffset = 0L
                        for ((idx, clip) in clips.withIndex()) {
                            val dur = clip.effectiveDurationMs
                            if (targetMs <= acc + dur || idx == clips.lastIndex) {
                                targetIdx = idx
                                localOffset = (targetMs - acc).coerceIn(0L, dur)
                                break
                            }
                            acc += dur
                        }
                        videoPlayer.seekTo(targetIdx, localOffset)
                        musicPlayer?.let { mp ->
                            if (mp.duration > 0L) {
                                mp.seekTo(targetMs % mp.duration)
                            }
                        }
                        isDragging = false
                        isEnded = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_timeline_scrubber"),
                    colors = SliderDefaults.colors(
                        thumbColor = SecondaryCyan,
                        activeTrackColor = PrimaryViolet,
                        inactiveTrackColor = ElevatedSurface
                    )
                )

                Text(
                    text = "${formatMillis(globalPositionMs)} / ${formatMillis(totalTimelineDurationMs)}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
        }
    }
}
