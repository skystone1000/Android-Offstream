package com.skystone1000.offstream.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoQueueActionTest {
    @Test fun emptyQueue_startsNew() = assertEquals(VideoQueueAction.StartNew, videoQueueAction(emptyList(), -1, emptyList(), "v1"))

    @Test fun currentVideo_opensIt() = assertEquals(VideoQueueAction.OpenCurrent, videoQueueAction(listOf("t1", "v1"), 1, emptyList(), "v1"))

    @Test fun videoComingUp_movesNext() = assertEquals(VideoQueueAction.MoveNext(3), videoQueueAction(listOf("t1", "t2", "t3", "v1"), 0, listOf(1, 2, 3), "v1"))

    @Test fun videoComingUp_inShuffledOrder_movesNext() =
        assertEquals(VideoQueueAction.MoveNext(0), videoQueueAction(listOf("v1", "t2", "t3"), 2, listOf(1, 0), "v1"))

    @Test fun videoAlreadyPlayed_insertsAgain() = assertEquals(VideoQueueAction.InsertNext, videoQueueAction(listOf("v1", "t1", "t2"), 1, listOf(2), "v1"))

    @Test fun otherwise_insertsNext() = assertEquals(VideoQueueAction.InsertNext, videoQueueAction(listOf("t1", "t2"), 0, listOf(1), "v1"))
}
