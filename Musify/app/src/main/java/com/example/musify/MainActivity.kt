package com.example.musify

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.musify.media.ExternalMedia
import com.example.musify.media.externalMedia
import com.example.musify.ui.pip.LocalPipHost
import com.example.musify.ui.pip.PipHost
import com.example.musify.ui.theme.MusifyTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

/** The single activity: edge-to-edge, everything else is Compose. It is also the picture-in-picture window. */
class MainActivity : ComponentActivity(), PipHost {
    private var pipOnLeave = false

    /** The file another app asked to play, until its player is closed. */
    private val opened = MutableStateFlow<ExternalMedia?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Musify is dark-only: light status and navigation bar icons on every screen.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) opened.value = intent.externalMedia()
        setContent {
            CompositionLocalProvider(LocalPipHost provides this) {
                MusifyTheme { MusifyApp((application as MusifyApplication).container, opened.collectAsStateWithLifecycle().value, onOpenedClosed = { opened.value = null }) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.externalMedia()?.let { opened.value = it }
    }

    override val supported by lazy { packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) }

    override fun update(enabled: Boolean, aspect: Pair<Int, Int>, sourceRect: Rect?) {
        if (!supported) return
        pipOnLeave = enabled
        setPictureInPictureParams(
            PictureInPictureParams.Builder()
                .setAspectRatio(Rational(aspect.first, aspect.second))
                .setSourceRectHint(sourceRect)
                .apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setAutoEnterEnabled(enabled)
                        setSeamlessResizeEnabled(true)
                    }
                }
                .build(),
        )
    }

    /** Android 12 and up enter by themselves (setAutoEnterEnabled). */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (pipOnLeave && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) enterPictureInPictureMode()
    }
}
