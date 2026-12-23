package com.skystone1000.offstream.ui.screens.artist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.skystone1000.offstream.data.MusicRepository
import com.skystone1000.offstream.data.PreviewData
import com.skystone1000.offstream.data.model.Artist
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.counted
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.ui.components.ArtworkSize
import com.skystone1000.offstream.ui.components.ButtonSize
import com.skystone1000.offstream.ui.components.ButtonVariant
import com.skystone1000.offstream.ui.components.CoverArt
import com.skystone1000.offstream.ui.components.IconToggle
import com.skystone1000.offstream.ui.components.LocalShellClearance
import com.skystone1000.offstream.ui.components.MediaShelf
import com.skystone1000.offstream.ui.components.OffstreamButton
import com.skystone1000.offstream.ui.components.OffstreamIconButton
import com.skystone1000.offstream.ui.components.PlayButton
import com.skystone1000.offstream.ui.components.SectionHeader
import com.skystone1000.offstream.ui.components.ShelfItem
import com.skystone1000.offstream.ui.components.TrackRow
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Spacing

/** 07 Artist: hero art, follow, play, popular tracks, albums and every song. */
@Composable
fun ArtistScreen(
    artist: Artist,
    repository: MusicRepository,
    player: PlayerState,
    onBack: () -> Unit,
    onPlay: (tracks: List<Track>, startIndex: Int, shuffle: Boolean?) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleShuffle: () -> Unit,
    onOpenCollection: (String) -> Unit,
    following: Boolean = false,
    onToggleFollow: () -> Unit = {},
    onOptions: () -> Unit = {},
    onTrackOptions: (Track) -> Unit = {},
) {
    val popular = remember(repository, artist.id) { repository.popularTracks(artist.id) }
    val allTracks = remember(repository, artist.id) { repository.tracksByArtist(artist.id) }
    val discography = remember(repository, artist.id) { repository.discography(artist.id) }
    val isThisPlaying = player.contextId == artist.id && player.current != null

    BoxWithConstraints(Modifier.fillMaxSize().background(OffstreamColors.Background)) {
        val picture = minOf(320.dp, maxHeight * 0.45f)
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Box(Modifier.fillMaxWidth().height(picture)) {
                    CoverArt(artist.color, Modifier.fillMaxSize(), shape = RectangleShape, artworkUri = artist.artworkUri, artworkPx = ArtworkSize.FULL)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(0.5f to OffstreamColors.Background.copy(alpha = 0f), 1f to OffstreamColors.Background.copy(alpha = 0.85f))),
                    )
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.statusBarsPadding().sideInsets().padding(8.dp),
                        colors = IconButtonDefaults.iconButtonColors(containerColor = OffstreamColors.Background.copy(alpha = 0.5f), contentColor = OffstreamColors.Text),
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Text(
                        artist.name,
                        style = MaterialTheme.typography.displayLarge.copy(lineHeight = 1.1.em),
                        // A long name gets smaller instead of running into the button above it.
                        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = MaterialTheme.typography.displayLarge.fontSize),
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.BottomStart).statusBarsPadding().sideInsets()
                            .padding(start = Spacing.screen, end = Spacing.screen, top = 60.dp, bottom = 12.dp).semantics { heading() },
                    )
                }
            }
            item {
                Text(
                    listOf(artist.trackCount.counted("song"), discography.size.counted("album")).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OffstreamColors.TextMuted,
                    modifier = Modifier.sideInsets().padding(horizontal = Spacing.screen, vertical = 4.dp),
                )
            }
            item {
                Row(Modifier.fillMaxWidth().sideInsets().padding(start = Spacing.screen, end = Spacing.screen, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OffstreamButton(
                        if (following) "Following" else "Follow",
                        onToggleFollow,
                        variant = ButtonVariant.Outline, size = ButtonSize.Small,
                        borderColor = if (following) OffstreamColors.Accent else OffstreamColors.OutlineStrong,
                    )
                    OffstreamIconButton(Icons.Rounded.MoreHoriz, "More options", onOptions, Modifier.padding(start = 4.dp))
                    Spacer(Modifier.weight(1f))
                    IconToggle(Icons.Rounded.Shuffle, "Shuffle", player.shuffle, onToggleShuffle, iconSize = 26.dp)
                    Spacer(Modifier.size(8.dp))
                    PlayButton(
                        isPlaying = isThisPlaying && player.isPlaying,
                        onClick = { if (isThisPlaying) onTogglePlay() else onPlay(allTracks, 0, player.shuffle) },
                        label = artist.name,
                    )
                }
            }
            item { SectionHeader("Popular", Modifier.sideInsets().padding(start = Spacing.screen, end = Spacing.screen, top = 16.dp, bottom = 4.dp)) }
            itemsIndexed(popular, key = { _, t -> t.id }) { i, t ->
                TrackRow(
                    t,
                    modifier = Modifier.sideInsets(),
                    onClick = { onPlay(popular, i, null) },
                    subtitle = if (t.plays > 0) t.plays.toInt().counted("play") else t.albumTitle,
                    isCurrent = player.current?.id == t.id,
                    isPlaying = player.isPlaying,
                    number = i + 1,
                    artSize = 44.dp,
                    onMore = { onTrackOptions(t) },
                )
            }
            if (discography.isNotEmpty()) {
                item {
                    MediaShelf(
                        "Albums",
                        discography.map { ShelfItem(it.id, it.title, listOfNotNull(it.year?.toString(), "Album").joinToString(" · "), it.color, artworkUri = it.artworkUri) },
                        onItemClick = { onOpenCollection(it.key) },
                        modifier = Modifier.sideInsets().padding(top = 24.dp),
                    )
                }
            }
            if (allTracks.size > popular.size) {
                item { SectionHeader("All songs", Modifier.sideInsets().padding(start = Spacing.screen, end = Spacing.screen, top = 24.dp, bottom = 4.dp)) }
                itemsIndexed(allTracks, key = { _, t -> "all-" + t.id }) { i, t ->
                    TrackRow(
                        t, onClick = { onPlay(allTracks, i, null) }, modifier = Modifier.sideInsets(), subtitle = t.albumTitle,
                        isCurrent = player.current?.id == t.id, isPlaying = player.isPlaying,
                        onMore = { onTrackOptions(t) },
                    )
                }
            }
            item { Spacer(Modifier.height(LocalShellClearance.current)) }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun ArtistPreview() = OffstreamTheme {
    val repo = PreviewData.repository
    ArtistScreen(repo.artist("ar1")!!, repo, PlayerState(), {}, { _, _, _ -> }, {}, {}, {})
}
