package com.example.musify.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.MusicRepository
import com.example.musify.data.SampleMusicRepository
import com.example.musify.data.model.CollectionType
import com.example.musify.data.model.LibraryItem
import com.example.musify.ui.components.ChipStyle
import com.example.musify.ui.components.FilterChipRow
import com.example.musify.ui.components.LibraryRow
import com.example.musify.ui.components.MediaCard
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.ShellBottomClearance
import com.example.musify.ui.components.TabHeader
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii
import com.example.musify.ui.theme.Spacing

private enum class LibraryFilter(val label: String) { Playlists("Playlists"), Artists("Artists"), Albums("Albums"), Downloaded("Downloaded") }

private enum class LibrarySort(val label: String) { Recents("Recents"), Alphabetical("Alphabetical") }

/** 05 Your Library: filters, sort, list or grid of playlists, artists and albums. */
@Composable
fun LibraryScreen(
    repository: MusicRepository,
    currentCollectionId: String?,
    onOpenCollection: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onSearch: () -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf<LibraryFilter?>(null) }
    var sort by rememberSaveable { mutableStateOf(LibrarySort.Recents) }
    var grid by rememberSaveable { mutableStateOf(false) }

    val items = repository.library
        .filter { item ->
            when (filter) {
                null -> true
                LibraryFilter.Playlists -> item is LibraryItem.OfCollection && item.collection.type == CollectionType.Playlist
                LibraryFilter.Albums -> item is LibraryItem.OfCollection && item.collection.type == CollectionType.Album
                LibraryFilter.Artists -> item is LibraryItem.OfArtist
                LibraryFilter.Downloaded -> item.downloaded
            }
        }
        .let { list -> if (sort == LibrarySort.Alphabetical) list.sortedBy { it.title } else list.sortedByDescending { it.pinned } }

    Column(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        TabHeader("Your Library", onOpenProfile) {
            MusifyIconButton(Icons.Rounded.Search, "Search your library", onSearch, tint = MusifyColors.Text)
            MusifyIconButton(Icons.Rounded.Add, "Create playlist", {}, tint = MusifyColors.Text)
        }
        FilterChipRow(
            LibraryFilter.entries, filter,
            { filter = if (filter == it) null else it },
            style = ChipStyle.Outlined, label = { it.label },
            contentPadding = PaddingValues(horizontal = Spacing.screen),
        )
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .clip(Radii.pill)
                    .clickable(role = Role.Button) { sort = LibrarySort.entries[(sort.ordinal + 1) % LibrarySort.entries.size] }
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort by", modifier = Modifier.size(18.dp))
                Text(sort.label, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.weight(1f))
            MusifyIconButton(
                if (grid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                if (grid) "List view" else "Grid view",
                { grid = !grid }, tint = MusifyColors.Text, iconSize = 20.dp,
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(if (grid) 3 else 1),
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
                val subtitle = item.subtitle()
                if (grid) {
                    MediaCard(item.title, subtitle, item.color, open, circle = item is LibraryItem.OfArtist, size = 108.dp)
                } else {
                    LibraryRow(
                        item.title, subtitle, item.color, open,
                        circle = item is LibraryItem.OfArtist, pinned = item.pinned, downloaded = item.downloaded,
                        highlighted = item.id == currentCollectionId,
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(ShellBottomClearance)) }
        }
    }
}

private fun LibraryItem.subtitle(): String = when (this) {
    is LibraryItem.OfArtist -> "Artist"
    is LibraryItem.OfCollection -> when {
        collection.id == "liked" -> "Playlist · ${collection.trackIds.size} songs"
        collection.type == CollectionType.Album -> "Album · ${collection.owner}"
        else -> "Playlist · ${collection.owner}"
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun LibraryPreview() = MusifyTheme { LibraryScreen(SampleMusicRepository(), "late-night-drive", {}, {}, {}, {}) }
