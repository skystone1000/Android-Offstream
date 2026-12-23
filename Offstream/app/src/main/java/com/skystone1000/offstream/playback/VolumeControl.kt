package com.skystone1000.offstream.playback

import kotlin.math.pow

private const val QUIETEST_DB = -24f

/** The player's volume. Leveling isn't part of it: [CrossfadeSink] does that, song by song. */
data class VolumeControl(val muted: Boolean = false) {
    val volume: Float get() = if (muted) 0f else 1f

    /** When the next item starts. Mute belongs to the video that is watched, so a song after it is always heard. */
    fun onItem(isVideo: Boolean) = copy(muted = muted && isVideo)
}

/** How much quieter a song plays, by what its tags ask for. Never louder, so nothing distorts. */
fun levelGain(gainDb: Float?): Float = if (gainDb == null) 1f else 10f.pow(gainDb.coerceIn(QUIETEST_DB, 0f) / 20f)
