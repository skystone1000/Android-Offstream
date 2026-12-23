package com.skystone1000.offstream.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class VolumeControlTest {
    @Test fun loudSongs_getQuieter() = assertEquals(0.5012f, levelGain(-6f), 0.001f)

    @Test fun quietSongs_neverGetLouder() = assertEquals(1f, levelGain(3f), 0f)

    @Test fun withoutATag_nothingChanges() = assertEquals(1f, levelGain(null), 0f)

    @Test fun aBrokenTag_neverSilencesASong() = assertEquals(levelGain(-24f), levelGain(-200f), 0f)

    @Test fun mute() {
        assertEquals(1f, VolumeControl().volume, 0f)
        assertEquals(0f, VolumeControl(muted = true).volume, 0f)
    }

    @Test fun mute_staysForTheNextVideo_butEndsAtASong() {
        val muted = VolumeControl(muted = true)
        assertEquals(0f, muted.onItem(isVideo = true).volume, 0f)
        assertEquals(1f, muted.onItem(isVideo = false).volume, 0f)
    }
}
