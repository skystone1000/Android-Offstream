package com.skystone1000.offstream.ui.screens.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.LIKED_ID
import com.skystone1000.offstream.data.MusicRepository
import com.skystone1000.offstream.data.PreviewData
import com.skystone1000.offstream.data.model.CollectionType
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.media.rememberBackdrop
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.ui.components.ArtworkSize
import com.skystone1000.offstream.ui.components.BackBar
import com.skystone1000.offstream.ui.components.CoverArt
import com.skystone1000.offstream.ui.components.DragHandle
import com.skystone1000.offstream.ui.components.IconToggle
import com.skystone1000.offstream.ui.components.LocalShellClearance
import com.skystone1000.offstream.ui.components.LocalSideBar
import com.skystone1000.offstream.ui.components.MissingSongs
import com.skystone1000.offstream.ui.components.OffstreamIconButton
import com.skystone1000.offstream.ui.components.PlayButton
import com.skystone1000.offstream.ui.components.TrackRow
import com.skystone1000.offstream.ui.components.contents
import com.skystone1000.offstream.ui.components.missingSongs
import com.skystone1000.offstream.ui.components.rememberReorderState
import com.skystone1000.offstream.ui.components.reorderable
import com.skystone1000.offstream.ui.layout.LOW_WINDOW_DP
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Spacing
import com.skystone1000.offstream.ui.theme.shade
import com.skystone1000.offstream.ui.theme.tint

