package com.skystone1000.offstream.ui.screens.video

import com.skystone1000.offstream.settings.BackgroundVideoMode
import java.util.Locale

/** What happens to a playing video when its screen is no longer visible. */
enum class BackgroundAction { None, Pause, AudioOnly }

/** The sound goes on whenever the user asked for the video to go on but there is no window to show it in. */
fun backgroundAction(mode: BackgroundVideoMode, isPlaying: Boolean, inPip: Boolean, pipSupported: Boolean): BackgroundAction = when {
    !isPlaying -> BackgroundAction.None
    mode == BackgroundVideoMode.Pause -> BackgroundAction.Pause
    mode == BackgroundVideoMode.PictureInPicture && inPip && pipSupported -> BackgroundAction.None
    else -> BackgroundAction.AudioOnly
}

/** Leaving the player with Back means being done watching, unless the user wants the sound to go on. */
fun pausesOnBack(mode: BackgroundVideoMode): Boolean = mode != BackgroundVideoMode.PlayAudio

/** The name of an audio or subtitle track: its own label, else its language and channels, else its number. */
fun trackLabel(language: String?, label: String?, channelCount: Int, ordinal: Int): String {
    if (!label.isNullOrBlank()) return label
    val name = language?.takeIf { it.isNotBlank() && it != "und" }?.let { Locale.forLanguageTag(it).displayLanguage }?.ifBlank { null }
    val channels = when (channelCount) {
        2 -> "Stereo"
        6 -> "5.1"
        8 -> "7.1"
        else -> null
    }
    return listOfNotNull(name ?: "Track $ordinal", channels).joinToString(" · ")
}
