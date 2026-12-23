package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii
import com.skystone1000.offstream.ui.theme.Spacing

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
                color = OffstreamColors.TextMuted,
                modifier = Modifier
                    .clip(Radii.pill)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
            )
        }
    }
}

/**
 * What TalkBack reads for a whole card, in this order. It leaves out text that is covered, and a card's text can be
 * behind the mini player while its picture still shows. Goes after `clickable`, or it clears that too.
 */
internal fun Modifier.readAs(vararg parts: String) = clearAndSetSemantics { text = AnnotatedString(parts.filter { it.isNotEmpty() }.joinToString(", ")) }

/** QuickPickTile: the compact art + title tile of Home's grid. Its row sets the height, so that the art fills it with large text. */
@Composable
fun QuickPickTile(title: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier, artworkUri: String? = null) {
    Surface(onClick = onClick, modifier = modifier.heightIn(min = 56.dp).semantics { role = Role.Button }, shape = Radii.card, color = OffstreamColors.SurfaceRaised, contentColor = OffstreamColors.Text) {
        Row(Modifier.readAs(title), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CoverArt(color, Modifier.width(56.dp).fillMaxHeight(), shape = RectangleShape, artworkUri = artworkUri)
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp, top = 6.dp, bottom = 6.dp),
            )
        }
    }
}

/** MediaCard: square (album, playlist) or round (artist) art with a title and a subtitle. Without a [size] it fills its cell. */
@Composable
fun MediaCard(
    title: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
    size: Dp? = 140.dp,
    artworkUri: String? = null,
) {
    Column(
        modifier
            .then(if (size == null) Modifier.fillMaxWidth() else Modifier.width(size))
            .clip(Radii.card)
            .clickable(onClick = onClick, role = Role.Button)
            .readAs(title, subtitle),
        horizontalAlignment = if (circle) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        CoverArt(color, Modifier.fillMaxWidth().aspectRatio(1f), shape = if (circle) CircleShape else Radii.card, artworkUri = artworkUri)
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
            color = OffstreamColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (circle) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
        )
    }
}

data class ShelfItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val color: Color,
    val circle: Boolean = false,
    val artworkUri: String? = null,
)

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
                MediaCard(item.title, item.subtitle, item.color, { onItemClick(item) }, circle = item.circle, artworkUri = item.artworkUri)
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
    Surface(onClick = onClick, modifier = modifier.heightIn(min = height).semantics { role = Role.Button }, shape = Radii.tile, color = color) {
        Box(Modifier.fillMaxWidth().readAs(title)) {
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

@Preview
@Composable
private fun CardsPreview() = OffstreamTheme {
    Surface(color = OffstreamColors.Background) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader("Jump back in", actionLabel = "Show all")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickPickTile("Liked", OffstreamColors.Cobalt, {}, Modifier.weight(1f).height(56.dp))
                QuickPickTile("Focus Flow", OffstreamColors.Teal, {}, Modifier.weight(1f).height(56.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                MediaCard("Neon Tides", "Album", OffstreamColors.Ember, {}, size = 120.dp)
                MediaCard("Marigold Static", "Artist", OffstreamColors.Mustard, {}, circle = true, size = 120.dp)
            }
            CategoryTile("New releases", Color(0xFF9C3BB0), OffstreamColors.Fern, {}, Modifier.width(170.dp))
        }
    }
}
