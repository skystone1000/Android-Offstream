package com.example.musify.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii

/**
 * Generated cover art: a solid color with a soft disc and a ring, as in the design. Stands in for real
 * artwork until a catalog with images is wired in (then this becomes the placeholder under Coil's image).
 */
@Composable
fun CoverArt(
    color: Color,
    modifier: Modifier = Modifier,
    shape: Shape = Radii.art,
    elevation: Dp = 0.dp,
) {
    Box(
        modifier
            .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape) else Modifier)
            .clip(shape)
            .background(color),
    ) {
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

/** A round initial avatar (profile button, profile header). */
@Composable
fun Avatar(
    initial: String,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    color: Color = MusifyColors.Avatar,
    contentColor: Color = MusifyColors.OnAvatar,
) {
    Box(modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(
            initial,
            color = contentColor,
            textAlign = TextAlign.Center,
            style = if (size >= 64.dp) {
                MaterialTheme.typography.displayLarge.copy(fontSize = (size.value * 0.42f).sp, lineHeight = (size.value * 0.5f).sp)
            } else {
                MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp)
            },
        )
    }
}

@Preview
@Composable
private fun CoverArtPreview() = MusifyTheme {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MusifyColors.Covers.take(4).forEach { CoverArt(it, Modifier.size(56.dp)) }
        CoverArt(MusifyColors.Cobalt, Modifier.size(56.dp), shape = CircleShape)
        Avatar("S")
    }
}
