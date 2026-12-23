package com.skystone1000.offstream.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What decides whether two items fade into each other. */
data class FadeItem(val id: String, val isVideo: Boolean, val albumId: String, val trackNumber: Int?, val durationMs: Long, val discNumber: Int = 1)

/**
 * How long [current] fades into [next], or 0 when they don't. Songs that follow each other on an album play on as
 * they were recorded, and a fade never takes more than half of either song.
 */
fun fadeMs(seconds: Int, current: FadeItem, next: FadeItem): Long = when {
    current.isVideo || next.isVideo || current.id == next.id || next.follows(current) -> 0
    else -> minOf(seconds * 1_000L, current.durationMs / 2, next.durationMs / 2).coerceAtLeast(0)
}

private fun FadeItem.follows(other: FadeItem): Boolean {
    if (albumId.isEmpty() || albumId != other.albumId || trackNumber == null || other.trackNumber == null) return false
    return if (discNumber == other.discNumber) trackNumber == other.trackNumber + 1 else discNumber == other.discNumber + 1 && trackNumber == 1
}

/** How loud the old and the new song are at [progress] of a fade (0 to 1). Together they keep the same loudness. */
fun fadeGains(progress: Float): Pair<Float, Float> {
    val angle = progress.coerceIn(0f, 1f) * PI / 2
    return cos(angle).toFloat() to sin(angle).toFloat()
}
