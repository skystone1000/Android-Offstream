package com.skystone1000.offstream.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepTimerTest {
    @Test fun minutes_addsToNow() = assertEquals(1_000L + 15 * 60_000, sleepEndsAt(nowMs = 1_000, SleepOption.Minutes(15)))
    @Test fun off_isNull() = assertNull(sleepEndsAt(1_000, SleepOption.Off))
    @Test fun endOfTrack_isMarker() = assertEquals(SLEEP_AT_END_OF_TRACK, sleepEndsAt(1_000, SleepOption.EndOfTrack))

    @Test fun label_roundsUpToWholeMinutes() {
        assertEquals("24 min left", sleepLabel(endsAtMs = 24 * 60_000L, nowMs = 0))
        assertEquals("1 min left", sleepLabel(20_000, 0))
        assertEquals("End of track", sleepLabel(SLEEP_AT_END_OF_TRACK, 5))
        assertNull(sleepLabel(null, 0))
    }
}
