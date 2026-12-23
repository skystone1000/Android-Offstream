package com.skystone1000.offstream.ui.pip

import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer

/** What the activity does for picture-in-picture. Null in previews. */
interface PipHost {
    /** False on phones that can't show it, such as Android Go devices. */
    val supported: Boolean

    /**
     * [enabled]: leaving the app now should shrink it to a small window. [aspect] is the video's width to height,
     * and [sourceRect] is where the picture is on screen, for a smooth transition.
     */
    fun update(enabled: Boolean, aspect: Pair<Int, Int>, sourceRect: Rect?)

    /** Call before the app opens a system screen, such as the share sheet. Android 8 to 11 can't tell that from leaving. */
    fun beforeOwnScreen()
}

val LocalPipHost = staticCompositionLocalOf<PipHost?> { null }

/** Android rejects windows wider than 2.39:1 or taller than 1:2.39. */
fun pipAspect(width: Int, height: Int): Pair<Int, Int> = when {
    width <= 0 || height <= 0 -> 16 to 9
    width * 100L > height * 239L -> 239 to 100
    height * 100L > width * 239L -> 100 to 239
    else -> width to height
}

/** True while the whole app is a picture-in-picture window. */
@Composable
fun rememberIsInPipMode(): Boolean {
    val activity = LocalActivity.current as? ComponentActivity ?: return false
    var inPip by remember(activity) { mutableStateOf(activity.isInPictureInPictureMode) }
    DisposableEffect(activity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
        activity.addOnPictureInPictureModeChangedListener(listener)
        onDispose { activity.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return inPip
}
