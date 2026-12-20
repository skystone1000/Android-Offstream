package com.example.musify.ui.screens.home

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.MusicRepository
import com.example.musify.data.SampleMusicRepository
import com.example.musify.data.model.CollectionType
import com.example.musify.data.model.MediaCollection
import com.example.musify.ui.components.FilterChipRow
import com.example.musify.ui.components.MediaShelf
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.QuickPickTile
import com.example.musify.ui.components.ShellBottomClearance
import com.example.musify.ui.components.ShelfItem
import com.example.musify.ui.components.TabHeader
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Spacing
import java.time.LocalTime

private val HomeFilters = listOf("All", "Music", "Podcasts")

/** 02 Home: chips, greeting, the quick-pick grid and shelves. */
@Composable
fun HomeScreen(
    repository: MusicRepository,
    onOpenCollection: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenVideos: () -> Unit,
    hour: Int = LocalTime.now().hour,
) {
    var filter by rememberSaveable { mutableStateOf("All") }
    Box(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF2A1A14), MusifyColors.Background.copy(alpha = 0f)))),
        )
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                TabHeader(title = null, onProfile = onOpenProfile) {
                    FilterChipRow(HomeFilters, filter, { filter = it }, Modifier.weight(1f))
                    MusifyIconButton(Icons.Rounded.Videocam, "Videos", onOpenVideos, tint = MusifyColors.Text)
                    MusifyIconButton(Icons.Outlined.Notifications, "What's new", {}, tint = MusifyColors.Text)
                }
            }
            if (filter == "Podcasts") {
                item {
                    Column(Modifier.fillMaxWidth().padding(32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No podcasts yet", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        Text(
                            "Shows you follow will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MusifyColors.TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                return@LazyColumn
            }
            item {
                Text(
                    greeting(hour),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = 8.dp, bottom = 16.dp).semantics { heading() },
                )
            }
            item {
                Column(Modifier.padding(horizontal = Spacing.screen), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repository.quickPicks.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { c -> QuickPickTile(c.title, c.color, { onOpenCollection(c.id) }, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                MediaShelf(
                    "Jump back in",
                    repository.jumpBackIn.map { it.toShelfItem() },
                    onItemClick = { onOpenCollection(it.key) },
                    modifier = Modifier.padding(top = 28.dp),
                    actionLabel = "Show all",
                    onAction = onOpenLibrary,
                )
            }
            item {
                MediaShelf(
                    "Made for you",
                    repository.madeForYou.map { it.toShelfItem() },
                    onItemClick = { onOpenCollection(it.key) },
                    modifier = Modifier.padding(top = 28.dp),
                )
            }
            item {
                MediaShelf(
                    "Popular artists",
                    repository.popularArtists.map { ShelfItem(it.id, it.name, "Artist", it.color, circle = true) },
                    onItemClick = { onOpenArtist(it.key) },
                    modifier = Modifier.padding(top = 28.dp),
                )
            }
            item { Spacer(Modifier.height(ShellBottomClearance)) }
        }
    }
}

internal fun MediaCollection.toShelfItem() = ShelfItem(
    key = id,
    title = title,
    subtitle = if (type == CollectionType.Album) "Album · $owner" else "Playlist · $owner",
    color = color,
)

private fun greeting(hour: Int) = when (hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun HomePreview() = MusifyTheme {
    HomeScreen(SampleMusicRepository(), {}, {}, {}, {}, {}, hour = 21)
}
