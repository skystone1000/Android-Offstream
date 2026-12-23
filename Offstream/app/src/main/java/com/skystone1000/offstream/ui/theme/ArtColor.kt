package com.skystone1000.offstream.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** One of the main colors of a cover: how many pixels have it, and whether it's a real color rather than a grey. */
data class ArtSwatch(val color: Color, val population: Int, val vibrant: Boolean)

/** The color that stands for a cover: its most common vibrant one, or simply its most common one. */
fun pickArtColor(swatches: List<ArtSwatch>): Color? =
    (swatches.filter { it.vibrant }.ifEmpty { swatches }).maxByOrNull { it.population }?.color

/** WCAG contrast, from 1 (the same) to 21 (black on white). */
fun contrast(a: Color, b: Color): Float {
    val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
    return (light + 0.05f) / (dark + 0.05f)
}

/** Lyrics that are still to come, on a [readableBackdrop]. */
val UpcomingLyrics = OffstreamColors.Text.copy(alpha = 0.6f)

private const val BACKDROP_CONTRAST = 7f

/** [color] made just dark enough to read text on. Its hue and saturation stay, so it still belongs to the cover. */
fun readableBackdrop(color: Color): Color {
    fun darkened(amount: Float) = Color(color.red * amount, color.green * amount, color.blue * amount)
    if (contrast(OffstreamColors.Text, color) >= BACKDROP_CONTRAST) return color
    var low = 0f
    var high = 1f
    repeat(12) {
        val middle = (low + high) / 2
        if (contrast(OffstreamColors.Text, darkened(middle)) >= BACKDROP_CONTRAST) low = middle else high = middle
    }
    return darkened(low)
}
