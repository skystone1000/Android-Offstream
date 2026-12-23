package com.skystone1000.offstream.ui.screens.search

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.MusicRepository
import com.skystone1000.offstream.data.PreviewData
import com.skystone1000.offstream.data.SearchResults
import com.skystone1000.offstream.data.model.Artist
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.Video
import com.skystone1000.offstream.data.model.asTrack
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.ui.components.ChipStyle
import com.skystone1000.offstream.ui.components.CoverArt
import com.skystone1000.offstream.ui.components.FilterChipRow
import com.skystone1000.offstream.ui.components.LibraryRow
import com.skystone1000.offstream.ui.components.LocalShellClearance
import com.skystone1000.offstream.ui.components.OffstreamIconButton
import com.skystone1000.offstream.ui.components.PlayButton
import com.skystone1000.offstream.ui.components.SearchField
import com.skystone1000.offstream.ui.components.SectionHeader
import com.skystone1000.offstream.ui.components.TrackRow
import com.skystone1000.offstream.ui.components.VideoRow
import com.skystone1000.offstream.ui.components.subtitleOf
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii
import com.skystone1000.offstream.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class ResultFilter(val label: String) { Top("Top"), Songs("Songs"), Artists("Artists"), Albums("Albums"), Playlists("Playlists"), Videos("Videos") }

private const val SEARCH_PAUSE_MS = 150L

/** How many of each kind the Top filter shows. */
private const val TOP_LIMIT = 5

