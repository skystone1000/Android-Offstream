package com.example.musify.ui.screens.player

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.PreviewData
import com.example.musify.data.currentLineIndex
import com.example.musify.data.model.LyricLine
import com.example.musify.player.PlayerState
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.MusifySeekBar
import com.example.musify.ui.components.PlayButton
import com.example.musify.ui.theme.LyricsTextStyle
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.shade

private val Upcoming = Color(0xFF2A0D05)

/** 10 Lyrics: time-synced lines on the art color; tap a line to jump there. */
@Composable
fun LyricsScreen(
    state: PlayerState,
    positionMs: () -> Long,
    lyrics: List<LyricLine>,
    actions: PlayerActions,
    onClose: () -> Unit,
) {
    val track = state.current
    val background = (track?.color ?: MusifyColors.Ember).shade(0.18f)
    val timed = lyrics.fittedTo(state.durationMs)
    val current = currentLineIndex(timed, positionMs())
    val listState = rememberLazyListState()
    LaunchedEffect(current) { if (current > 1) listState.animateScrollToItem(current - 1) }

    Box(Modifier.fillMaxSize().background(background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                MusifyIconButton(Icons.Rounded.KeyboardArrowDown, "Close lyrics", onClose, tint = Color.White, iconSize = 30.dp)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(track?.title.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = Color.White)
                    Text(track?.artistNames.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFBE3DA))
                }
                Spacer(Modifier.size(48.dp))
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 160.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (timed.isEmpty()) item { Text("No lyrics for this song.", style = LyricsTextStyle, color = Upcoming) }
                itemsIndexed(timed) { i, line ->
                    val color by animateColorAsState(if (i <= current) Color.White else Upcoming, label = "line")
                    Text(
                        line.text,
                        style = LyricsTextStyle,
                        color = color,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { actions.seekTo(line.timeMs) },
                    )
                }
            }
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to background.copy(alpha = 0f), 0.35f to background))
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MusifySeekBar(
                positionMs, state.durationMs, actions.seekTo, Modifier.fillMaxWidth(),
                activeColor = Color.White, inactiveColor = Color.White.copy(alpha = 0.3f), timeColor = Color(0xFFFBE3DA),
            )
            PlayButton(state.isPlaying, actions.togglePlay, size = 56.dp, containerColor = Color.White, contentColor = MusifyColors.Background)
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun LyricsPreview() = MusifyTheme {
    val t = PreviewData.repository.allTracks.first()
    LyricsScreen(PlayerState(queue = listOf(t), index = 0, durationMs = 227_000), { 26_000 }, PreviewData.lyrics, PlayerActions(), {})
}
