package com.skystone1000.offstream.media

import com.skystone1000.offstream.playback.toRestorable
import com.skystone1000.offstream.playback.toStoredItem
import com.skystone1000.offstream.player.RepeatMode
import com.skystone1000.offstream.userdata.StoredItem
import com.skystone1000.offstream.userdata.StoredSession
import com.skystone1000.offstream.userdata.UserData
import com.skystone1000.offstream.userdata.addToPlaylist
import com.skystone1000.offstream.userdata.createPlaylist
import com.skystone1000.offstream.userdata.recordPlay
import com.skystone1000.offstream.userdata.saveVideoPosition
import com.skystone1000.offstream.userdata.toggleLike
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalMediaTest {
    private val song = ExternalMedia("content://files/1", "audio/mpeg", "Voice memo.mp3")
    private val video = ExternalMedia("content://files/2", "video/mp4", "holiday.2024.mp4")

    @Test fun libraryId_isReadFromMediaStoreUris() {
        assertEquals("t42", libraryIdOf("content://media/external/audio/media/42"))
        assertEquals("v7", libraryIdOf("content://media/external_primary/video/media/7"))
        assertEquals("t8", libraryIdOf("content://media/0A1B-2C3D/audio/media/8"))
        assertEquals("t42", libraryIdOf("content://com.android.providers.media.documents/document/audio%3A42"))
        assertEquals("v3", libraryIdOf("content://com.android.providers.media.documents/document/video%3A3"))
    }

    @Test fun libraryId_ofAnythingElse_isUnknown() = listOf(
        "content://media/external/images/media/1", "content://other.app/audio/media/42", "content://other.app/external/audio/media/42",
        "content://media/external/audio/media/42/albumart", "content://media/internal/audio/media/42",
        "content://com.android.providers.media.documents/document/image%3A3", "file:///x.mp3", "",
    ).forEach { assertNull("for $it", libraryIdOf(it)) }

    @Test fun mimeType_decidesSongOrVideo() {
        assertFalse(song.toTrack().isVideo)
        assertTrue(video.toTrack().isVideo)
    }

    @Test fun title_isTheNameWithoutExtension() {
        assertEquals("Voice memo", song.toTrack().title)
        assertEquals("holiday.2024", video.toTrack().title)
    }

    @Test fun missingName_fallsBack() {
        assertEquals("Audio file", song.copy(displayName = null).toTrack().title)
        assertEquals("Video file", video.copy(displayName = " ").toTrack().title)
        assertEquals(".mp3", song.copy(displayName = ".mp3").toTrack().title)
    }

    @Test fun missingMimeType_isTakenFromTheName() {
        assertTrue(video.copy(mimeType = null).toTrack().isVideo)
        assertTrue(ExternalMedia("file:///sdcard/a.MKV", null, null).toTrack().isVideo)
        assertFalse(song.copy(mimeType = null).toTrack().isVideo)
    }

    @Test fun id_isExternalAndDependsOnTheUri() {
        assertTrue(isExternalId(song.toTrack().id))
        assertFalse(isExternalId("t1"))
        assertFalse(song.toTrack().id == video.toTrack().id)
        assertEquals(song.toTrack().id, song.copy(displayName = "other").toTrack().id)
    }

    @Test fun userData_neverKeepsExternalItems() {
        val id = song.toTrack().id
        val (data, playlist) = UserData().createPlaylist("Road", 1)
        assertEquals(data, data.recordPlay(id))
        assertEquals(data, data.saveVideoPosition(id, 60_000, 200_000))
        assertEquals(data, data.toggleLike(id))
        assertEquals(data, data.addToPlaylist(playlist, listOf(id)).first)
    }

    private fun session(items: List<StoredItem>, positionMs: Long) =
        StoredSession(items, 0, positionMs, "", "", null, shuffle = false, repeat = RepeatMode.Off)

    @Test fun savedQueue_dropsExternalItems() {
        val library = index(row(id = 1)).track("t1")!!
        val items = listOf(song.toTrack().toStoredItem(), library.toStoredItem())
        val restored = session(items, positionMs = 5_000).toRestorable { true }!!
        assertEquals(listOf("t1"), restored.items.map { it.id })
        assertEquals(0, restored.positionMs)
        assertNull(session(items.take(1), positionMs = 0).toRestorable { true })
    }
}
