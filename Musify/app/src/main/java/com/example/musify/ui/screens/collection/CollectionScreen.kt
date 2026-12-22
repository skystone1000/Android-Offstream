package com.example.musify.ui.screens.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.LIKED_ID
import com.example.musify.data.MusicRepository
import com.example.musify.data.PreviewData
import com.example.musify.data.model.CollectionType
import com.example.musify.data.model.MediaCollection
import com.example.musify.data.model.Track
import com.example.musify.player.PlayerState
import com.example.musify.ui.components.ArtworkSize
import com.example.musify.ui.components.BackBar
import com.example.musify.ui.components.CoverArt
import com.example.musify.ui.components.DragHandle
import com.example.musify.ui.components.IconToggle
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.PlayButton
import com.example.musify.ui.components.ShellBottomClearance
import com.example.musify.ui.components.TrackRow
import com.example.musify.ui.components.contents
import com.example.musify.ui.components.rememberReorderState
import com.example.musify.ui.components.reorderable
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Spacing
import com.example.musify.ui.theme.shade
import com.example.musify.ui.theme.tint

/** 06 Playlist / Album / Folder: art-colored header, actions, big play button and the track list. */
@Composable
fun CollectionScreen(
    collection: MediaCollection,
    repository: MusicRepository,
    player: PlayerState,
    onBack: () -> Unit,
    onPlay: (tracks: List<Track>, startIndex: Int, shuffle: Boolean?) -> Unit,
    onTogglePlay: () -> Unit,
    onOpenArtist: (String) -> Unit,
    saved: Boolean = false,
    onToggleSaved: () -> Unit = {},
    onOptions: () -> Unit = {},
    onTrackOptions: (Track) -> Unit = {},
    onMoveTrack: ((Track, target: Track) -> Unit)? = null,
) {
    val tracks = remember(repository, collection) { repository.tracksOf(collection) }
    val meta = remember(collection, tracks) { meta(collection, tracks) }
    var shuffle by rememberSaveable(collection.id) { mutableStateOf(false) }
    val isThisPlaying = player.contextId == collection.id && player.current != null
    val headerColor = collection.color.tint(0.12f)

    val listState = rememberLazyListState()
    val reorder = rememberReorderState(listState, tracks, { it.id }) { from, to -> onMoveTrack?.invoke(tracks[from], tracks[to]) }

    Box(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        LazyColumn(Modifier.fillMaxSize(), listState) {
            item {
                Box {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(440.dp)
                            .background(Brush.verticalGradient(0f to headerColor, 0.45f to collection.color.shade(0.45f), 1f to MusifyColors.Background)),
                    )
                    Column {
                        BackBar(onBack)
                        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.screen)) {
                            CoverArt(
                                collection.color, Modifier.align(Alignment.CenterHorizontally).size(208.dp), elevation = 24.dp,
                                artworkUri = collection.artworkUri, artworkPx = ArtworkSize.FULL,
                            )
                            Text(
                                collection.title,
                                style = MaterialTheme.typography.headlineMedium,
                                modifier = Modifier.padding(top = 20.dp).semantics { heading() },
                            )
                            if (collection.description.isNotEmpty()) {
                                Text(collection.description, style = MaterialTheme.typography.bodyMedium, color = MusifyColors.Text.copy(alpha = 0.78f), modifier = Modifier.padding(top = 6.dp))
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
                            Text(meta, style = MaterialTheme.typography.bodyMedium, color = MusifyColors.TextMuted, modifier = Modifier.padding(top = 6.dp))
                        }
                        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = Spacing.screen, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            // Liked Songs is always in the library.
                            if (collection.id != LIKED_ID) {
                                IconToggle(Icons.Rounded.FavoriteBorder, "Save to Your Library", saved, onToggleSaved, activeIcon = Icons.Rounded.Favorite)
                            }
                            if (tracks.isNotEmpty() || collection.isUserPlaylist) MusifyIconButton(Icons.Rounded.MoreHoriz, "More options", onOptions)
                            Spacer(Modifier.weight(1f))
                            IconToggle(Icons.Rounded.Shuffle, "Shuffle play", shuffle, { shuffle = !shuffle }, iconSize = 26.dp)
                            Spacer(Modifier.size(8.dp))
                            PlayButton(
                                isPlaying = isThisPlaying && player.isPlaying,
                                onClick = { if (isThisPlaying) onTogglePlay() else onPlay(tracks, 0, shuffle) },
                                label = collection.title,
                            )
                        }
                    }
                }
            }
            itemsIndexed(reorder.order, key = { _, t -> t.id }) { i, t ->
                TrackRow(
                    t,
                    onClick = { onPlay(tracks, tracks.indexOf(t), null) },
                    modifier = if (onMoveTrack != null) Modifier.reorderable(reorder, t.id) else Modifier,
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
            if (tracks.isEmpty()) {
                item {
                    Text(
                        if (collection.id == LIKED_ID) "Songs you like will show up here." else "Nothing here yet.",
                        style = MaterialTheme.typography.bodyLarge, color = MusifyColors.TextMuted,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                }
            }
            item { Spacer(Modifier.height(ShellBottomClearance)) }
        }
    }
}

private fun meta(c: MediaCollection, tracks: List<Track>): String {
    val minutes = tracks.sumOf { it.durationMs } / 60_000
    val length = if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
    return listOfNotNull(c.type.label, c.year?.toString(), tracks.contents(), length).joinToString(" · ")
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun CollectionPreview() = MusifyTheme {
    val repo = PreviewData.repository
    CollectionScreen(repo.collection("al1")!!, repo, PlayerState(), {}, { _, _, _ -> }, {}, {})
}
