package com.example.musify.ui.screens.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.ui.components.ButtonVariant
import com.example.musify.ui.components.CoverArt
import com.example.musify.ui.components.MusifyButton
import com.example.musify.ui.components.MusifyLogo
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii

/** 01 Welcome: a tilted collage of covers fading into the sign-up actions. */
@Composable
fun WelcomeScreen(onSignUp: () -> Unit, onContinueWithPhone: () -> Unit, onLogIn: () -> Unit) {
    Box(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        // Collage: 4×4 covers, rotated −12°, bleeding off the top.
        Column(
            Modifier
                .requiredWidth(520.dp)
                .align(Alignment.TopCenter)
                .offset(y = (-40).dp)
                .rotate(-12f)
                .clearAndSetSemantics { },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val palette = MusifyColors.Covers
            repeat(4) { row ->
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(4) { col ->
                        CoverArt(palette[(row * 3 + col * 5) % palette.size], Modifier.weight(1f).aspectRatio(1f), shape = Radii.tile)
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(560.dp)
                .background(Brush.verticalGradient(0.35f to MusifyColors.Background.copy(alpha = 0f), 0.82f to MusifyColors.Background)),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 28.dp, end = 28.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                MusifyLogo(size = 56.dp)
                Text(
                    "Every song.\nEvery mood.\nFree on Musify.",
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MusifyButton("Sign up free", onSignUp, Modifier.fillMaxWidth())
                MusifyButton("Continue with phone number", onContinueWithPhone, Modifier.fillMaxWidth(), variant = ButtonVariant.Outline, leadingIcon = Icons.Rounded.PhoneAndroid)
                MusifyButton("Log in", onLogIn, Modifier.fillMaxWidth(), variant = ButtonVariant.Text)
            }
            Text(
                "By continuing you agree to the Terms of Use and Privacy Policy.",
                style = MaterialTheme.typography.bodySmall,
                color = MusifyColors.TextMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun WelcomePreview() = MusifyTheme { WelcomeScreen({}, {}, {}) }
