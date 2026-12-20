package com.example.musify.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.SampleCatalog
import com.example.musify.data.model.Track
import com.example.musify.player.PlayerState
import com.example.musify.ui.components.ButtonSize
import com.example.musify.ui.components.ButtonVariant
import com.example.musify.ui.components.MusifyButton
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.SectionHeader
import com.example.musify.ui.components.TrackRow
import com.example.musify.ui.components.TransportControls
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Spacing

/** 09 Queue: now playing, then what plays next, in play order. */
@Composable
fun QueueScreen(
    state: PlayerState,
    actions: PlayerActions,
    onClose: () -> Unit,
    onSkipTo: (Track) -> Unit,
    onClear: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(MusifyColors.Surface)) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding()) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    MusifyIconButton(Icons.Rounded.KeyboardArrowDown, "Close queue", onClose, tint = MusifyColors.Text, iconSize = 30.dp)
                    Text("Queue", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).semantics { heading() })
                    Spacer(Modifier.padding(24.dp))
                }
            }
            val current = state.current
            if (current != null) {
                item { SectionHeader("Now playing", Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = 8.dp), large = false) }
                item { TrackRow(current, onClick = actions.togglePlay, isCurrent = true, isPlaying = state.isPlaying, onMore = null) }
            }
            if (state.upNext.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth().padding(start = Spacing.screen, end = Spacing.screen, top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionHeader("Next from: ${state.contextTitle}", Modifier.weight(1f), large = false)
                        MusifyButton("Clear queue", onClear, variant = ButtonVariant.Outline, size = ButtonSize.Small, borderColor = MusifyColors.Outline)
                    }
                }
                items(state.upNext, key = { "next-" + it.id }) { t ->
                    TrackRow(
                        t, onClick = { onSkipTo(t) }, onMore = null,
                        trailing = { Icon(Icons.Rounded.DragHandle, contentDescription = "Reorder", tint = MusifyColors.TextMuted, modifier = Modifier.padding(12.dp)) },
                    )
                }
            } else {
                item {
                    Text(
                        "Nothing queued after this song.", style = MaterialTheme.typography.bodyMedium, color = MusifyColors.TextMuted,
                        modifier = Modifier.padding(Spacing.screen),
                    )
                }
            }
            item { Spacer(Modifier.height(140.dp)) }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to MusifyColors.Surface.copy(alpha = 0f), 0.3f to MusifyColors.Surface))
                .navigationBarsPadding()
                .padding(start = 40.dp, end = 40.dp, top = 24.dp, bottom = 12.dp),
        ) {
            TransportControls(
                isPlaying = state.isPlaying, shuffle = state.shuffle, repeat = state.repeat,
                onTogglePlay = actions.togglePlay, onPrevious = actions.previous, onNext = actions.next,
                onToggleShuffle = actions.toggleShuffle, onCycleRepeat = actions.cycleRepeat, playSize = 60.dp,
            )
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun QueuePreview() = MusifyTheme {
    val q = SampleCatalog.tracks.take(6)
    QueueScreen(PlayerState(queue = q, index = 0, upNext = q.drop(1), isPlaying = true, contextTitle = "Late Night Drive"), PlayerActions(), {}, {}, {})
}
