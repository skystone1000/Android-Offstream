package com.example.musify.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.MusicRepository
import com.example.musify.data.SampleMusicRepository
import com.example.musify.ui.components.CategoryTile
import com.example.musify.ui.components.SearchLauncher
import com.example.musify.ui.components.SectionHeader
import com.example.musify.ui.components.ShellBottomClearance
import com.example.musify.ui.components.TabHeader
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Spacing

/** 03 Search: the search bar and the category tiles. */
@Composable
fun SearchScreen(
    repository: MusicRepository,
    onOpenSearch: (String) -> Unit,
    onOpenCategory: (Int) -> Unit,
    onOpenProfile: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MusifyColors.Background)) {
    TabHeader("Search", onOpenProfile)
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Spacing.screen),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(2) }) { SearchLauncher(onClick = { onOpenSearch("") }) }
        item(span = { GridItemSpan(2) }) { SectionHeader("Start browsing", Modifier.padding(top = 12.dp), large = false) }
        itemsIndexed(repository.startBrowsing, key = { _, c -> "start-" + c.title }) { i, c ->
            CategoryTile(c.title, c.color, c.artColor, { onOpenCategory(i) }, height = 64.dp)
        }
        item(span = { GridItemSpan(2) }) { SectionHeader("Browse all", Modifier.padding(top = 12.dp), large = false) }
        itemsIndexed(repository.categories, key = { _, c -> "cat-" + c.title }) { i, c ->
            CategoryTile(c.title, c.color, c.artColor, { onOpenCategory(i + repository.startBrowsing.size) }, darkText = c.darkText)
        }
        item(span = { GridItemSpan(2) }) { Spacer(Modifier.height(ShellBottomClearance)) }
    }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SearchPreview() = MusifyTheme { SearchScreen(SampleMusicRepository(), {}, {}, {}) }
