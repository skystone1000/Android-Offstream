package com.skystone1000.offstream.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

/** Spacing scale from the design: 4 / 8 / 12 / 16 / 24 / 32. */
object Spacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp

    /** Horizontal screen margin. */
    val screen = 16.dp
}

/** Radii: 4 for artwork, 6 for cards, 8 for tiles, pill for chips and buttons. */
object Radii {
    val art = RoundedCornerShape(4.dp)
    val card = RoundedCornerShape(6.dp)
    val tile = RoundedCornerShape(8.dp)
    val panel = RoundedCornerShape(12.dp)
    val pill = RoundedCornerShape(percent = 50)
}

private val OffstreamShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Offstream is dark-only, as in the design. */
@Composable
fun OffstreamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OffstreamColorScheme,
        typography = OffstreamTypography,
        shapes = OffstreamShapes,
    ) {
        // Text drawn outside a Surface takes this color (light on the dark background).
        CompositionLocalProvider(LocalContentColor provides OffstreamColors.Text, content = content)
    }
}
