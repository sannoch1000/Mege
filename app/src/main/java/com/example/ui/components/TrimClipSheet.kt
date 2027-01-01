package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.VideoClip
import com.example.model.formatMillisPrecise
import com.example.ui.theme.CardBackground
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.MainText
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.SecondaryCyan
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SubtleBorder

@Composable
fun TrimClipDialog(
    clip: VideoClip,
    onApplyTrim: (startMs: Long, endMs: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val totalMs = clip.durationMs.coerceAtLeast(500L)
    var range by remember(clip.id) {
        mutableStateOf(
            clip.trimStartMs.toFloat().coerceIn(0f, (totalMs - 200L).toFloat())..
                clip.trimEndMs.toFloat().coerceIn(200f, totalMs.toFloat())
        )
    }

    val startMs = range.start.toLong()
    val endMs = range.endInclusive.toLong().coerceAtLeast(startMs + 200L)
    val selectedDurationMs = (endMs - startMs).coerceAtLeast(200L)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardBackground,
            border = BorderStroke(1.dp, PrimaryViolet.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .testTag("trim_clip_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCut,
                            contentDescription = null,
                            tint = SecondaryCyan
                        )
                        Column {
                            Text(
                                text = "Trim Clip",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MainText
                            )
                            Text(
                                text = clip.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_trim_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = SecondaryText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                clip.uri?.let { uri ->
                    VideoPlayerView(
                        videoUri = uri,
                        autoPlay = true,
                        trimStartMs = startMs,
                        trimEndMs = endMs,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Readout row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TimeReadoutPill(label = "START", value = formatMillisPrecise(startMs))
                    TimeReadoutPill(label = "KEEP", value = formatMillisPrecise(selectedDurationMs), highlight = true)
                    TimeReadoutPill(label = "END", value = formatMillisPrecise(endMs))
                }

                Spacer(modifier = Modifier.height(10.dp))

                RangeSlider(
                    value = range,
                    onValueChange = { updated ->
                        val minSpan = 250f
                        val clampedStart = updated.start.coerceIn(0f, (totalMs.toFloat() - minSpan).coerceAtLeast(0f))
                        val clampedEnd = updated.endInclusive.coerceIn(clampedStart + minSpan, totalMs.toFloat())
                        range = clampedStart..clampedEnd
                    },
                    valueRange = 0f..totalMs.toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trim_range_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = SecondaryCyan,
                        activeTrackColor = PrimaryViolet,
                        inactiveTrackColor = ElevatedSurface
                    )
                )

                // Fine adjustment row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            range = 0f..totalMs.toFloat()
                        },
                        modifier = Modifier.testTag("reset_trim_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            tint = SecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset Full", color = SecondaryText)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SubtleBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SecondaryText)
                        ) {
                            Text("Cancel")
                        }

                        Button(
                            onClick = { onApplyTrim(startMs, endMs) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryViolet,
                                contentColor = MainText
                            ),
                            modifier = Modifier.testTag("apply_trim_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Apply", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeReadoutPill(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlight) PrimaryViolet.copy(alpha = 0.2f) else ElevatedSurface,
        border = BorderStroke(1.dp, if (highlight) PrimaryViolet else SubtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) SecondaryCyan else SecondaryText
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MainText
            )
        }
    }
}
