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
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.musify.media.OpenRequest
import com.example.musify.media.externalMedia
import com.example.musify.media.searchToPlay
import com.example.musify.player.PlayerViewModel
import com.example.musify.ui.pip.LocalPipHost
import com.example.musify.ui.pip.PipHost
import com.example.musify.ui.theme.MusifyTheme
import kotlinx.coroutines.flow.MutableStateFlow

/** The single activity: edge-to-edge, everything else is Compose. It is also the picture-in-picture window. */
class MainActivity : ComponentActivity(), PipHost {
    /** The same one the screens use. */
    private val player: PlayerViewModel by viewModels()
    private var pipOnLeave = false
    private var openingOwnScreen = false

    /** The file another app asked to play, until its player is closed. */
    private val opened = MutableStateFlow<OpenRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Musify is dark-only: light status and navigation bar icons on every screen.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent {
            CompositionLocalProvider(LocalPipHost provides this) {
                MusifyTheme { MusifyApp((application as MusifyApplication).container, opened.collectAsStateWithLifecycle().value, onOpenedClosed = { opened.value = null }) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        intent.externalMedia()?.let { opened.value = OpenRequest(it) }
        intent.searchToPlay()?.let(player::playFromSearch)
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

    override fun beforeOwnScreen() { openingOwnScreen = true }

    override fun onResume() {
        super.onResume()
        openingOwnScreen = false
    }

    /** Android 12 and up enter by themselves (setAutoEnterEnabled). */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (openingOwnScreen) return
        if (pipOnLeave && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) enterPictureInPictureMode()
    }
}
