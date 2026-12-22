package com.example.musify.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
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
import com.example.musify.data.model.CollectionType
import com.example.musify.data.model.LibraryItem
import com.example.musify.ui.components.ChipStyle
import com.example.musify.ui.components.FilterChipRow
import com.example.musify.ui.components.GridToggle
import com.example.musify.ui.components.LibraryRow
import com.example.musify.ui.components.LocalShellClearance
import com.example.musify.ui.components.MediaCard
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.SortBar
import com.example.musify.ui.components.TabHeader
import com.example.musify.ui.components.next
import com.example.musify.ui.components.subtitleOf
import com.example.musify.ui.layout.FittingColumns
import com.example.musify.ui.layout.sideInsets
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Spacing

private enum class LibraryFilter(val label: String) { Playlists("Playlists"), Artists("Artists"), Albums("Albums"), Folders("Folders") }

private enum class LibrarySort(val label: String) { Recents("Recents"), Alphabetical("Alphabetical") }

/** 05 Your Library: filters, sort, list or grid of playlists, artists, albums and folders. */
@Composable
fun LibraryScreen(
    repository: MusicRepository,
    currentCollectionId: String?,
    isPlaying: Boolean,
    onOpenCollection: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSearch: () -> Unit,
    onCreatePlaylist: () -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf<LibraryFilter?>(null) }
    var sort by rememberSaveable { mutableStateOf(LibrarySort.Recents) }
    var grid by rememberSaveable { mutableStateOf(false) }

    val items = remember(repository, filter, sort) {
        val shown = repository.library.filter { it.matches(filter) } // In "Recents" order already.
        if (sort == LibrarySort.Alphabetical) shown.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }) else shown
    }

    Column(Modifier.fillMaxSize().background(MusifyColors.Background).sideInsets()) {
        TabHeader("Your Library", onOpenSettings) {
            MusifyIconButton(Icons.Rounded.Search, "Search your library", onSearch, tint = MusifyColors.Text)
            MusifyIconButton(Icons.Rounded.Add, "New playlist", onCreatePlaylist, tint = MusifyColors.Text)
        }
        FilterChipRow(
            LibraryFilter.entries, filter,
            { filter = if (filter == it) null else it },
            style = ChipStyle.Outlined, label = { it.label },
            contentPadding = PaddingValues(horizontal = Spacing.screen),
        )
        SortBar(sort.label, { sort = sort.next() }) { GridToggle(grid) { grid = !grid } }

        LazyVerticalGrid(
            columns = if (grid) FittingColumns(130.dp, 3, Spacing.screen * 2) else FittingColumns(420.dp, 1),
            modifier = Modifier.fillMaxSize(),
            contentPadding = if (grid) PaddingValues(horizontal = Spacing.screen) else PaddingValues(0.dp),
            horizontalArrangement = Arrangement.spacedBy(if (grid) 12.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(if (grid) 16.dp else 0.dp),
        ) {
            if (items.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "Nothing here yet.", style = MaterialTheme.typography.bodyLarge, color = MusifyColors.TextMuted,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(48.dp),
                    )
                }
            }
            items(items, key = { it.id }) { item ->
                val open = {
                    when (item) {
                        is LibraryItem.OfArtist -> onOpenArtist(item.id)
                        is LibraryItem.OfCollection -> onOpenCollection(item.id)
                    }
                }
                val subtitle = item.subtitle(repository)
                if (grid) {
                    MediaCard(item.title, subtitle, item.color, open, circle = item is LibraryItem.OfArtist, size = null, artworkUri = item.artworkUri)
                } else {
                    LibraryRow(
                        item.title, subtitle, item.color, open,
                        circle = item is LibraryItem.OfArtist, pinned = item.pinned, artworkUri = item.artworkUri,
                        highlighted = item.id == currentCollectionId, isPlaying = isPlaying,
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(LocalShellClearance.current)) }
        }
    }
}

private fun LibraryItem.matches(filter: LibraryFilter?): Boolean {
    val type = (this as? LibraryItem.OfCollection)?.collection?.type
    return when (filter) {
        null -> true
        LibraryFilter.Playlists -> type == CollectionType.Playlist
        LibraryFilter.Albums -> type == CollectionType.Album
        LibraryFilter.Folders -> type == CollectionType.Folder
        LibraryFilter.Artists -> this is LibraryItem.OfArtist
    }
}

private fun LibraryItem.subtitle(repository: MusicRepository): String = when (this) {
    is LibraryItem.OfArtist -> "Artist"
    is LibraryItem.OfCollection -> repository.subtitleOf(collection)
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun LibraryPreview() = MusifyTheme { LibraryScreen(PreviewData.repository, "p1", true, {}, {}, {}, {}, {}) }
