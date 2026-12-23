package com.skystone1000.offstream.playback

/** What tapping a video does to the queue. Songs and videos share one queue. */
sealed interface VideoQueueAction {
    /** Nothing is queued: the video becomes the queue. */
    data object StartNew : VideoQueueAction

    /** It is already playing: just show it. */
    data object OpenCurrent : VideoQueueAction

    /** Goes in right after the current item and starts. */
    data object InsertNext : VideoQueueAction

    /** It was coming up at [fromIndex]: it moves up instead of appearing twice. */
    data class MoveNext(val fromIndex: Int) : VideoQueueAction
}

fun videoQueueAction(queueIds: List<String>, currentIndex: Int, upNextIndices: List<Int>, videoId: String): VideoQueueAction {
    if (queueIds.isEmpty()) return VideoQueueAction.StartNew
    if (queueIds.getOrNull(currentIndex) == videoId) return VideoQueueAction.OpenCurrent
    val comingUp = upNextIndices.firstOrNull { queueIds.getOrNull(it) == videoId }
    return if (comingUp != null) VideoQueueAction.MoveNext(comingUp) else VideoQueueAction.InsertNext
}
