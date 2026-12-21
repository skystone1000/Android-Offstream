package com.example.musify.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.media.OnboardingAction
import com.example.musify.ui.components.CoverArt
import com.example.musify.ui.components.MusifyButton
import com.example.musify.ui.components.MusifyLogo
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii

/** 13 Allow access: why Musify needs the phone's media, and the button that asks for it. */
@Composable
fun OnboardingScreen(action: OnboardingAction, onAllow: () -> Unit, onOpenSettings: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        // Collage of covers and video frames, rotated, bleeding off the top.
        Column(
            Modifier
                .requiredWidth(560.dp)
                .align(Alignment.TopCenter)
                .offset(y = (-24).dp)
                .rotate(-12f)
                .clearAndSetSemantics { },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            COLLAGE.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { tile -> CoverArt(tile.color, Modifier.height(112.dp).aspectRatio(if (tile.wide) 16f / 9f else 1f), shape = Radii.tile) }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(500.dp)
                .background(Brush.verticalGradient(0f to MusifyColors.Background.copy(alpha = 0.25f), 0.92f to MusifyColors.Background)),
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom),
        ) {
            MusifyLogo(size = 56.dp)
            Text(
                "Your music and videos, all in one place.",
                style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() },
            )
            Text(
                when (action) {
                    OnboardingAction.Request -> "Musify plays the songs and videos stored on this phone. Allow access to get started."
                    OnboardingAction.OpenSettings -> "Access is turned off. In Settings, open Permissions and allow music and videos."
                },
                style = MaterialTheme.typography.bodyLarge, color = MusifyColors.TextMuted, modifier = Modifier.padding(bottom = 12.dp),
            )
            when (action) {
                OnboardingAction.Request -> MusifyButton("Allow access", onAllow, Modifier.fillMaxWidth())
                OnboardingAction.OpenSettings -> MusifyButton("Open settings", onOpenSettings, Modifier.fillMaxWidth())
            }
            Text(
                "Nothing leaves your phone.", style = MaterialTheme.typography.bodySmall, color = MusifyColors.TextMuted,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private class Tile(val color: Color, val wide: Boolean = false)

private val COLLAGE = with(MusifyColors) {
    listOf(
        listOf(Tile(Ember), Tile(Cobalt), Tile(Teal, wide = true), Tile(Fern)),
        listOf(Tile(Orchid, wide = true), Tile(Mustard), Tile(Blush), Tile(Indigo)),
        listOf(Tile(Indigo), Tile(Fern, wide = true), Tile(Ember), Tile(Teal)),
    )
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingPreview() = MusifyTheme { OnboardingScreen(OnboardingAction.Request, {}, {}) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingDeniedPreview() = MusifyTheme { OnboardingScreen(OnboardingAction.OpenSettings, {}, {}) }
