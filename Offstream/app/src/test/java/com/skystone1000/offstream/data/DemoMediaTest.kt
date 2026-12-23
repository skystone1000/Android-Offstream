package com.skystone1000.offstream.data

import com.skystone1000.offstream.media.MediaIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoMediaTest {
    @Test fun isDemo_onlyForDemoIds() {
        assertTrue(DemoMedia.isDemo("t-1"))
        assertTrue(DemoMedia.isDemo("v-1"))
        assertFalse(DemoMedia.isDemo("t1"))
        assertFalse(DemoMedia.isDemo("v10"))
    }

    @Test fun bothRows_buildIntoIndex() {
        val i = MediaIndex.build(listOf(DemoMedia.audio("pkg")), listOf(DemoMedia.video("pkg")), "a", "v", minTrackDurationMs = 60_000)
        assertEquals("Demo song", i.track("t-1")!!.title)
        assertEquals("Demo video", i.video("v-1")!!.title)
        assertTrue(i.track("t-1")!!.uri.startsWith("android.resource://pkg/"))
        assertEquals("f:Demo/", i.folders.single().id)
    }
}
