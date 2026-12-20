package com.example.musify.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii
import com.example.musify.ui.theme.Spacing

/** SectionHeader: a shelf title with an optional "Show all". */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    large: Boolean = true,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (actionLabel != null) {
            Text(
                actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MusifyColors.TextMuted,
                modifier = Modifier
                    .clip(Radii.pill)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
            )
        }
    }
}

/** QuickPickTile: the compact art + title tile of Home's 2-column grid. */
@Composable
fun QuickPickTile(title: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, modifier = modifier.height(56.dp), shape = Radii.card, color = MusifyColors.SurfaceRaised) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CoverArt(color, Modifier.size(56.dp), shape = RectangleShape)
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
}

/** MediaCard: square (album, playlist) or round (artist) art with a title and a subtitle. */
@Composable
fun MediaCard(
    title: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
    size: Dp = 140.dp,
) {
    Column(
        modifier
            .width(size)
            .clip(Radii.card)
            .clickable(onClick = onClick, role = Role.Button),
        horizontalAlignment = if (circle) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        CoverArt(color, Modifier.size(size), shape = if (circle) CircleShape else Radii.card)
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (circle) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MusifyColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (circle) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
        )
    }
}

data class ShelfItem(val key: String, val title: String, val subtitle: String, val color: Color, val circle: Boolean = false)

/** MediaShelf: a titled horizontal row of [MediaCard]s. */
@Composable
fun MediaShelf(
    title: String,
    items: List<ShelfItem>,
    onItemClick: (ShelfItem) -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader(title, Modifier.padding(horizontal = Spacing.screen), actionLabel = actionLabel, onAction = onAction)
        LazyRow(contentPadding = PaddingValues(horizontal = Spacing.screen), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(items, key = { it.key }) { item ->
                MediaCard(item.title, item.subtitle, item.color, { onItemClick(item) }, circle = item.circle)
            }
        }
    }
}

/** CategoryTile: a colored Search tile with tilted art in the corner. */
@Composable
fun CategoryTile(
    title: String,
    color: Color,
    artColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 96.dp,
    darkText: Boolean = false,
) {
    Surface(onClick = onClick, modifier = modifier.height(height), shape = Radii.tile, color = color) {
        Box(Modifier.fillMaxWidth()) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (darkText) Color(0xFF1A1405) else Color.White,
                modifier = Modifier.padding(12.dp),
            )
            val art = height * 0.7f
            CoverArt(
                artColor,
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 14.dp, y = 8.dp)
                    .size(art)
                    .rotate(25f),
                elevation = 6.dp,
            )
        }
    }
}

/** The small "E" badge for explicit tracks. */
@Composable
fun ExplicitBadge(modifier: Modifier = Modifier) {
    Text(
        "E",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 12.sp),
        color = MusifyColors.Background,
        modifier = modifier
            .background(MusifyColors.TextMuted, RoundedCornerShape(2.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp)
            .semantics { contentDescription = "Explicit" },
    )
}

@Preview
@Composable
private fun CardsPreview() = MusifyTheme {
    Surface(color = MusifyColors.Background) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader("Jump back in", actionLabel = "Show all")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickPickTile("Liked Songs", MusifyColors.Cobalt, {}, Modifier.weight(1f))
                QuickPickTile("Focus Flow", MusifyColors.Teal, {}, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                MediaCard("Neon Tides", "Album", MusifyColors.Ember, {}, size = 120.dp)
                MediaCard("Marigold Static", "Artist", MusifyColors.Mustard, {}, circle = true, size = 120.dp)
            }
            CategoryTile("New releases", Color(0xFF9C3BB0), MusifyColors.Fern, {}, Modifier.width(170.dp))
        }
    }
}
