package com.example.musify.ui.screens.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.MusicRepository
import com.example.musify.data.SampleMusicRepository
import com.example.musify.data.model.CollectionType
import com.example.musify.data.model.MediaCollection
import com.example.musify.data.model.Track
import com.example.musify.data.model.formatCount
import com.example.musify.player.PlayerState
import com.example.musify.ui.components.Avatar
import com.example.musify.ui.components.BackBar
import com.example.musify.ui.components.CoverArt
import com.example.musify.ui.components.IconToggle
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.MusifyLogo
import com.example.musify.ui.components.PlayButton
import com.example.musify.ui.components.ShellBottomClearance
import com.example.musify.ui.components.TrackRow
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Spacing
import com.example.musify.ui.theme.shade
import com.example.musify.ui.theme.tint

/** 06 Playlist / Album: art-colored header, actions, big play button and the track list. */
@Composable
fun CollectionScreen(
    collection: MediaCollection,
    repository: MusicRepository,
    player: PlayerState,
    onBack: () -> Unit,
    onPlay: (tracks: List<Track>, startIndex: Int, shuffle: Boolean) -> Unit,
    onTogglePlay: () -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val tracks = repository.tracksOf(collection)
    var saved by rememberSaveable(collection.id) { mutableStateOf(collection.id == "liked" || collection.owner == "You") }
    var shuffle by rememberSaveable(collection.id) { mutableStateOf(false) }
    val isThisPlaying = player.contextTitle == collection.title && player.current != null
    val headerColor = collection.color.tint(0.12f)

    Box(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(440.dp)
                .background(Brush.verticalGradient(0f to headerColor, 0.45f to collection.color.shade(0.45f), 1f to MusifyColors.Background)),
        )
        LazyColumn(Modifier.fillMaxSize()) {
            item { BackBar(onBack) }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.screen)) {
                    CoverArt(collection.color, Modifier.align(Alignment.CenterHorizontally).size(208.dp), elevation = 24.dp)
                    Text(
                        collection.title,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(top = 20.dp).semantics { heading() },
                    )
                    if (collection.description.isNotEmpty()) {
                        Text(collection.description, style = MaterialTheme.typography.bodyMedium, color = MusifyColors.Text.copy(alpha = 0.78f), modifier = Modifier.padding(top = 6.dp))
                    }
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when {
                            collection.ownerIsMusify -> MusifyLogo(size = 22.dp, contentDescription = null)
                            collection.owner == "You" -> Avatar("S", size = 22.dp)
                            else -> collection.artistId?.let { id -> repository.artist(id)?.let { CoverArt(it.color, Modifier.size(22.dp), shape = CircleShape) } }
                        }
                        Text(collection.owner, style = MaterialTheme.typography.titleSmall)
                    }
                    Text(meta(collection, tracks), style = MaterialTheme.typography.bodyMedium, color = MusifyColors.TextMuted, modifier = Modifier.padding(top = 6.dp))
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = Spacing.screen, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconToggle(Icons.Rounded.FavoriteBorder, "Save to Your Library", saved, { saved = !saved }, activeIcon = Icons.Rounded.Favorite)
                    MusifyIconButton(Icons.Outlined.ArrowCircleDown, "Download", {})
                    MusifyIconButton(Icons.Rounded.MoreHoriz, "More options", {})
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
            itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
                TrackRow(
                    t,
                    onClick = { onPlay(tracks, i, false) },
                    isCurrent = isThisPlaying && player.current?.id == t.id,
                    isPlaying = player.isPlaying,
                    showArt = collection.type == CollectionType.Playlist,
                    number = if (collection.type == CollectionType.Album) i + 1 else null,
                    onMore = { t.artistIds.firstOrNull()?.let(onOpenArtist) },
                )
            }
            item { Spacer(Modifier.height(ShellBottomClearance)) }
        }
    }
}

private fun meta(c: MediaCollection, tracks: List<Track>): String {
    val minutes = tracks.sumOf { it.durationMs } / 60_000
    val length = if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
    return when {
        c.type == CollectionType.Album -> "Album · ${c.year ?: ""} · ${tracks.size} songs, $length"
        c.saves > 0 -> "${c.saves.formatCount()} saves · $length"
        else -> "${tracks.size} songs · $length"
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun CollectionPreview() = MusifyTheme {
    val repo = SampleMusicRepository()
    CollectionScreen(repo.collection("late-night-drive")!!, repo, PlayerState(), {}, { _, _, _ -> }, {}, {})
}
