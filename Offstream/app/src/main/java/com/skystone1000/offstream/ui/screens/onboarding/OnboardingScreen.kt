package com.skystone1000.offstream.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.media.OnboardingAction
import com.skystone1000.offstream.ui.components.CoverArt
import com.skystone1000.offstream.ui.components.OffstreamButton
import com.skystone1000.offstream.ui.components.OffstreamLogo
import com.skystone1000.offstream.ui.layout.LOW_WINDOW_DP
import com.skystone1000.offstream.ui.layout.isSideBySide
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii

/** 13 Allow access: why Offstream needs the phone's media, and the button that asks for it. */
@Composable
fun OnboardingScreen(action: OnboardingAction, onAllow: () -> Unit, onOpenSettings: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(OffstreamColors.Background)) {
        val sideBySide = isSideBySide(maxWidth.value, maxHeight.value)
        val low = maxHeight.value < LOW_WINDOW_DP
        // Collage of covers and video frames, rotated, bleeding off the top, or filling the left half.
        Box(if (sideBySide) Modifier.fillMaxHeight().fillMaxWidth(0.5f).clipToBounds() else Modifier.fillMaxWidth(), contentAlignment = if (sideBySide) Alignment.Center else Alignment.TopCenter) {
            Column(
                Modifier
                    .wrapContentHeight(unbounded = true)
                    .requiredWidth(if (sideBySide) 1160.dp else 560.dp)
                    .offset(y = if (sideBySide) 0.dp else (-24).dp)
                    .rotate(-12f)
                    .clearAndSetSemantics { },
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                (if (sideBySide) COLLAGE + COLLAGE.asReversed() + COLLAGE else COLLAGE).map { if (sideBySide) it + it else it }.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { tile -> CoverArt(tile.color, Modifier.height(112.dp).aspectRatio(if (tile.wide) 16f / 9f else 1f), shape = Radii.tile) }
                    }
                }
            }
            val shade = arrayOf(0f to OffstreamColors.Background.copy(alpha = 0.25f), 0.92f to OffstreamColors.Background)
            Box(if (sideBySide) Modifier.matchParentSize().background(Brush.horizontalGradient(*shade)) else Modifier.fillMaxWidth().height(500.dp).background(Brush.verticalGradient(*shade)))
        }
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .fillMaxWidth(if (sideBySide) 0.5f else 1f)
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .statusBarsPadding()
                .navigationBarsPadding()
                .sideInsets()
                .padding(start = 24.dp, end = 24.dp, top = if (low) 8.dp else 24.dp, bottom = if (low) 8.dp else 32.dp),
            verticalArrangement = Arrangement.spacedBy(if (low) 8.dp else 16.dp, if (sideBySide) Alignment.CenterVertically else Alignment.Bottom),
        ) {
            OffstreamLogo(size = if (low) 40.dp else 56.dp)
            Text(
                "Your music and videos, all in one place.",
                style = if (low) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() },
            )
            Text(
                when (action) {
                    OnboardingAction.Request -> "Offstream plays the songs and videos stored on this phone. Allow access to get started."
                    OnboardingAction.OpenSettings -> "Access is turned off. In Settings, open Permissions and allow music and videos."
                },
                style = MaterialTheme.typography.bodyLarge, color = OffstreamColors.TextMuted, modifier = Modifier.padding(bottom = 12.dp),
            )
            when (action) {
                OnboardingAction.Request -> OffstreamButton("Allow access", onAllow, Modifier.fillMaxWidth())
                OnboardingAction.OpenSettings -> OffstreamButton("Open settings", onOpenSettings, Modifier.fillMaxWidth())
            }
            Text(
                "Nothing leaves your phone.", style = MaterialTheme.typography.bodySmall, color = OffstreamColors.TextMuted,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private class Tile(val color: Color, val wide: Boolean = false)

private val COLLAGE = with(OffstreamColors) {
    listOf(
        listOf(Tile(Ember), Tile(Cobalt), Tile(Teal, wide = true), Tile(Fern)),
        listOf(Tile(Orchid, wide = true), Tile(Mustard), Tile(Blush), Tile(Indigo)),
        listOf(Tile(Indigo), Tile(Fern, wide = true), Tile(Ember), Tile(Teal)),
    )
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingPreview() = OffstreamTheme { OnboardingScreen(OnboardingAction.Request, {}, {}) }

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingDeniedPreview() = OffstreamTheme { OnboardingScreen(OnboardingAction.OpenSettings, {}, {}) }
