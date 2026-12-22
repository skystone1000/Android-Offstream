package com.example.musify.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeControlTest {
    private fun volume(muted: Boolean = false, level: Boolean = true, gainDb: Float? = -6f) = VolumeControl(muted, level, gainDb).volume

    @Test fun loudSongs_getQuieter() = assertEquals(0.5012f, volume(), 0.001f)

    @Test fun quietSongs_neverGetLouder() = assertEquals(1f, volume(gainDb = 3f), 0f)

    @Test fun withoutTheSettingOrATag_nothingChanges() {
        assertEquals(1f, volume(level = false), 0f)
        assertEquals(1f, volume(gainDb = null), 0f)
    }

    @Test fun mute_winsOverEverything() = assertEquals(0f, volume(muted = true), 0f)

    /** The rest of the app reads a volume of 0 as muted, so a broken tag stops at -24 dB. */
    @Test fun aBrokenTag_neverMutes() = assertEquals(volume(gainDb = -24f), volume(gainDb = -200f), 0f)

    @Test fun mute_staysForTheNextVideo_butEndsAtASong() {
        val muted = VolumeControl(muted = true, level = true, gainDb = -6f)
        assertEquals(0f, muted.onItem(isVideo = true).volume, 0f)
        assertEquals(0.5012f, muted.onItem(isVideo = false).volume, 0.001f)
    }

    @Test fun startsAtFullVolume() = assertTrue(VolumeControl().volume == 1f)
}
