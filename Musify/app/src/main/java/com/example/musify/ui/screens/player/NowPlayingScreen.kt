package com.example.musify.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.PreviewData
import com.example.musify.data.model.LyricLine
import com.example.musify.media.isExternalId
import com.example.musify.player.PlayerState
import com.example.musify.ui.components.ArtworkSize
import com.example.musify.ui.components.CoverArt
import com.example.musify.ui.components.IconToggle
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.MusifySeekBar
import com.example.musify.ui.components.TransportControls
import com.example.musify.ui.theme.LyricsTextStyle
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii
import com.example.musify.ui.theme.shade
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** The callbacks every player screen shares. */
data class PlayerActions(
    val togglePlay: () -> Unit = {},
    val next: () -> Unit = {},
    val previous: () -> Unit = {},
    val seekTo: (Long) -> Unit = {},
    val toggleShuffle: () -> Unit = {},
    val cycleRepeat: () -> Unit = {},
    val toggleLike: () -> Unit = {},
)

/** The secondary text color on art-tinted player backgrounds. */
internal val PlayerSecondary = Color(0xFFE9DCD5)

/** 08 Now Playing: artwork, title, seek bar, transport, and a lyrics card further down. */
@Composable
fun NowPlayingScreen(
    state: PlayerState,
    lyrics: List<LyricLine>,
    actions: PlayerActions,
    onClose: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    onMore: () -> Unit,
) {
    val track = state.current
    val base = track?.color ?: MusifyColors.Surface
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to base.shade(0.35f), 0.45f to base.shade(0.66f), 1f to MusifyColors.Background)),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            PlayerTopBar(state.contextLabel, state.contextTitle, "Close player", onClose) {
                if (track == null) Spacer(Modifier.size(48.dp)) else MusifyIconButton(Icons.Rounded.MoreHoriz, "More options", onMore, tint = MusifyColors.Text)
            }
            if (track == null) {
                Text("Nothing playing", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(48.dp))
                return@Column
            }
            CoverArt(
                track.color,
                Modifier
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f),
                shape = Radii.tile,
                elevation = 24.dp,
                artworkUri = track.artworkUri,
                artworkPx = ArtworkSize.FULL,
            )
            Column(Modifier.padding(horizontal = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                        Text(
                            track.artistNames,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal),
                            color = PlayerSecondary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clickable(enabled = track.artistIds.isNotEmpty(), role = Role.Button) { track.artistIds.firstOrNull()?.let(onOpenArtist) },
                        )
                    }
                    if (!isExternalId(track.id)) IconToggle(
                        Icons.Rounded.FavoriteBorder, "Like", state.isLiked(track), actions.toggleLike,
                        activeIcon = Icons.Rounded.Favorite, inactiveTint = MusifyColors.Text, iconSize = 26.dp,
                    )
                }
                MusifySeekBar(state.positionMs, state.durationMs, actions.seekTo, Modifier.padding(top = 14.dp), timeColor = PlayerSecondary)
                TransportControls(
                    isPlaying = state.isPlaying, shuffle = state.shuffle, repeat = state.repeat,
                    onTogglePlay = actions.togglePlay, onPrevious = actions.previous, onNext = actions.next,
                    onToggleShuffle = actions.toggleShuffle, onCycleRepeat = actions.cycleRepeat,
                    modifier = Modifier.padding(top = 6.dp), inactiveTint = PlayerSecondary,
                )
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    MusifyIconButton(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", onOpenQueue, tint = PlayerSecondary, iconSize = 22.dp)
                }
            }
            if (lyrics.isNotEmpty()) LyricsCard(
                lyrics = lyrics.fittedTo(state.durationMs),
                positionMs = state.positionMs,
                color = track.color.shade(0.18f),
                onOpen = onOpenLyrics,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp),
            )
        }
    }
}

/** The bar over a player: close, where playback came from, and one [action]. */
@Composable
internal fun PlayerTopBar(label: String, title: String, closeLabel: String, onClose: () -> Unit, modifier: Modifier = Modifier, action: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        MusifyIconButton(Icons.Rounded.KeyboardArrowDown, closeLabel, onClose, tint = MusifyColors.Text, iconSize = 30.dp)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = MaterialTheme.typography.labelSmall.fontSize * 0.09f), color = PlayerSecondary)
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        action()
    }
}

@Composable
private fun LyricsCard(lyrics: List<LyricLine>, positionMs: Long, color: Color, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val current = currentLineIndex(lyrics, positionMs).coerceAtLeast(0)
    Surface(onClick = onOpen, modifier = modifier.fillMaxWidth(), shape = Radii.panel, color = color, contentColor = Color.White) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lyrics", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "Show",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.25f), Radii.pill).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            lyrics.drop(current).take(3).forEachIndexed { i, line ->
                Text(line.text, style = LyricsTextStyle.copy(fontSize = LyricsTextStyle.fontSize * 0.77f, lineHeight = LyricsTextStyle.lineHeight * 0.8f), color = if (i == 0) Color.White else Color(0xFF2A0D05))
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/**
 * Lyric timestamps squeezed to fit a track shorter than the lyrics (the bundled demo audio is a few seconds
 * long); unchanged for a track long enough to hold them.
 */
internal fun List<LyricLine>.fittedTo(durationMs: Long): List<LyricLine> {
    val end = (lastOrNull()?.timeMs ?: return this) + 7_000
    if (durationMs <= 0 || durationMs >= end) return this
    val scale = durationMs.toDouble() / end
    return map { it.copy(timeMs = (it.timeMs * scale).toLong()) }
}

/** The index of the line being sung at [positionMs], or -1 before the first line. */
internal fun currentLineIndex(lyrics: List<LyricLine>, positionMs: Long): Int = lyrics.indexOfLast { it.timeMs <= positionMs }

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun NowPlayingPreview() = MusifyTheme {
    val t = PreviewData.repository.allTracks.first()
    NowPlayingScreen(
        PlayerState(queue = listOf(t), index = 0, isPlaying = true, positionMs = 86_000, durationMs = 227_000, contextLabel = "Playing from playlist", contextTitle = "Late Night Drive", likedTrackIds = setOf(t.id)),
        PreviewData.lyrics, PlayerActions(), {}, {}, {}, {}, {},
    )
}
