package com.example.musify

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.musify.ui.theme.MusifyTheme

/** The single activity: edge-to-edge, everything else is Compose (replaces the three old activities). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Musify is dark-only: light status and navigation bar icons on every screen.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            MusifyTheme { MusifyApp((application as MusifyApplication).container) }
        }
    }
}
