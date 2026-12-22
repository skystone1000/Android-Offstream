package com.example.musify.playback

import kotlin.math.pow

private const val QUIETEST_DB = -24f

/**
 * Everything that decides how loud the player is. Leveling only ever makes loud songs quieter, so nothing
 * distorts. It never reaches 0: that means muted to the rest of the app.
 */
data class VolumeControl(
    val muted: Boolean = false,
    /** The "Level the volume" setting. */
    val level: Boolean = false,
    /** What the current song's tags ask for, or null when they say nothing. */
    val gainDb: Float? = null,
) {
    val volume: Float
        get() = when {
            muted -> 0f
            level && gainDb != null -> 10f.pow(gainDb.coerceIn(QUIETEST_DB, 0f) / 20f)
            else -> 1f
        }

    /** When the next item starts. Mute belongs to the video that is watched, so a song after it is always heard. */
    fun onItem(isVideo: Boolean) = copy(muted = muted && isVideo)
}
