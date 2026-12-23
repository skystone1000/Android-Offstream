package com.skystone1000.offstream.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class CrossfadeTest {
    private val a = FadeItem("t1", isVideo = false, albumId = "al1", trackNumber = 1, durationMs = 200_000)
    private val b = FadeItem("t2", isVideo = false, albumId = "al2", trackNumber = 5, durationMs = 180_000)

    @Test
    fun fadesForTheChosenTime() {
        assertEquals(6_000, fadeMs(6, a, b))
        assertEquals(0, fadeMs(0, a, b))
    }

    @Test
    fun neverMoreThanHalfOfEitherSong() {
        assertEquals(10_000, fadeMs(12, a.copy(durationMs = 20_000), b))
        assertEquals(2_000, fadeMs(12, a, b.copy(durationMs = 4_000)))
    }

    @Test
    fun songsThatFollowOnTheAlbum_dontFade() {
        assertEquals(0, fadeMs(6, a, b.copy(albumId = "al1", trackNumber = 2)))
        assertEquals("the same album, but shuffled", 6_000, fadeMs(6, a, b.copy(albumId = "al1", trackNumber = 7)))
        assertEquals("backwards", 6_000, fadeMs(6, a.copy(trackNumber = 3), b.copy(albumId = "al1", trackNumber = 2)))
        assertEquals("the number isn't known", 6_000, fadeMs(6, a.copy(trackNumber = null), b.copy(albumId = "al1", trackNumber = null)))
        assertEquals("no album", 6_000, fadeMs(6, a.copy(albumId = ""), b.copy(albumId = "", trackNumber = 2)))
    }

    @Test
    fun theNextDisc_followsTheLastSong() {
        val end = a.copy(discNumber = 1, trackNumber = 12)
        assertEquals(0, fadeMs(6, end, b.copy(albumId = "al1", discNumber = 2, trackNumber = 1)))
        assertEquals("only its first song", 6_000, fadeMs(6, end, b.copy(albumId = "al1", discNumber = 2, trackNumber = 13)))
        assertEquals("not the disc after that", 6_000, fadeMs(6, end, b.copy(albumId = "al1", discNumber = 3, trackNumber = 1)))
    }

    @Test
    fun aRepeatedSong_andVideos_dontFade() {
        assertEquals(0, fadeMs(6, a, a))
        assertEquals(0, fadeMs(6, a, b.copy(isVideo = true)))
        assertEquals(0, fadeMs(6, a.copy(isVideo = true), b))
    }

    @Test
    fun anUnknownLength_doesntFade() {
        assertEquals(0, fadeMs(6, a, b.copy(durationMs = 0)))
        assertEquals(0, fadeMs(6, a.copy(durationMs = 0), b))
    }

    @Test
    fun gains_keepTheLoudness() {
        assertEquals(1f, fadeGains(0f).first, 0f)
        assertEquals(0f, fadeGains(0f).second, 0f)
        assertEquals(0f, fadeGains(1f).first, 1e-6f)
        assertEquals(1f, fadeGains(1f).second, 0f)
        for (i in 0..100) {
            val (old, new) = fadeGains(i / 100f)
            assertEquals(1f, old * old + new * new, 0.001f)
        }
    }
}
