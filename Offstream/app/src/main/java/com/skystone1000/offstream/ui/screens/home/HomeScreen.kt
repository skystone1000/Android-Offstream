package com.skystone1000.offstream.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.MusicRepository
import com.skystone1000.offstream.data.PreviewData
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.Video
import com.skystone1000.offstream.data.model.watched
import com.skystone1000.offstream.ui.components.Banner
import com.skystone1000.offstream.ui.components.ButtonVariant
import com.skystone1000.offstream.ui.components.FilterChipRow
import com.skystone1000.offstream.ui.components.LocalShellClearance
import com.skystone1000.offstream.ui.components.MediaShelf
import com.skystone1000.offstream.ui.components.OffstreamButton
import com.skystone1000.offstream.ui.components.QuickPickTile
import com.skystone1000.offstream.ui.components.SectionHeader
import com.skystone1000.offstream.ui.components.ShelfItem
import com.skystone1000.offstream.ui.components.TabHeader
import com.skystone1000.offstream.ui.components.VideoCard
import com.skystone1000.offstream.ui.components.subtitleOf
import com.skystone1000.offstream.ui.layout.LOW_WINDOW_DP
import com.skystone1000.offstream.ui.layout.quickPickColumns
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii
import com.skystone1000.offstream.ui.theme.Spacing
import java.time.LocalTime

private enum class HomeFilter { All, Music, Videos }

private const val HOME_VIDEOS = 10

/** 02 Home: filters, greeting, the quick-pick grid and shelves of what's on the phone. */
@Composable
fun HomeScreen(
    repository: MusicRepository,
    videoPositions: Map<String, Long>,
    canReadAudio: Boolean,
    onOpenCollection: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenVideos: () -> Unit,
    onPlayVideo: (Video) -> Unit,
    onVideoOptions: (Video) -> Unit,
    onRescan: () -> Unit,
    onManageAccess: () -> Unit,
    hour: Int = LocalTime.now().hour,
) {
    var filter by rememberSaveable { mutableStateOf(HomeFilter.All) }
    BoxWithConstraints(Modifier.fillMaxSize().background(OffstreamColors.Background)) {
        val low = maxHeight.value < LOW_WINDOW_DP
        Box(
            Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF2A1A14), OffstreamColors.Background.copy(alpha = 0f)))),
        )
        LazyColumn(Modifier.fillMaxSize().sideInsets()) {
            item {
                TabHeader(title = null, onSettings = onOpenSettings) {
                    FilterChipRow(HomeFilter.entries, filter, { filter = it }, Modifier.weight(1f))
                }
            }
            item {
                Text(
                    greeting(hour),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = 8.dp, bottom = 16.dp).semantics { heading() },
                )
            }
            if (!canReadAudio && filter != HomeFilter.Videos) {
                item { Banner("Offstream can't see your music yet.", "Allow", onManageAccess, Modifier.padding(start = Spacing.screen, end = Spacing.screen, bottom = 16.dp)) }
            }
            if (!repository.hasDeviceMedia) {
                item { NothingFoundCard(hasDemo = repository.allTracks.isNotEmpty() || repository.videos.isNotEmpty(), onRescan) }
            }
            if (filter != HomeFilter.Videos) {
                if (repository.hasDeviceMedia) item { QuickPicks(repository.quickPicks, onOpenCollection, maxRows = if (low) 2 else Int.MAX_VALUE) }
                shelf("Recently played", repository.recentlyPlayed.map { it.toShelfItem(repository) }, onOpenCollection, onShowAll = onOpenLibrary)
                shelf("Recently added", repository.recentlyAdded.map { it.toShelfItem(repository) }, onOpenCollection)
                shelf(
                    "Your top artists",
                    repository.topArtists.map { ShelfItem(it.id, it.name, "Artist", it.color, circle = true, artworkUri = it.artworkUri) },
                    onOpenArtist,
                )
            }
            if (filter != HomeFilter.Music && repository.videos.isNotEmpty()) {
                item { VideoShelf(repository.videos.take(HOME_VIDEOS), videoPositions, onPlayVideo, onVideoOptions, onOpenVideos) }
            }
            if (filter == HomeFilter.Videos && repository.videos.isEmpty() && repository.hasDeviceMedia) {
                item {
                    Text(
                        "No videos found on this phone yet.", style = MaterialTheme.typography.bodyLarge, color = OffstreamColors.TextMuted,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(48.dp),
                    )
                }
            }
            item { Spacer(Modifier.height(LocalShellClearance.current)) }
        }
    }
}

private fun LazyListScope.shelf(title: String, items: List<ShelfItem>, onOpen: (String) -> Unit, onShowAll: (() -> Unit)? = null) {
    if (items.isEmpty()) return
    item(key = title) {
        MediaShelf(
            title, items, onItemClick = { onOpen(it.key) }, modifier = Modifier.padding(top = 28.dp),
            actionLabel = onShowAll?.let { "Show all" }, onAction = onShowAll ?: {},
        )
    }
}

@Composable
private fun QuickPicks(picks: List<MediaCollection>, onOpen: (String) -> Unit, maxRows: Int) = BoxWithConstraints {
    val columns = quickPickColumns(maxWidth.value, LocalDensity.current.fontScale)
    Column(Modifier.padding(horizontal = Spacing.screen), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        picks.chunked(columns).take(maxRows).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { c -> QuickPickTile(c.title, c.color, { onOpen(c.id) }, Modifier.weight(1f).fillMaxHeight(), artworkUri = c.artworkUri) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun VideoShelf(videos: List<Video>, positions: Map<String, Long>, onPlay: (Video) -> Unit, onOptions: (Video) -> Unit, onShowAll: () -> Unit) {
    Column(Modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader("Recent videos", Modifier.padding(horizontal = Spacing.screen), actionLabel = "Show all", onAction = onShowAll)
        LazyRow(contentPadding = PaddingValues(horizontal = Spacing.screen), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(videos, key = { it.id }) { v -> VideoCard(v, { onPlay(v) }, Modifier.width(200.dp), watched = v.watched(positions), onMore = { onOptions(v) }) }
        }
    }
}

/** Shown while the app only has its demo song and video. */
@Composable
private fun NothingFoundCard(hasDemo: Boolean, onRescan: () -> Unit) {
    Column(
        Modifier.padding(horizontal = Spacing.screen).fillMaxWidth().clip(Radii.panel).background(OffstreamColors.Surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(44.dp).clip(Radii.tile).background(OffstreamColors.SurfaceRaised), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Folder, contentDescription = null, tint = OffstreamColors.Accent)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("No songs or videos found on this phone yet.", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            if (hasDemo) Text("Here's a demo of each.", style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted)
        }
        OffstreamButton("Rescan", onRescan, variant = ButtonVariant.Outline)
    }
}

private fun MediaCollection.toShelfItem(repository: MusicRepository) =
    ShelfItem(key = id, title = title, subtitle = repository.subtitleOf(this), color = color, artworkUri = artworkUri)

private fun greeting(hour: Int) = when (hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun HomePreview() = OffstreamTheme {
    HomeScreen(PreviewData.repository, emptyMap(), true, {}, {}, {}, {}, {}, {}, {}, {}, {}, hour = 21)
}
