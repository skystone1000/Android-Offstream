package com.skystone1000.offstream.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii
import com.skystone1000.offstream.ui.theme.shade

/** EqualizerBars: three bars that bounce while [animate] (the "now playing" mark). */
@Composable
fun EqualizerBars(
    modifier: Modifier = Modifier,
    color: Color = OffstreamColors.Accent,
    animate: Boolean = true,
    height: Dp = 12.dp,
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val bars = listOf(420, 560, 360).mapIndexed { i, ms ->
        val v by transition.animateFloat(
            initialValue = if (animate) 0.3f else STILL[i],
            targetValue = if (animate) 1f else STILL[i],
            animationSpec = infiniteRepeatable(tween(ms), RepeatMode.Reverse),
            label = "bar$i",
        )
        v
    }
    Canvas(
        modifier
            .width(height)
            .height(height)
            .semantics { contentDescription = if (animate) "Now playing" else "Paused" },
    ) {
        val barW = size.width / 4f
        val gap = (size.width - barW * 3) / 2f
        bars.forEachIndexed { i, f ->
            val h = size.height * f
            drawRoundRect(color, Offset(i * (barW + gap), size.height - h), Size(barW, h), CornerRadius(1.dp.toPx()))
        }
    }
}

private val STILL = listOf(1f, 0.58f, 0.83f)

/**
 * TrackRow: art (or a number), title with the playing mark, artist line, and a more button when [onMore] is
 * given. A video gets a wide thumbnail and a camera badge. The playing track's title is accent-colored.
 */
@Composable
fun TrackRow(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = track.artistNames,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    number: Int? = null,
    showArt: Boolean = true,
    artSize: Dp = 48.dp,
    trailing: (@Composable () -> Unit)? = null,
    onMore: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = Role.Button)
            .heightIn(min = artSize + 12.dp)
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (number != null) {
            Text(
                "$number",
                style = MaterialTheme.typography.bodyLarge,
                color = OffstreamColors.TextMuted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.widthIn(min = 18.dp),
            )
        }
        if (showArt) {
            CoverArt(
                track.color,
                if (track.isVideo) Modifier.width(80.dp).aspectRatio(16f / 9f) else Modifier.size(artSize),
                artworkUri = track.artworkUri,
            )
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isCurrent) EqualizerBars(animate = isPlaying)
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrent) OffstreamColors.Accent else OffstreamColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                Modifier.padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (track.isVideo) Icon(Icons.Rounded.Videocam, "Video", tint = OffstreamColors.TextMuted, modifier = Modifier.size(14.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null || onMore != null) {
            Row {
                if (onMore != null) OffstreamIconButton(Icons.Rounded.MoreHoriz, "More options for ${track.title}", onMore)
                trailing?.invoke()
            }
        }
    }
}

/** LibraryRow: square (playlist, album, folder) or round (artist) art, title, a saved mark and a type line. */
@Composable
fun LibraryRow(
    title: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
    pinned: Boolean = false,
    highlighted: Boolean = false,
    isPlaying: Boolean = false,
    artworkUri: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = Role.Button)
            .semantics { if (highlighted) stateDescription = if (isPlaying) "Now playing" else "Paused" }
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverArt(color, Modifier.size(60.dp), shape = if (circle) CircleShape else Radii.art, artworkUri = artworkUri)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (highlighted) OffstreamColors.Accent else OffstreamColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (pinned) Icon(Icons.Rounded.PushPin, "Saved", tint = OffstreamColors.Accent, modifier = Modifier.size(14.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
    }
}

/** FolderRow: a folder icon on the folder's color, its name, and its path and contents. */
@Composable
fun FolderRow(title: String, subtitle: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = Role.Button)
            .heightIn(min = 68.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(56.dp).clip(Radii.card).background(color.shade(0.35f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle, style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = OffstreamColors.TextSubtle, modifier = Modifier.size(20.dp))
    }
}

@Preview
@Composable
private fun RowsPreview() = OffstreamTheme {
    Surface(color = OffstreamColors.Background) {
        Column {
            val t = Track("t", "Neon Tides", listOf("a"), "Halcyon Drive", "c", OffstreamColors.Ember, 227_000)
            TrackRow(t, {}, isCurrent = true, isPlaying = false)
            TrackRow(t.copy(title = "Harbour lights", isVideo = true, color = OffstreamColors.Orchid), {}, onMore = {})
            TrackRow(t, {}, number = 1, artSize = 44.dp, subtitle = "48,201,577")
            LibraryRow("Liked", "Playlist · 6 songs", OffstreamColors.Cobalt, {}, pinned = true)
            LibraryRow("Halcyon Drive", "Artist", OffstreamColors.Cobalt, {}, circle = true)
            FolderRow("Road", "Music/Road · 18 songs", OffstreamColors.Cobalt, {})
        }
    }
}
