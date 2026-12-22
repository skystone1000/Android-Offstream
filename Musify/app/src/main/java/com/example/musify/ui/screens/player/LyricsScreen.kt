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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.Lyrics
import com.example.musify.data.PreviewData
import com.example.musify.data.currentLineIndex
import com.example.musify.media.rememberBackdrop
import com.example.musify.player.PlayerState
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.MusifySeekBar
import com.example.musify.ui.components.PlayButton
import com.example.musify.ui.theme.LyricsTextStyle
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.UpcomingLyrics
import kotlinx.coroutines.delay

/**
 * 10 Lyrics: on the color of the cover. With times, the lines follow the song and a tap on one jumps there.
 *
 * @param lyrics null while they load, and for a song without any.
 */
@Composable
fun LyricsScreen(
    state: PlayerState,
    positionMs: () -> Long,
    lyrics: Lyrics?,
    actions: PlayerActions,
    onClose: () -> Unit,
    onShare: () -> Unit = {},
) {
    val track = state.current
    val background = rememberBackdrop(track?.artworkUri, track?.color ?: MusifyColors.Surface)
    val current = if (lyrics?.synced == true) currentLineIndex(lyrics.lines, positionMs()) else -1
    val listState = remember(lyrics) { LazyListState() }
    LaunchedEffect(listState, current) { if (current >= 0) listState.animateScrollToItem((current - 1).coerceAtLeast(0)) }
    // Reading them takes a moment, and until then nobody knows whether there are any.
    val noLyrics by produceState(false, track?.id, lyrics) {
        value = false
        if (lyrics == null) {
            delay(LOADING_MS)
            value = true
        }
    }

    Box(Modifier.fillMaxSize().background(background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                MusifyIconButton(Icons.Rounded.KeyboardArrowDown, "Close lyrics", onClose, tint = Color.White, iconSize = 30.dp)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(track?.title.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = Color.White)
                    Text(track?.artistNames.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFBE3DA))
                }
                if (lyrics == null) Spacer(Modifier.size(48.dp)) else MusifyIconButton(Icons.Rounded.IosShare, "Share lyrics", onShare, tint = Color.White, iconSize = 20.dp)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 160.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (noLyrics) item { Text("No lyrics for this song.", style = LyricsTextStyle, color = UpcomingLyrics) }
                if (lyrics != null) itemsIndexed(lyrics.lines) { i, line ->
                    if (line.text.isEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        return@itemsIndexed
                    }
                    if (!lyrics.synced) {
                        Text(line.text, style = LyricsTextStyle, color = MusifyColors.Text)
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

private const val LOADING_MS = 500L

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun LyricsPreview() = MusifyTheme {
    val t = PreviewData.repository.allTracks.first()
    LyricsScreen(PlayerState(queue = listOf(t), index = 0, durationMs = 227_000), { 26_000 }, PreviewData.lyrics, PlayerActions(), {})
}
