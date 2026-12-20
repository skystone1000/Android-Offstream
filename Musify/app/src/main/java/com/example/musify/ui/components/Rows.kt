package com.example.musify.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.musify.data.model.Track
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii

/** EqualizerBars: three bars that bounce while [animate] (the "now playing" mark). */
@Composable
fun EqualizerBars(
    modifier: Modifier = Modifier,
    color: Color = MusifyColors.Accent,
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
            .semantics { contentDescription = "Now playing" },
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
 * TrackRow: art (or a number), title with the playing mark, explicit badge and artist line, and a more
 * button. The playing track's title is accent-colored.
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
    onMore: (() -> Unit)? = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = Role.Button)
            .height(artSize + 12.dp)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (number != null) {
            Text(
                "$number",
                style = MaterialTheme.typography.bodyLarge,
                color = MusifyColors.TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(18.dp),
            )
        }
        if (showArt) CoverArt(track.color, Modifier.size(artSize))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isCurrent) EqualizerBars(animate = isPlaying)
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrent) MusifyColors.Accent else MusifyColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                Modifier.padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (track.explicit) ExplicitBadge()
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MusifyColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        when {
            trailing != null -> trailing()
            onMore != null -> MusifyIconButton(Icons.Rounded.MoreHoriz, "More options for ${track.title}", onMore)
        }
    }
}

/** LibraryRow: square (playlist, album) or round (artist) art, title, pinned/downloaded marks and a type line. */
@Composable
fun LibraryRow(
    title: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
    pinned: Boolean = false,
    downloaded: Boolean = false,
    highlighted: Boolean = false,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = Role.Button)
            .height(72.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverArt(color, Modifier.size(60.dp), shape = if (circle) CircleShape else Radii.art)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                color = if (highlighted) MusifyColors.Accent else MusifyColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (pinned) Icon(Icons.Rounded.PushPin, "Pinned", tint = MusifyColors.Accent, modifier = Modifier.size(14.dp))
                if (downloaded) Icon(Icons.Rounded.CheckCircle, "Downloaded", tint = MusifyColors.Accent, modifier = Modifier.size(14.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MusifyColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Preview
@Composable
private fun RowsPreview() = MusifyTheme {
    Surface(color = MusifyColors.Background) {
        Column {
            val t = Track("t", "Neon Tides", listOf("a"), "Halcyon Drive", "c", MusifyColors.Ember, 227_000)
            TrackRow(t, {}, isCurrent = true, isPlaying = false)
            TrackRow(t.copy(title = "Tail Lights", explicit = true, color = MusifyColors.Orchid), {})
            TrackRow(t, {}, number = 1, artSize = 44.dp, subtitle = "48,201,577")
            LibraryRow("Liked Songs", "Playlist · 6 songs", MusifyColors.Cobalt, {}, pinned = true, downloaded = true)
            LibraryRow("Halcyon Drive", "Artist", MusifyColors.Cobalt, {}, circle = true)
        }
    }
}
