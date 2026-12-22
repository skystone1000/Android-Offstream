package com.example.musify.ui.screens.artist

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
import com.example.musify.data.MusicRepository
import com.example.musify.data.PreviewData
import com.example.musify.data.model.Artist
import com.example.musify.data.model.Track
import com.example.musify.data.model.counted
import com.example.musify.player.PlayerState
import com.example.musify.ui.components.ArtworkSize
import com.example.musify.ui.components.ButtonSize
import com.example.musify.ui.components.ButtonVariant
import com.example.musify.ui.components.CoverArt
import com.example.musify.ui.components.IconToggle
import com.example.musify.ui.components.LocalShellClearance
import com.example.musify.ui.components.MediaShelf
import com.example.musify.ui.components.MusifyButton
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.PlayButton
import com.example.musify.ui.components.SectionHeader
import com.example.musify.ui.components.ShelfItem
import com.example.musify.ui.components.TrackRow
import com.example.musify.ui.layout.sideInsets
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Spacing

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

    BoxWithConstraints(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        val picture = minOf(320.dp, maxHeight * 0.45f)
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Box(Modifier.fillMaxWidth().height(picture)) {
                    CoverArt(artist.color, Modifier.fillMaxSize(), shape = RectangleShape, artworkUri = artist.artworkUri, artworkPx = ArtworkSize.FULL)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(0.5f to MusifyColors.Background.copy(alpha = 0f), 1f to MusifyColors.Background.copy(alpha = 0.85f))),
                    )
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.statusBarsPadding().sideInsets().padding(8.dp),
                        colors = IconButtonDefaults.iconButtonColors(containerColor = MusifyColors.Background.copy(alpha = 0.5f), contentColor = MusifyColors.Text),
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
                    color = MusifyColors.TextMuted,
                    modifier = Modifier.sideInsets().padding(horizontal = Spacing.screen, vertical = 4.dp),
                )
            }
            item {
                Row(Modifier.fillMaxWidth().sideInsets().padding(start = Spacing.screen, end = Spacing.screen, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    MusifyButton(
                        if (following) "Following" else "Follow",
                        onToggleFollow,
                        variant = ButtonVariant.Outline, size = ButtonSize.Small,
                        borderColor = if (following) MusifyColors.Accent else MusifyColors.OutlineStrong,
                    )
                    MusifyIconButton(Icons.Rounded.MoreHoriz, "More options", onOptions, Modifier.padding(start = 4.dp))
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
private fun ArtistPreview() = MusifyTheme {
    val repo = PreviewData.repository
    ArtistScreen(repo.artist("ar1")!!, repo, PlayerState(), {}, { _, _, _ -> }, {}, {}, {})
}
