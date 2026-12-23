package com.skystone1000.offstream.ui.screens.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.Lyrics
import com.skystone1000.offstream.data.PreviewData
import com.skystone1000.offstream.data.currentLineIndex
import com.skystone1000.offstream.media.rememberBackdrop
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.ui.components.OffstreamIconButton
import com.skystone1000.offstream.ui.components.OffstreamSeekBar
import com.skystone1000.offstream.ui.components.PlayButton
import com.skystone1000.offstream.ui.components.rememberScreenReader
import com.skystone1000.offstream.ui.layout.LOW_WINDOW_DP
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.layout.sideRoom
import com.skystone1000.offstream.ui.theme.LyricsTextStyle
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.UpcomingLyrics

/**
 * 10 Lyrics: on the color of the cover. With times, the lines follow the song and a tap on one jumps there.
 *
 * @param lyrics null while they are [loading], and for a song without any.
 */
@Composable
fun LyricsScreen(
    state: PlayerState,
    positionMs: () -> Long,
    lyrics: Lyrics?,
    actions: PlayerActions,
    loading: Boolean,
    onClose: () -> Unit,
    onShare: () -> Unit = {},
) {
    val track = state.current
    val background = rememberBackdrop(track?.artworkUri, track?.color ?: OffstreamColors.Surface)
    val current = if (lyrics?.synced == true) currentLineIndex(lyrics.lines, positionMs()) else -1
    val listState = remember(lyrics) { LazyListState() }
    LaunchedEffect(listState, current) { if (current >= 0) listState.animateScrollToItem((current - 1).coerceAtLeast(0)) }

    BoxWithConstraints(Modifier.fillMaxSize().background(background)) {
        val side = sideRoom(maxWidth, MAX_PLAYER_WIDTH) + 24.dp
        val low = maxHeight.value < LOW_WINDOW_DP
        val controls = remember { mutableIntStateOf(0) }
        val screenReader = rememberScreenReader()
        Column(Modifier.fillMaxSize().statusBarsPadding().sideInsets()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                OffstreamIconButton(Icons.Rounded.KeyboardArrowDown, "Close lyrics", onClose, tint = Color.White, iconSize = 30.dp)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(track?.title.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = Color.White)
                    Text(track?.artistNames.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFBE3DA))
                }
                if (lyrics == null) Spacer(Modifier.size(48.dp)) else OffstreamIconButton(Icons.Rounded.IosShare, "Share lyrics", onShare, tint = Color.White, iconSize = 20.dp)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).endAbove(controls, screenReader),
                contentPadding = PaddingValues(start = side, end = side, top = if (low) 8.dp else 24.dp, bottom = if (screenReader) 8.dp else if (low) 110.dp else 160.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (lyrics == null && !loading) item { Text("No lyrics for this song.", style = LyricsTextStyle, color = UpcomingLyrics) }
                if (lyrics != null) itemsIndexed(lyrics.lines) { i, line ->
                    if (line.text.isEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        return@itemsIndexed
                    }
                    if (!lyrics.synced) {
                        Text(line.text, style = LyricsTextStyle, color = OffstreamColors.Text)
                        return@itemsIndexed
                    }
                    val color by animateColorAsState(if (i <= current) Color.White else UpcomingLyrics, label = "line")
                    Text(
                        line.text,
                        style = LyricsTextStyle,
                        color = color,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { actions.seekTo(line.timeMs) },
                    )
                }
            }
        }
        val seekBar = @Composable { modifier: Modifier ->
            OffstreamSeekBar(
                positionMs, state.durationMs, actions.seekTo, modifier,
                activeColor = Color.White, inactiveColor = Color.White.copy(alpha = 0.3f), timeColor = Color(0xFFFBE3DA),
            )
        }
        val playButton = @Composable { PlayButton(state.isPlaying, actions.togglePlay, size = 56.dp, containerColor = Color.White, contentColor = OffstreamColors.Background) }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { controls.intValue = it.height }
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to background.copy(alpha = 0f), 0.35f to background))
                .navigationBarsPadding()
                .sideInsets()
                .padding(start = side, end = side, top = if (low) 4.dp else 28.dp, bottom = if (low) 4.dp else 16.dp),
        ) {
            // A low window needs its height for the lyrics.
            if (low) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                playButton()
                seekBar(Modifier.weight(1f))
            } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                seekBar(Modifier.fillMaxWidth())
                playButton()
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun LyricsPreview() = OffstreamTheme {
    val t = PreviewData.repository.allTracks.first()
    LyricsScreen(PlayerState(queue = listOf(t), index = 0, durationMs = 227_000), { 26_000 }, PreviewData.lyrics, PlayerActions(), loading = false, onClose = {})
}
