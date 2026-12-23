package com.skystone1000.offstream.ui.pip

import org.junit.Assert.assertEquals
import org.junit.Test

class PipAspectTest {
    @Test fun landscape_kept() = assertEquals(1920 to 1080, pipAspect(1920, 1080))
    @Test fun portrait_kept() = assertEquals(720 to 1280, pipAspect(720, 1280))
    @Test fun ultraWide_clampedTo239_100() = assertEquals(239 to 100, pipAspect(3000, 1000))
    @Test fun ultraTall_clampedTo100_239() = assertEquals(100 to 239, pipAspect(500, 2000))
    @Test fun zero_defaults16x9() {
        assertEquals(16 to 9, pipAspect(0, 0))
        assertEquals(16 to 9, pipAspect(-1, 720))
    }
}
