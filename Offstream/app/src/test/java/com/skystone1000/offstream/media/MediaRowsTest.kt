package com.skystone1000.offstream.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaRowsTest {
    @Test fun trackNumber_dropsTheDisc() = assertEquals(4, trackNumberOf(1004))
    @Test fun trackNumber_plain() = assertEquals(7, trackNumberOf(7))
    @Test fun trackNumber_zeroNegativeOrMissing_isNull() {
        assertNull(trackNumberOf(0))
        assertNull(trackNumberOf(-3))
        assertNull(trackNumberOf(null))
        assertNull(trackNumberOf(2000))
    }

    @Test fun folder_usesTheRelativePath() = assertEquals("Music/Rock/", folderOf("Music/Rock/", null))
    @Test fun folder_fallsBackToTheFilePath() = assertEquals("Music/Rock/", folderOf(null, "/storage/emulated/0/Music/Rock/a.mp3"))
    @Test fun folder_onAnSdCard_isRelativeToTheCard() = assertEquals("Music/", folderOf(null, "/storage/1A2B-3C4D/Music/a.mp3"))
    @Test fun folder_ofTheStorageRoot_isEmpty() {
        assertEquals("", folderOf("/", null))
        assertEquals("", folderOf(null, "/storage/emulated/0/a.mp3"))
        assertEquals("", folderOf(null, null))
    }
}
