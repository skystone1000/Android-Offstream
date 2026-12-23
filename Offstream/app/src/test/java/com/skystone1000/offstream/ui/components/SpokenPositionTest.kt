package com.skystone1000.offstream.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** TalkBack reads the seek bar again whenever its text changes, which would be every second. */
class SpokenPositionTest {
    @Test fun staysWhilePlayingOn() {
        assertEquals(40_000, spokenPosition(40_000, 41_000))
        assertEquals(40_000, spokenPosition(40_000, 49_999))
    }

    @Test fun movesOnAfterAWhile() = assertEquals(50_000, spokenPosition(40_000, 50_000))

    @Test fun followsAJumpBack() {
        assertEquals(35_000, spokenPosition(40_000, 35_000))
        assertEquals(0, spokenPosition(5_000, 0))
    }
}
