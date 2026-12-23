package com.skystone1000.offstream.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.navigation.BrowseKind
import com.skystone1000.offstream.ui.components.CategoryTile
import com.skystone1000.offstream.ui.components.LocalShellClearance
import com.skystone1000.offstream.ui.components.SearchLauncher
import com.skystone1000.offstream.ui.components.SectionHeader
import com.skystone1000.offstream.ui.components.TabHeader
import com.skystone1000.offstream.ui.layout.FittingColumns
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Spacing

private class BrowseTile(val color: Color, val artColor: Color, val darkText: Boolean = false)

private val BrowseKind.tile
    get() = when (this) {
        BrowseKind.Songs -> BrowseTile(Color(0xFFC2410C), OffstreamColors.Cobalt)
        BrowseKind.Albums -> BrowseTile(Color(0xFF9C3BB0), OffstreamColors.Fern)
        BrowseKind.Artists -> BrowseTile(Color(0xFF1F6F62), OffstreamColors.Mustard)
        BrowseKind.Folders -> BrowseTile(OffstreamColors.Indigo, OffstreamColors.Teal)
        BrowseKind.Playlists -> BrowseTile(OffstreamColors.Mustard, OffstreamColors.Orchid, darkText = true)
        BrowseKind.Genres -> BrowseTile(Color(0xFF2B4AB2), OffstreamColors.Blush)
    }

private val VideosTile = BrowseTile(Color(0xFFB23A64), OffstreamColors.Ember)

/** 03 Search: the search bar, and a tile for every kind of media on the phone. */
@Composable
fun SearchScreen(onOpenSearch: () -> Unit, onBrowse: (BrowseKind) -> Unit, onOpenVideos: () -> Unit, onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().background(OffstreamColors.Background).sideInsets()) {
        TabHeader("Search", onOpenSettings)
        LazyVerticalGrid(
            columns = FittingColumns(200.dp, 2, Spacing.screen * 2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = Spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { SearchLauncher(onClick = onOpenSearch) }
            item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Browse all", Modifier.padding(top = 12.dp), large = false) }
            items(BrowseKind.entries, key = { it.name }) { kind ->
                CategoryTile(kind.label, kind.tile.color, kind.tile.artColor, { onBrowse(kind) }, darkText = kind.tile.darkText)
            }
            item { CategoryTile("Videos", VideosTile.color, VideosTile.artColor, onOpenVideos) }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(LocalShellClearance.current)) }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SearchPreview() = OffstreamTheme { SearchScreen({}, {}, {}, {}) }
