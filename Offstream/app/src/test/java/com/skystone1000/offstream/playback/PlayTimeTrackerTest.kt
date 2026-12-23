package com.skystone1000.offstream.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayTimeTrackerTest {
    private var now = 0L
    private val tracker = PlayTimeTracker { now }

    @Test fun accumulatesOnlyWhilePlaying() {
        tracker.onPlaying(); now = 10_000
        tracker.onPaused(); now = 60_000
        tracker.onPlaying(); now = 65_000
        assertEquals(15_000, tracker.takePlayedMs())
    }

    @Test fun take_startsTheNextItemFromZero_andKeepsCountingWhilePlaying() {
        tracker.onPlaying(); now = 10_000
        assertEquals(10_000, tracker.takePlayedMs()); now = 14_000
        assertEquals(4_000, tracker.takePlayedMs())
    }

    @Test fun repeatedCallbacks_dontCountTwice() {
        tracker.onPlaying(); now = 5_000
        tracker.onPlaying(); now = 8_000
        tracker.onPaused(); tracker.onPaused()
        assertEquals(8_000, tracker.takePlayedMs())
    }

    @Test fun countsAsPlay_shortTrack_halfIsEnough() {
        assertTrue(countsAsPlay(playedMs = 20_000, durationMs = 40_000))
        assertFalse(countsAsPlay(19_000, 40_000))
    }

    @Test fun countsAsPlay_longTrack_30s() {
        assertTrue(countsAsPlay(30_000, 300_000))
        assertFalse(countsAsPlay(29_000, 300_000))
    }

    @Test fun countsAsPlay_unknownDuration_needs30s() {
        assertFalse(countsAsPlay(100, 0))
        assertTrue(countsAsPlay(30_000, 0))
    }

    @Test fun videoThatPlayedToItsEnd_startsOver() = assertEquals(0, positionWhenLeft(248_000, finished = true))

    @Test fun videoThatWasSkipped_resumesThere() = assertEquals(48_000, positionWhenLeft(48_000, finished = false))
}
