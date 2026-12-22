package com.example.musify.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.model.formatDuration
import com.example.musify.player.RepeatMode
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.shade

/**
 * SeekBar: a thin track whose thumb grows while dragged, with elapsed and remaining time under it.
 * [positionMs] is read in here only, so playing doesn't redraw the screen around it. Tap or drag to seek; TalkBack users can set the position with the volume keys / swipe.
 */
@Composable
fun MusifySeekBar(
    positionMs: () -> Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MusifyColors.Text,
    inactiveColor: Color = Color.White.copy(alpha = 0.25f),
    timeColor: Color = MusifyColors.Text.copy(alpha = 0.8f),
    showTimes: Boolean = true,
) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val duration by rememberUpdatedState(durationMs)
    val seek by rememberUpdatedState(onSeek)
    val fraction = dragFraction ?: if (durationMs > 0) (positionMs().toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val shownPosition = (fraction * durationMs).toLong()

    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(24.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset -> seek((offset.x / size.width).coerceIn(0f, 1f).times(duration).toLong()) }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragFraction = (it.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = {
                            dragFraction?.let { seek((it * duration).toLong()) }
                            dragFraction = null
                        },
                        onDragCancel = { dragFraction = null },
                    ) { change, _ -> dragFraction = (change.position.x / size.width).coerceIn(0f, 1f) }
                }
                .semantics {
                    contentDescription = "Seek"
                    stateDescription = "${shownPosition.formatDuration()} of ${durationMs.formatDuration()}"
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                    setProgress { target -> seek((target.coerceIn(0f, 1f) * duration).toLong()); true }
                },
        ) {
            Canvas(Modifier.matchParentSize()) {
                val trackH = 4.dp.toPx()
                val y = size.height / 2
                val r = CornerRadius(trackH / 2)
                drawRoundRect(inactiveColor, Offset(0f, y - trackH / 2), Size(size.width, trackH), r)
                drawRoundRect(activeColor, Offset(0f, y - trackH / 2), Size(size.width * fraction, trackH), r)
                drawCircle(activeColor, radius = (if (dragFraction != null) 8 else 6).dp.toPx(), center = Offset(size.width * fraction, y))
            }
        }
        if (showTimes) {
            Row(Modifier.fillMaxWidth()) {
                Text(shownPosition.formatDuration(), style = MaterialTheme.typography.labelSmall, color = timeColor)
                Box(Modifier.weight(1f))
                Text("-" + (durationMs - shownPosition).coerceAtLeast(0).formatDuration(), style = MaterialTheme.typography.labelSmall, color = timeColor)
            }
        }
    }
}

/** TransportControls: shuffle, previous, play/pause, next, repeat. */
@Composable
fun TransportControls(
    isPlaying: Boolean,
    shuffle: Boolean,
    repeat: RepeatMode,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
    playSize: androidx.compose.ui.unit.Dp = 68.dp,
    inactiveTint: Color = MusifyColors.Text.copy(alpha = 0.8f),
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        IconToggle(Icons.Rounded.Shuffle, "Shuffle", shuffle, onToggleShuffle, inactiveTint = inactiveTint, showDot = true)
        MusifyIconButton(Icons.Rounded.SkipPrevious, "Previous", onPrevious, tint = MusifyColors.Text, iconSize = 36.dp, modifier = Modifier.size(56.dp))
        PlayButton(isPlaying, onTogglePlay, size = playSize, containerColor = MusifyColors.Text, contentColor = MusifyColors.Background)
        MusifyIconButton(Icons.Rounded.SkipNext, "Next", onNext, tint = MusifyColors.Text, iconSize = 36.dp, modifier = Modifier.size(56.dp))
        IconToggle(
            icon = if (repeat == RepeatMode.One) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = when (repeat) {
                RepeatMode.Off -> "Repeat"
                RepeatMode.All -> "Repeat all"
                RepeatMode.One -> "Repeat one"
            },
            active = repeat != RepeatMode.Off,
            onToggle = onCycleRepeat,
            inactiveTint = inactiveTint,
            showDot = true,
        )
    }
}

@Preview
@Composable
private fun PlayerControlsPreview() = MusifyTheme {
    Surface(color = MusifyColors.Ember.shade(0.55f)) {
        Column(Modifier.padding(16.dp)) {
            MusifySeekBar({ 86_000 }, 227_000, {})
            TransportControls(true, true, RepeatMode.Off, {}, {}, {}, {}, {})
        }
    }
}
