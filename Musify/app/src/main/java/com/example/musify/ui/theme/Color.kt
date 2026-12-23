package com.example.musify.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** The Musify palette, from the design's tokens (Components & tokens artboard). */
object MusifyColors {
    val Background = Color(0xFF0D0D10)
    val Surface = Color(0xFF17171C)
    val SurfaceRaised = Color(0xFF22222A)
    val SurfaceInput = Color(0xFF2C2C35)
    val Divider = Color(0xFF26262E)
    val Outline = Color(0xFF666471)
    val OutlineStrong = Color(0xFF8A8893)
    val Text = Color(0xFFF5F3EF)
    val TextMuted = Color(0xFFA9A7B0)
    val TextSubtle = Color(0xFF8A8893)
    val Accent = Color(0xFFFF7A3D)
    val OnAccent = Color(0xFF1A0B03)

    /** Always together with an icon and a text. */
    val Error = Color(0xFFFF9AA5)

    // Cover and category palette.
    val Ember = Color(0xFFE2543B)
    val Cobalt = Color(0xFF3D6BFF)
    val Teal = Color(0xFF1F9E89)
    val Orchid = Color(0xFFC04BD8)
    val Mustard = Color(0xFFE7B416)
    val Indigo = Color(0xFF2E2A5E)
    val Blush = Color(0xFFFF8FB1)
    val Fern = Color(0xFF6FBF4A)
    val Covers = listOf(Ember, Cobalt, Teal, Orchid, Mustard, Indigo, Blush, Fern)
}

/** A darker shade of an artwork color, for headers, the mini player and the player background. */
fun Color.shade(amount: Float): Color = lerp(this, Color.Black, amount)

/** A lighter tint of an artwork color. */
fun Color.tint(amount: Float): Color = lerp(this, Color.White, amount)

internal val MusifyColorScheme = darkColorScheme(
    primary = MusifyColors.Accent,
    onPrimary = MusifyColors.OnAccent,
    secondary = MusifyColors.Text,
    onSecondary = MusifyColors.Background,
    background = MusifyColors.Background,
    onBackground = MusifyColors.Text,
    surface = MusifyColors.Background,
    onSurface = MusifyColors.Text,
    surfaceVariant = MusifyColors.SurfaceRaised,
    onSurfaceVariant = MusifyColors.TextMuted,
    surfaceContainerLowest = MusifyColors.Background,
    surfaceContainerLow = MusifyColors.Surface,
    surfaceContainer = MusifyColors.Surface,
    surfaceContainerHigh = MusifyColors.SurfaceRaised,
    surfaceContainerHighest = MusifyColors.SurfaceInput,
    outline = MusifyColors.Outline,
    outlineVariant = MusifyColors.Divider,
)