/** 06 Playlist / Album / Folder: art-colored header, actions, big play button and the track list. */
@Composable
fun CollectionScreen(
    collection: MediaCollection,
    repository: MusicRepository,
    player: PlayerState,
    onBack: () -> Unit,
    onPlay: (tracks: List<Track>, startIndex: Int, shuffle: Boolean?) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleShuffle: () -> Unit,
    onOpenArtist: (String) -> Unit,
    saved: Boolean = false,
    onToggleSaved: () -> Unit = {},
    onOptions: () -> Unit = {},
    onTrackOptions: (Track) -> Unit = {},
    onMoveTrack: ((Track, target: Track) -> Unit)? = null,
) {
    val tracks = remember(repository, collection) { repository.tracksOf(collection) }
    val meta = remember(collection, tracks) { meta(collection, tracks) }
    val isThisPlaying = player.contextId == collection.id && player.current != null
    val backdrop = rememberBackdrop(collection.artworkUri, collection.color)

    val listState = rememberLazyListState()
    val reorder = rememberReorderState(listState, tracks, { it.id }) { from, to -> onMoveTrack?.invoke(tracks[from], tracks[to]) }

    BoxWithConstraints(Modifier.fillMaxSize().background(OffstreamColors.Background)) {
        val wide = LocalSideBar.current
        val low = maxHeight.value < LOW_WINDOW_DP
        LazyColumn(Modifier.fillMaxSize(), listState) {
            item {
                Box {
                    Box(
                        (if (wide) Modifier.matchParentSize() else Modifier.fillMaxWidth().height(440.dp))
                            .background(Brush.verticalGradient(0f to backdrop.tint(0.12f), 0.45f to backdrop.shade(0.1f), 1f to OffstreamColors.Background)),
                    )
                    BackBar(onBack, Modifier.sideInsets())
                    // The cover starts under the arrow of the back bar, not under the whole bar.
                    Column(Modifier.sideInsets().statusBarsPadding().padding(top = if (wide) 44.dp else 56.dp)) {
                        val cover = @Composable { modifier: Modifier ->
                            CoverArt(collection.color, modifier, elevation = 24.dp, artworkUri = collection.artworkUri, artworkPx = ArtworkSize.FULL)
                        }
                        val facts = @Composable { Facts(collection, repository, meta, onOpenArtist) }
                        val buttons = @Composable { modifier: Modifier ->
                            Row(modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                // Liked is always in the library.
                                if (collection.id != LIKED_ID) {
                                    IconToggle(Icons.Rounded.FavoriteBorder, "Save to Your Library", saved, onToggleSaved, activeIcon = Icons.Rounded.Favorite)
                                }
                                if (tracks.isNotEmpty() || collection.isUserPlaylist || collection.missing > 0) OffstreamIconButton(Icons.Rounded.MoreHoriz, "More options", onOptions)
                                Spacer(Modifier.weight(1f))
                                IconToggle(Icons.Rounded.Shuffle, "Shuffle", player.shuffle, onToggleShuffle, iconSize = 26.dp)
                                Spacer(Modifier.size(8.dp))
                                PlayButton(
                                    isPlaying = isThisPlaying && player.isPlaying,
                                    onClick = { if (isThisPlaying) onTogglePlay() else onPlay(tracks, 0, player.shuffle) },
                                    label = collection.title,
                                )
                            }
                        }
                        if (wide) {
                            Row(Modifier.padding(start = Spacing.screen, end = Spacing.screen, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                cover(Modifier.size(if (low) 160.dp else 208.dp))
                                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                    Column(Modifier.padding(start = 10.dp)) { facts() }
                                    buttons(Modifier)
                                }
                            }
                        } else {
                            Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.screen)) {
                                cover(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 20.dp).size(208.dp))
                                facts()
                            }
                            buttons(Modifier.padding(start = 6.dp, end = Spacing.screen, bottom = 8.dp))
                        }
                    }
                }
            }
            itemsIndexed(reorder.order, key = { _, t -> t.id }) { i, t ->
                TrackRow(
                    t,
                    onClick = { onPlay(tracks, tracks.indexOf(t), null) },
                    modifier = (if (onMoveTrack != null) Modifier.reorderable(reorder, t.id) else Modifier).sideInsets(),
                    isCurrent = isThisPlaying && player.current?.id == t.id,
                    isPlaying = player.isPlaying,
                    showArt = collection.type != CollectionType.Album,
                    number = if (collection.type == CollectionType.Album) t.trackNumber ?: (i + 1) else null,
                    onMore = { onTrackOptions(t) },
                    trailing = if (onMoveTrack == null) null else {
                        { DragHandle(reorder, t.id) }
                    },
                )
            }
            if (tracks.isEmpty() && collection.missing == 0) {
                item {
                    Text(
                        if (collection.id == LIKED_ID) "Songs and videos you like will show up here." else "Nothing here yet.",
                        style = MaterialTheme.typography.bodyLarge, color = OffstreamColors.TextMuted,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                }
            }
            item { Spacer(Modifier.height(LocalShellClearance.current)) }
        }
    }
}

/** Title, description, artist, and how much is in it. */
@Composable
private fun Facts(collection: MediaCollection, repository: MusicRepository, meta: String, onOpenArtist: (String) -> Unit) = Column {
    Text(collection.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
    if (collection.description.isNotEmpty()) {
        Text(collection.description, style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.Text.copy(alpha = 0.78f), modifier = Modifier.padding(top = 6.dp))
    }
    collection.artistId?.let(repository::artist)?.let { artist ->
        Row(
            Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { onOpenArtist(artist.id) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CoverArt(artist.color, Modifier.size(22.dp), shape = CircleShape, artworkUri = artist.artworkUri)
            Text(artist.name, style = MaterialTheme.typography.titleSmall)
        }
    }
    Text(meta, style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted, modifier = Modifier.padding(top = 6.dp))
    collection.missingSongs?.let { MissingSongs(it, Modifier.padding(top = 6.dp)) }
}

private fun meta(c: MediaCollection, tracks: List<Track>): String {
    val minutes = tracks.sumOf { it.durationMs } / 60_000
    val length = if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
    return listOfNotNull(c.type.label, c.year?.toString(), tracks.contents(), length).joinToString(" · ")
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun CollectionPreview() = OffstreamTheme {
    val repo = PreviewData.repository
    CollectionScreen(repo.collection("al1")!!, repo, PlayerState(), {}, { _, _, _ -> }, {}, {}, {})
}
