package com.skystone1000.offstream.media

import com.skystone1000.offstream.data.DemoMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkProviderTest {
    @Test fun aSongAVideoAndTheDemo_roundTrip() {
        val demos = listOf(DemoMedia.audio(APP).uri!!, DemoMedia.video(APP).uri!!)
        (listOf("$AUDIO_BASE/12", "$VIDEO_BASE/7", "$AUDIO_BASE/12#1700") + demos).forEach { assertEquals(it, mediaUriOf(artworkPath(it, APP)!!, APP)) }
    }

    @Test fun anythingElse_isNoArtwork() {
        listOf("", "audio", "audio/", "audio/abc", "audio/1/2", "audio/1-", "audio/1-x", "../databases", "images/1", "audio/../video/1", "demo/x").forEach { assertNull(it, mediaUriOf(it, APP)) }
        listOf("", "content://some.app/file/1", "file:///sdcard/a.mp3", "android.resource://$APP/1").forEach { assertNull(it, artworkPath(it, APP)) }
    }

    @Test fun onlyOffstreamTheSystemAndTheCar_getCovers() {
        fun may(name: String?, uid: Int = 10_200) = mayReadArtwork(name, uid, ownUid = 10_100)
        assertTrue(may("com.skystone1000.offstream", uid = 10_100))
        assertTrue(may("com.android.systemui"))
        assertTrue(may("com.google.android.projection.gearhead"))
        assertTrue(may(null, uid = 1_000))
        assertFalse(may("com.skystone1000.offstream"))
        assertFalse(may("com.android.shell", uid = 2_000))
        assertFalse(may("some.other.app"))
        assertFalse(may(null))
    }

    private companion object {
        const val APP = "com.skystone1000.offstream"
    }
}
