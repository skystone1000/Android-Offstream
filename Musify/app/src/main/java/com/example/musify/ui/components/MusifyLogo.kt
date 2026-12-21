package com.example.musify.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.musify.ui.theme.MusifyColors

/** The Musify mark: a tangerine disc with three level bars (40-unit grid, as in the design). */
@Composable
fun MusifyLogo(modifier: Modifier = Modifier, size: Dp = 40.dp, contentDescription: String? = "Musify") {
    Canvas(
        modifier
            .size(size)
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier),
    ) {
        val u = this.size.width / 40f
        drawCircle(MusifyColors.Accent)
        fun bar(x: Float, y: Float, h: Float) = drawRoundRect(
            MusifyColors.OnAccent, topLeft = Offset(x * u, y * u), size = Size(4 * u, h * u), cornerRadius = CornerRadius(2 * u),
        )
        bar(11f, 16f, 10f)
        bar(18f, 10f, 20f)
        bar(25f, 14f, 13f)
    }
}
