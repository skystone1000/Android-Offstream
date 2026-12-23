package com.skystone1000.offstream.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.skystone1000.offstream.data.Lyrics
import com.skystone1000.offstream.data.PreviewData
import com.skystone1000.offstream.data.currentLineIndex
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.media.isExternalId
import com.skystone1000.offstream.media.rememberBackdrop
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.ui.components.ArtworkSize
import com.skystone1000.offstream.ui.components.CoverArt
import com.skystone1000.offstream.ui.components.IconToggle
import com.skystone1000.offstream.ui.components.OffstreamIconButton
import com.skystone1000.offstream.ui.components.OffstreamSeekBar
import com.skystone1000.offstream.ui.components.TransportControls
import com.skystone1000.offstream.ui.layout.LOW_WINDOW_DP
import com.skystone1000.offstream.ui.layout.isSideBySide
import com.skystone1000.offstream.ui.layout.sideCoverSize
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.layout.stackedCoverSize
import com.skystone1000.offstream.ui.theme.LyricsTextStyle
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii
import com.skystone1000.offstream.ui.theme.UpcomingLyrics
import com.skystone1000.offstream.ui.theme.shade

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

/**
 * 08 Now Playing: artwork, title, seek bar, transport, and a lyrics card further down.
 *
 * @param modifier for everything that grows out of the mini player, and [coverModifier] for the cover in it.
 */
@Composable
fun NowPlayingScreen(
    state: PlayerState,
    positionMs: () -> Long,
    lyrics: Lyrics?,
    actions: PlayerActions,
    onClose: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
) {
    val track = state.current
    val backdrop = rememberBackdrop(track?.artworkUri, track?.color ?: OffstreamColors.Surface)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The size it ends up with. [modifier] can make it smaller for a while.
        val width = maxWidth
        val height = maxHeight
        val topBar = @Composable {
            PlayerTopBar(state.contextLabel, state.contextTitle, "Close player", onClose) {
                if (track == null) Spacer(Modifier.size(48.dp)) else OffstreamIconButton(Icons.Rounded.MoreHoriz, "More options", onMore, tint = OffstreamColors.Text)
            }
        }
        val controls = @Composable { modifier: Modifier -> if (track != null) Controls(track, state, positionMs, actions, onOpenArtist, onOpenQueue, modifier) }
        val lyricsCard = @Composable { modifier: Modifier -> if (lyrics != null) LyricsCard(lyrics, positionMs, backdrop, onOpenLyrics, modifier) }
        Box(
            modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0f to backdrop, 0.45f to backdrop.shade(0.48f), 1f to OffstreamColors.Background)),
        ) { when {
            track == null -> Column(Modifier.statusBarsPadding().sideInsets()) {
                topBar()
                Text("Nothing playing", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(48.dp))
            }
            isSideBySide(width.value, height.value) -> Column(Modifier.fillMaxSize().statusBarsPadding().sideInsets()) {
                val low = height.value < LOW_WINDOW_DP
                topBar()
                val margin = if (low) 40.dp else 56.dp
                val gap = if (low) 48.dp else 72.dp
                val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
                val room = width - sides.calculateLeftPadding(LayoutDirection.Ltr) - sides.calculateRightPadding(LayoutDirection.Ltr) - margin * 2 - gap
                Row(
                    Modifier.weight(1f).padding(horizontal = margin),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    Cover(track, Modifier.navigationBarsPadding().padding(vertical = 8.dp).widthIn(max = sideCoverSize(width.value, room.value).dp).aspectRatio(1f).then(coverModifier))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                        controls(Modifier)
                        lyricsCard(Modifier.padding(top = 16.dp, bottom = 16.dp))
                    }
                }
            }
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().sideInsets(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                topBar()
                val cover = stackedCoverSize(width.value, height.value, LocalDensity.current.fontScale).dp
                Cover(track, Modifier.padding(vertical = 20.dp).size(cover).then(coverModifier))
                controls(Modifier.widthIn(max = MAX_CONTROLS).padding(horizontal = 24.dp))
                lyricsCard(Modifier.widthIn(max = MAX_CONTROLS).padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp))
            }
        } }
    }
}

/** As wide as the largest cover above them. */
private val MAX_CONTROLS = 608.dp

@Composable
private fun Cover(track: Track, modifier: Modifier) =
    CoverArt(track.color, modifier, shape = Radii.tile, elevation = 24.dp, artworkUri = track.artworkUri, artworkPx = ArtworkSize.FULL)

