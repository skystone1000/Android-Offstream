package com.skystone1000.offstream.ui.screens.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import com.skystone1000.offstream.data.MusicRepository
import com.skystone1000.offstream.data.PreviewData
import com.skystone1000.offstream.data.model.Artist
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.counted
import com.skystone1000.offstream.navigation.BrowseKind
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.ui.components.BackBar
import com.skystone1000.offstream.ui.components.FolderRow
import com.skystone1000.offstream.ui.components.LibraryRow
import com.skystone1000.offstream.ui.components.LocalShellClearance
import com.skystone1000.offstream.ui.components.SortBar
import com.skystone1000.offstream.ui.components.TrackRow
import com.skystone1000.offstream.ui.components.contentsOf
import com.skystone1000.offstream.ui.components.folderSubtitle
import com.skystone1000.offstream.ui.components.next
import com.skystone1000.offstream.ui.layout.FittingColumns
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme

private enum class SongSort(val label: String) { Title("Title"), Artist("Artist"), DateAdded("Date added") }
private enum class AlbumSort(val label: String) { Title("Title"), Artist("Artist") }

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
    onTrackOptions: ((Track) -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize().background(OffstreamColors.Background).sideInsets()) {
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
            BrowseKind.Genres -> Items(repository.genres, { it.id }) { g ->
                LibraryRow(g.title, g.trackIds.size.counted("song"), g.color, { onOpenCollection(g.id) }, artworkUri = g.artworkUri)
            }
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
    LazyVerticalGrid(FittingColumns(420.dp, 1), Modifier.fillMaxSize()) {
        if (tracks.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Empty() }
        itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
            TrackRow(
                t, onClick = { onPlay(tracks, i) },
                isCurrent = player.current?.id == t.id, isPlaying = player.isPlaying,
                onMore = onOptions?.let { { it(t) } },
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(LocalShellClearance.current)) }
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
private fun Count(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted, modifier = Modifier.padding(end = 12.dp))

@Composable
private fun <T> Items(items: List<T>, key: (T) -> Any, row: @Composable (T) -> Unit) = LazyVerticalGrid(FittingColumns(420.dp, 1), Modifier.fillMaxSize()) {
    if (items.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Empty() }
    items(items, key = key) { row(it) }
    item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(LocalShellClearance.current)) }
}

@Composable
private fun Empty() = Text(
    "Nothing here yet.", style = MaterialTheme.typography.bodyLarge, color = OffstreamColors.TextMuted,
    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(48.dp),
)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun BrowseSongsPreview() = OffstreamTheme { BrowseScreen(BrowseKind.Songs, PreviewData.repository, PlayerState(), {}, { _, _ -> }, {}, {}) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun BrowseFoldersPreview() = OffstreamTheme { BrowseScreen(BrowseKind.Folders, PreviewData.repository, PlayerState(), {}, { _, _ -> }, {}, {}) }
