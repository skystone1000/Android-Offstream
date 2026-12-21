package com.example.musify.ui.screens.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.MusicRepository
import com.example.musify.data.PreviewData
import com.example.musify.data.model.Artist
import com.example.musify.data.model.Track
import com.example.musify.data.model.Video
import com.example.musify.data.model.asTrack
import com.example.musify.data.model.counted
import com.example.musify.navigation.BrowseKind
import com.example.musify.player.PlayerState
import com.example.musify.ui.components.BackBar
import com.example.musify.ui.components.FolderRow
import com.example.musify.ui.components.LibraryRow
import com.example.musify.ui.components.ShellBottomClearance
import com.example.musify.ui.components.SortBar
import com.example.musify.ui.components.TrackRow
import com.example.musify.ui.components.VideoRow
import com.example.musify.ui.components.contentsOf
import com.example.musify.ui.components.folderSubtitle
import com.example.musify.ui.components.next
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme

private enum class SongSort(val label: String) { Title("Title"), Artist("Artist"), DateAdded("Date added") }
private enum class AlbumSort(val label: String) { Title("Title"), Artist("Artist") }
private enum class VideoSort(val label: String) { DateAdded("Date added"), Title("Title"), Duration("Duration") }

/** 14 Browse: everything of one [kind] on the phone, sorted. */
@Composable
fun BrowseScreen(
    kind: BrowseKind,
    repository: MusicRepository,
    player: PlayerState,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onOpenCollection: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onPlayVideo: (Video) -> Unit,
    onTrackOptions: ((Track) -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        BackBar(onBack, title = kind.label)
        when (kind) {
            BrowseKind.Songs -> Songs(repository, player, onPlayTracks, onTrackOptions)
            BrowseKind.Albums -> Albums(repository, onOpenCollection)
            BrowseKind.Artists -> Items(repository.artists, { it.id }) { a ->
                LibraryRow(a.name, a.trackCount.counted("song"), a.color, { onOpenArtist(a.id) }, circle = true, artworkUri = a.artworkUri)
            }
            BrowseKind.Folders -> Items(repository.folders, { it.id }) { f ->
                FolderRow(f.title, f.folderSubtitle(), f.color, { onOpenCollection(f.id) })
            }
            BrowseKind.Playlists -> Items(repository.playlists, { it.id }) { p ->
                LibraryRow(p.title, repository.contentsOf(p), p.color, { onOpenCollection(p.id) }, artworkUri = p.artworkUri)
            }
            BrowseKind.Videos -> Videos(repository, onPlayVideo, onTrackOptions)
        }
    }
}

@Composable
private fun Songs(repository: MusicRepository, player: PlayerState, onPlay: (List<Track>, Int) -> Unit, onOptions: ((Track) -> Unit)?) {
    var sort by rememberSaveable { mutableStateOf(SongSort.Title) }
    val tracks = remember(repository.allTracks, sort) {
        when (sort) {
            SongSort.Title -> repository.allTracks // The index is sorted by title already.
            SongSort.Artist -> repository.allTracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.artistNames })
            SongSort.DateAdded -> repository.allTracks.sortedByDescending { it.dateAddedSec }
        }
    }
    if (tracks.isNotEmpty()) SortBar(sort.label, { sort = sort.next() }) { Count(tracks.size.counted("song")) }
    LazyColumn(Modifier.fillMaxSize()) {
        if (tracks.isEmpty()) item { Empty() }
        itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
            TrackRow(
                t, onClick = { onPlay(tracks, i) },
                isCurrent = player.current?.id == t.id, isPlaying = player.isPlaying,
                onMore = onOptions?.let { { it(t) } },
            )
        }
        item { Spacer(Modifier.height(ShellBottomClearance)) }
    }
}

@Composable
private fun Albums(repository: MusicRepository, onOpen: (String) -> Unit) {
    var sort by rememberSaveable { mutableStateOf(AlbumSort.Title) }
    val albums = remember(repository.albums, sort) {
        if (sort == AlbumSort.Title) repository.albums else repository.albums.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.owner })
    }
    if (albums.isNotEmpty()) SortBar(sort.label, { sort = sort.next() }) { Count(albums.size.counted("album")) }
    Items(albums, { it.id }) { a ->
        LibraryRow(a.title, "${a.owner} · ${a.trackIds.size.counted("song")}", a.color, { onOpen(a.id) }, artworkUri = a.artworkUri)
    }
}

@Composable
private fun Videos(repository: MusicRepository, onPlay: (Video) -> Unit, onOptions: ((Track) -> Unit)?) {
    var sort by rememberSaveable { mutableStateOf(VideoSort.DateAdded) }
    val videos = remember(repository.videos, sort) {
        when (sort) {
            VideoSort.DateAdded -> repository.videos // Newest first already.
            VideoSort.Title -> repository.videos.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            VideoSort.Duration -> repository.videos.sortedByDescending { it.durationMs }
        }
    }
    if (videos.isNotEmpty()) SortBar(sort.label, { sort = sort.next() }) { Count(videos.size.counted("video")) }
    Items(videos, { it.id }) { v -> VideoRow(v, { onPlay(v) }, onMore = onOptions?.let { { it(v.asTrack()) } }) }
}

@Composable
private fun Count(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MusifyColors.TextMuted, modifier = Modifier.padding(end = 12.dp))

@Composable
private fun <T> Items(items: List<T>, key: (T) -> Any, row: @Composable (T) -> Unit) = LazyColumn(Modifier.fillMaxSize()) {
    if (items.isEmpty()) item { Empty() }
    items(items, key = key) { row(it) }
    item { Spacer(Modifier.height(ShellBottomClearance)) }
}

@Composable
private fun Empty() = Text(
    "Nothing here yet.", style = MaterialTheme.typography.bodyLarge, color = MusifyColors.TextMuted,
    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(48.dp),
)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun BrowseSongsPreview() = MusifyTheme { BrowseScreen(BrowseKind.Songs, PreviewData.repository, PlayerState(), {}, { _, _ -> }, {}, {}, {}) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun BrowseFoldersPreview() = MusifyTheme { BrowseScreen(BrowseKind.Folders, PreviewData.repository, PlayerState(), {}, { _, _ -> }, {}, {}, {}) }
