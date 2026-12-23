package com.example.musify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistFilesTextTest {
    @Test fun imported() {
        assertEquals("Added “Road” with 12 songs", importedText("Road", 12, 0, 0))
        assertEquals("Added “Road” with 1 song and 2 videos. 1 wasn’t found.", importedText("Road", 3, 2, 1))
        assertEquals("Added “Road” with 1 video. 2 weren’t found.", importedText("Road", 1, 1, 2))
        assertEquals("None of the songs in “Road” are on this phone", importedText("Road", 0, 0, 4))
        assertEquals("There are no songs in “Road”", importedText("Road", 0, 0, 0))
    }

    @Test fun exported() {
        assertEquals("Saved 3 songs", exportedText(3, 0, 0))
        assertEquals("Saved 1 song and 1 video. 1 isn’t on this phone.", exportedText(2, 1, 1))
        assertEquals("Saved 1 song. 2 aren’t on this phone.", exportedText(1, 0, 2))
    }

    @Test fun names() {
        assertEquals("AC_DC_ live_.m3u8", fileNameOf("AC/DC: live?"))
        assertEquals("Playlist.m3u8", fileNameOf(" "))
        assertEquals(80 + 5, fileNameOf("x".repeat(300)).length)
        assertEquals("Vol. 2", playlistNameOf("Vol. 2.m3u"))
        assertEquals("Playlist", playlistNameOf(".m3u8"))
        assertTrue(isPlaylistFile("A.M3U8") && isPlaylistFile("a.b.m3u"))
        assertFalse(isPlaylistFile("a.mp3") || isPlaylistFile("m3u"))
    }
}
