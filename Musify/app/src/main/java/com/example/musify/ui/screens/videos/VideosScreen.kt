package com.example.musify.ui.screens.videos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.PreviewData
import com.example.musify.data.model.Video
import com.example.musify.data.model.watched
import com.example.musify.data.model.folderName
import com.example.musify.media.MediaAccess
import com.example.musify.ui.components.Banner
import com.example.musify.ui.components.FilterChipRow
import com.example.musify.ui.components.GridToggle
import com.example.musify.ui.components.ShellBottomClearance
import com.example.musify.ui.components.SortBar
import com.example.musify.ui.components.TabHeader
import com.example.musify.ui.components.VideoCard
import com.example.musify.ui.components.VideoRow
import com.example.musify.ui.components.next
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Spacing
import kotlinx.coroutines.flow.map

private enum class VideoSort(val label: String) { DateAdded("Date added"), Name("Name"), Duration("Duration"), Size("Size") }

/** 12 Videos: every video on the phone by folder, as a grid or a list, with how far each was watched. */
@Composable
fun VideosScreen(
    videos: List<Video>,
    positions: Map<String, Long>,
    access: MediaAccess,
    onPlay: (Video) -> Unit,
    onManageAccess: () -> Unit,
    onVideoOptions: (Video) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(VideoSort.DateAdded) }
    var grid by rememberSaveable { mutableStateOf(true) }
    val folders = remember(videos) { videos.map { it.folder }.distinct().sortedBy { folderName(it).lowercase() } }
    val folder = picked.takeIf { it in folders } // The folder can go away with a rescan.
    val shown = remember(videos, folder, sort) {
        val inFolder = if (folder == null) videos else videos.filter { it.folder == folder }
        when (sort) {
            VideoSort.DateAdded -> inFolder // Newest first already.
            VideoSort.Name -> inFolder.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            VideoSort.Duration -> inFolder.sortedByDescending { it.durationMs }
            VideoSort.Size -> inFolder.sortedByDescending { it.sizeBytes }
        }
    }

    Column(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        TabHeader("Videos", onOpenSettings)
        if (folders.size > 1) {
            FilterChipRow(
                listOf<String?>(null) + folders, folder, { picked = it },
                contentPadding = PaddingValues(horizontal = Spacing.screen), label = { if (it == null) "All" else folderName(it) },
            )
        }
        when (access) {
            MediaAccess.PartialVideo -> AccessBanner("You've given access to some videos only.", "Manage", onManageAccess)
            MediaAccess.AudioOnly -> AccessBanner("Musify can't see your videos yet.", "Allow", onManageAccess)
            else -> Unit
        }
        if (shown.isNotEmpty()) SortBar(sort.label, { sort = sort.next() }) { GridToggle(grid) { grid = !grid } }
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (grid) 2 else 1),
            modifier = Modifier.fillMaxSize(),
            contentPadding = if (grid) PaddingValues(horizontal = Spacing.screen) else PaddingValues(0.dp),
            horizontalArrangement = Arrangement.spacedBy(if (grid) 14.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(if (grid) 14.dp else 0.dp),
        ) {
            if (shown.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "No videos found on this phone yet.", style = MaterialTheme.typography.bodyLarge, color = MusifyColors.TextMuted,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(48.dp),
                    )
                }
            }
            items(shown, key = { it.id }) { v ->
                val watched = v.watched(positions)
                if (grid) VideoCard(v, { onPlay(v) }, watched = watched, onMore = { onVideoOptions(v) })
                else VideoRow(v, { onPlay(v) }, watched = watched, onMore = { onVideoOptions(v) })
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(ShellBottomClearance)) }
        }
    }
}

@Composable
private fun AccessBanner(text: String, action: String, onAction: () -> Unit) =
    Banner(text, action, onAction, Modifier.padding(horizontal = Spacing.screen, vertical = 8.dp))

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun VideosPreview() = MusifyTheme {
    val videos = PreviewData.repository.videos
    VideosScreen(videos, mapOf(videos[0].id to videos[0].durationMs / 3), MediaAccess.PartialVideo, {}, {}, {}, {})
}
