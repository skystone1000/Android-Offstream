package com.skystone1000.offstream.playback

import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.media.isExternalId
import com.skystone1000.offstream.userdata.StoredItem
import com.skystone1000.offstream.userdata.StoredSession

sealed interface ErrorAction {
    data object SkipToNext : ErrorAction
    data object Stop : ErrorAction
}

/** A file that can't be played is skipped, but three in a row stop playback instead of racing through the queue. */
object ErrorPolicy {
    fun onError(consecutiveErrors: Int, hasNext: Boolean): ErrorAction =
        if (hasNext && consecutiveErrors < 3) ErrorAction.SkipToNext else ErrorAction.Stop
}

/** Adds up how long the current item was really playing; pauses and seeks don't count. */
class PlayTimeTracker(private val clock: () -> Long) {
    private var playedMs = 0L
    private var playingSince: Long? = null

    fun onPlaying() {
        if (playingSince == null) playingSince = clock()
    }

    fun onPaused() {
        playingSince?.let { playedMs += clock() - it }
        playingSince = null
    }

    /** The time played since the last call. Starts again from zero, and keeps counting if still playing. */
    fun takePlayedMs(): Long {
        val wasPlaying = playingSince != null
        onPaused()
        if (wasPlaying) onPlaying()
        return playedMs.also { playedMs = 0 }
    }
}

/** 30 seconds make a play, or half of a song shorter than a minute. */
fun countsAsPlay(playedMs: Long, durationMs: Long): Boolean =
    playedMs >= if (durationMs > 0) minOf(30_000, durationMs / 2) else 30_000

/** Where to resume a video the queue moved on from. One that played to its end starts over. */
fun positionWhenLeft(positionMs: Long, finished: Boolean): Long = if (finished) 0 else positionMs

sealed interface SleepOption {
    data class Minutes(val value: Int) : SleepOption
    data object EndOfTrack : SleepOption
    data object Off : SleepOption
}

/** The [sleepEndsAt] value that means "when the current item ends". */
const val SLEEP_AT_END_OF_TRACK = -1L

fun sleepEndsAt(nowMs: Long, option: SleepOption): Long? = when (option) {
    is SleepOption.Minutes -> nowMs + option.value * 60_000L
    SleepOption.EndOfTrack -> SLEEP_AT_END_OF_TRACK
    SleepOption.Off -> null
}

/** "24 min left", or null when the timer is off. */
fun sleepLabel(endsAtMs: Long?, nowMs: Long): String? = when (endsAtMs) {
    null -> null
    SLEEP_AT_END_OF_TRACK -> "End of track"
    else -> "${((endsAtMs - nowMs).coerceAtLeast(1) + 59_999) / 60_000} min left"
}

/** The part of a [StoredSession] that can still be played. */
data class RestorableQueue(val items: List<StoredItem>, val index: Int, val positionMs: Long, val shuffleOrder: List<Int>)

/**
 * Drops items that no longer exist, or that another app opened. If the current one is gone, the next survivor in
 * play order takes its place (or the last one before it) and starts from the beginning. Null when nothing is left.
 */
fun StoredSession.toRestorable(exists: (String) -> Boolean): RestorableQueue? {
    if (items.isEmpty()) return null
    val current = index.coerceIn(items.indices)
    val kept = items.map { !isExternalId(it.id) && exists(it.id) }
    if (kept.all { it }) return RestorableQueue(items, current, positionMs, shuffleOrder)
    val survivors = items.filterIndexed { i, _ -> kept[i] }
    if (survivors.isEmpty()) return null
    var next = 0
    val newIndices = kept.map { if (it) next++ else -1 }
    val nextShuffled = shuffleOrder.drop(shuffleOrder.indexOf(current).coerceAtLeast(0)).firstOrNull { kept.getOrElse(it) { false } }
    val newIndex = nextShuffled?.let { newIndices[it] } ?: kept.take(current).count { it }.coerceAtMost(survivors.lastIndex)
    return RestorableQueue(
        survivors, newIndex, if (kept[current]) positionMs else 0, shuffleOrder.mapNotNull { i -> newIndices.getOrNull(i)?.takeIf { it >= 0 } },
    )
}

/** The queue after MediaStore's ids started over: only the songs whose id is still the same song, by title and artist. Null when none is. */
fun StoredSession.afterNewIds(track: (String) -> Track?): StoredSession? {
    val byId = items.associateBy { it.id }
    val kept = toRestorable { id -> track(id)?.let { it.title == byId.getValue(id).title && it.artistNames == byId.getValue(id).artist } == true } ?: return null
    // An album's or artist's id may be another one's now. A folder's or playlist's isn't.
    val context = contextId?.takeUnless { it.startsWith("al") || it.startsWith("ar") }
    return copy(items = kept.items, index = kept.index, positionMs = kept.positionMs, shuffleOrder = kept.shuffleOrder, contextId = context)
}

/** The queue from its first item if the last one had played to its end: nothing would be left to play. */
fun RestorableQueue.startingOverIfFinished(durationMs: (String) -> Long): RestorableQueue {
    val order = shuffleOrder.ifEmpty { items.indices.toList() }
    val duration = durationMs(items[index].id)
    val finished = index == order.last() && duration > 0 && positionMs >= duration - 1_000
    return if (finished) copy(index = order.first(), positionMs = 0) else this
}