/** Title and artist, the seek bar, the transport buttons and the way to the queue. */
@Composable
private fun Controls(
    track: Track, state: PlayerState, positionMs: () -> Long, actions: PlayerActions,
    onOpenArtist: (String) -> Unit, onOpenQueue: () -> Unit, modifier: Modifier = Modifier,
) = Column(modifier) {
    // Over the seek bar, whose touch area the artist reaches into.
    Row(Modifier.zIndex(1f), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(track.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            Text(
                track.artistNames,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal),
                color = PlayerSecondary,
                modifier = Modifier
                    .overlap(12.dp)
                    .then(track.artistIds.firstOrNull()?.let { Modifier.clickable(role = Role.Button) { onOpenArtist(it) } } ?: Modifier)
                    .heightIn(min = 48.dp)
                    .padding(vertical = 14.dp),
            )
        }
        if (!isExternalId(track.id)) IconToggle(
            Icons.Rounded.FavoriteBorder, "Like", state.isLiked(track), actions.toggleLike,
            activeIcon = Icons.Rounded.Favorite, inactiveTint = OffstreamColors.Text, iconSize = 26.dp,
        )
    }
    OffstreamSeekBar(positionMs, state.durationMs, actions.seekTo, timeColor = PlayerSecondary)
    TransportControls(
        isPlaying = state.isPlaying, shuffle = state.shuffle, repeat = state.repeat,
        onTogglePlay = actions.togglePlay, onPrevious = actions.previous, onNext = actions.next,
        onToggleShuffle = actions.toggleShuffle, onCycleRepeat = actions.cycleRepeat,
        modifier = Modifier.padding(top = 6.dp), inactiveTint = PlayerSecondary,
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.weight(1f))
        OffstreamIconButton(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", onOpenQueue, tint = PlayerSecondary, iconSize = 22.dp)
    }
}

/** Reaches [by] over what is above and below it, so that more of it can be touched without moving anything. */
private fun Modifier.overlap(by: Dp) = layout { measurable, constraints ->
    val content = measurable.measure(constraints)
    layout(content.width, content.height - by.roundToPx() * 2) { content.place(0, -by.roundToPx()) }
}

/** The bar over a player: close, where playback came from, and one [action]. */
@Composable
internal fun PlayerTopBar(label: String, title: String, closeLabel: String, onClose: () -> Unit, modifier: Modifier = Modifier, action: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        OffstreamIconButton(Icons.Rounded.KeyboardArrowDown, closeLabel, onClose, tint = OffstreamColors.Text, iconSize = 30.dp)
        if (label.isEmpty() && title.isEmpty()) Spacer(Modifier.weight(1f)) else Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = MaterialTheme.typography.labelSmall.fontSize * 0.09f), color = PlayerSecondary, textAlign = TextAlign.Center)
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        action()
    }
}

/** The line being sung and the next ones, or the beginning of lyrics without times. */
@Composable
private fun LyricsCard(lyrics: Lyrics, positionMs: () -> Long, color: Color, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val current = if (lyrics.synced) currentLineIndex(lyrics.lines, positionMs()).coerceAtLeast(0) else 0
    val coming = if (lyrics.synced) UpcomingLyrics else OffstreamColors.Text
    Surface(onClick = onOpen, modifier = modifier.fillMaxWidth().semantics { role = Role.Button }, shape = Radii.panel, color = color, contentColor = Color.White) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lyrics", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "Show",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.25f), Radii.pill).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            lyrics.lines.withIndex().drop(current).filter { it.value.text.isNotEmpty() }.take(3).forEach { (i, line) ->
                Text(line.text, style = LyricsTextStyle.copy(fontSize = LyricsTextStyle.fontSize * 0.77f, lineHeight = LyricsTextStyle.lineHeight * 0.8f), color = if (lyrics.synced && i == current) Color.White else coming)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun NowPlayingPreview() = OffstreamTheme {
    val t = PreviewData.repository.allTracks.first()
    NowPlayingScreen(
        PlayerState(queue = listOf(t), index = 0, isPlaying = true, durationMs = 227_000, contextLabel = "Playing from playlist", contextTitle = "Late Night Drive", likedTrackIds = setOf(t.id)),
        { 86_000 }, PreviewData.lyrics, PlayerActions(), {}, {}, {}, {}, {},
    )
}
