package com.example.musify.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.musify.media.rememberArtwork
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii

/** How large to load artwork: [ROW] for lists, cards and tiles, [FULL] for a cover that fills the screen's width. */
object ArtworkSize {
    const val ROW = 384
    const val FULL = 1080
}

/**
 * The cover of a song, album, playlist, folder or video: the artwork behind [artworkUri] when there is one,
 * otherwise a generated cover, a solid color with a soft disc and a ring.
 */
@Composable
fun CoverArt(
    color: Color,
    modifier: Modifier = Modifier,
    shape: Shape = Radii.art,
    elevation: Dp = 0.dp,
    artworkUri: String? = null,
    artworkPx: Int = ArtworkSize.ROW,
) {
    val artwork = rememberArtwork(artworkUri, artworkPx)
    Box(
        modifier
            .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape) else Modifier)
            .clip(shape)
            .background(color),
    ) {
        if (artwork != null) {
            Image(artwork, contentDescription = null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            return@Box
        }
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            // Disc: 64% wide, hanging 14% off the bottom-right corner.
            val discR = w * 0.32f
            drawCircle(Color.White.copy(alpha = 0.2f), radius = discR, center = Offset(w * 1.14f - discR, h * 1.14f - discR))
            // Ring: 30% wide, 14% in from the top-left.
            val ringR = w * 0.15f
            drawCircle(
                Color.White.copy(alpha = 0.35f), radius = ringR - 1.dp.toPx(),
                center = Offset(w * 0.14f + ringR, h * 0.14f + ringR), style = Stroke(2.dp.toPx()),
            )
        }
    }
}

@Preview
@Composable
private fun CoverArtPreview() = MusifyTheme {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MusifyColors.Covers.take(4).forEach { CoverArt(it, Modifier.size(56.dp)) }
        CoverArt(MusifyColors.Cobalt, Modifier.size(56.dp), shape = CircleShape)
    }
}