/** 04 Search results: live query, filter chips, top result and lists. */
@Composable
fun SearchResultsScreen(
    repository: MusicRepository,
    player: PlayerState,
    initialQuery: String,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenCollection: (String) -> Unit,
    onPlayArtist: (Artist) -> Unit,
    onPlayVideo: (Video) -> Unit,
    onTrackOptions: ((Track) -> Unit)? = null,
) {
    val input = rememberTextFieldState(initialQuery)
    val query = input.text.toString()
    var filter by rememberSaveable { mutableStateOf(ResultFilter.Top) }
    val results by produceState(remember { repository.search(initialQuery) }, repository, query) {
        if (query.trim() != value.query) delay(SEARCH_PAUSE_MS) // Wait for a pause in typing.
        value = withContext(Dispatchers.Default) { repository.search(query) }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (initialQuery.isEmpty()) focus.requestFocus() }

    Column(Modifier.fillMaxSize().background(OffstreamColors.Background)) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(OffstreamColors.Surface)
                .statusBarsPadding()
                .sideInsets(),
        ) {
            Row(Modifier.padding(start = 4.dp, end = Spacing.screen, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                OffstreamIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, tint = OffstreamColors.Text)
                SearchField(input, Modifier.weight(1f), focusRequester = focus)
            }
            FilterChipRow(
                ResultFilter.entries, filter, { filter = it },
                style = ChipStyle.Outlined, label = { it.label },
                contentPadding = PaddingValues(horizontal = Spacing.screen),
            )
        }

        LazyColumn(Modifier.fillMaxSize().sideInsets(), contentPadding = PaddingValues(top = 12.dp)) {
            when {
                query.isBlank() -> item { EmptyHint("Find it on your phone", "Search for songs, artists, albums and videos.") }
                results.query.isEmpty() -> Unit // The first search is still on its way.
                results.isEmpty -> item { EmptyHint("No results for “${results.query}”", "Check the spelling, or try fewer words.") }
                else -> {
                    val top = results.topArtist
                    val showAll = filter == ResultFilter.Top
                    val shown = if (showAll) results.top(TOP_LIMIT) else results
                    if (showAll && top != null) {
                        item { SectionHeader("Top result", Modifier.padding(horizontal = Spacing.screen), large = false) }
                        item {
                            TopResultCard(top, { onOpenArtist(top.id) }, { onPlayArtist(top) }, Modifier.padding(horizontal = Spacing.screen, vertical = 12.dp))
                        }
                    }
                    if ((showAll || filter == ResultFilter.Songs) && results.tracks.isNotEmpty()) {
                        if (showAll) item { SectionHeader("Songs", Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = 8.dp, bottom = 4.dp), large = false) }
                        val tracks = shown.tracks
                        items(tracks.size, key = { "t" + tracks[it].id }) { i ->
                            val t = tracks[i]
                            TrackRow(
                                t, onClick = { onPlayTracks(tracks, i) },
                                subtitle = "Song · ${t.artistNames}",
                                isCurrent = player.current?.id == t.id, isPlaying = player.isPlaying,
                                onMore = onTrackOptions?.let { { it(t) } },
                            )
                        }
                    }
                    if ((showAll || filter == ResultFilter.Artists) && results.artists.isNotEmpty()) {
                        if (showAll) item { SectionHeader("Artists", Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = 16.dp, bottom = 4.dp), large = false) }
                        items(shown.artists, key = { "a" + it.id }) { a ->
                            LibraryRow(a.name, "Artist", a.color, { onOpenArtist(a.id) }, circle = true, artworkUri = a.artworkUri)
                        }
                    }
                    val collections = when (filter) {
                        ResultFilter.Top -> shown.albums + shown.playlists
                        ResultFilter.Albums -> results.albums
                        ResultFilter.Playlists -> results.playlists
                        else -> emptyList()
                    }
                    if (collections.isNotEmpty()) {
                        if (showAll) item { SectionHeader("Albums & playlists", Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = 16.dp, bottom = 4.dp), large = false) }
                        items(collections, key = { "c" + it.id }) { c ->
                            LibraryRow(c.title, repository.subtitleOf(c), c.color, { onOpenCollection(c.id) }, artworkUri = c.artworkUri)
                        }
                    }
                    if ((showAll || filter == ResultFilter.Videos) && results.videos.isNotEmpty()) {
                        if (showAll) item { SectionHeader("Videos", Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = 16.dp, bottom = 4.dp), large = false) }
                        items(shown.videos, key = { "v" + it.id }) { v ->
                            VideoRow(v, { onPlayVideo(v) }, onMore = onTrackOptions?.let { { it(v.asTrack()) } })
                        }
                    }
                    if (!showAll && results.countOf(filter) == 0) {
                        item { EmptyHint("No ${filter.label.lowercase()} for “${results.query}”", "Try another filter.") }
                    }
                }
            }
            item { Spacer(Modifier.height(LocalShellClearance.current)) }
        }
    }
}

private fun SearchResults.countOf(filter: ResultFilter): Int = when (filter) {
    ResultFilter.Top -> 1
    ResultFilter.Songs -> tracks.size
    ResultFilter.Artists -> artists.size
    ResultFilter.Albums -> albums.size
    ResultFilter.Playlists -> playlists.size
    ResultFilter.Videos -> videos.size
}

@Composable
private fun TopResultCard(artist: Artist, onClick: () -> Unit, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth().semantics { role = Role.Button }, shape = Radii.panel, color = OffstreamColors.Surface) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CoverArt(artist.color, Modifier.size(88.dp), shape = CircleShape, artworkUri = artist.artworkUri)
                Column {
                    Text(artist.name, style = MaterialTheme.typography.headlineSmall)
                    Text("Artist", style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted, modifier = Modifier.padding(top = 4.dp))
                }
            }
            PlayButton(isPlaying = false, onClick = onPlay, size = 48.dp, label = artist.name)
        }
    }
}

/** Instead of results. TalkBack reads it when it appears, because the keyboard keeps the focus. */
@Composable
private fun EmptyHint(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
        Text(body, style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SearchResultsPreview() = OffstreamTheme {
    SearchResultsScreen(PreviewData.repository, PlayerState(), "demo", {}, { _, _ -> }, {}, {}, {}, {})
}
