package com.skystone1000.offstream.playback

import com.skystone1000.offstream.media.index
import com.skystone1000.offstream.media.row
import com.skystone1000.offstream.media.videoRow
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.player.RepeatMode
import com.skystone1000.offstream.userdata.StoredItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStateMappingTest {
    private val library = index(row(id = 1), row(id = 2), row(id = 3), videos = listOf(videoRow(id = 1)))
    private val snapshot = PlayerSnapshot(
        queue = resolveQueue(listOf(StoredItem("t1", "", "One", "A", false), StoredItem("t2", "", "Two", "A", false), StoredItem("v1", "", "Clip", "Movies", true)), library::track),
        currentIndex = 0, upNextIndices = listOf(2, 1), isPlaying = true, durationMs = 100,
        shuffle = true, repeat = RepeatMode.All, speed = 1.5f,
    )

    @Test fun emptySnapshot_hasNoCurrent() {
        val state = PlayerSnapshot().toState(PlayerState())
        assertNull(state.current)
        assertTrue(state.queue.isEmpty() && state.upNext.isEmpty())
    }

    @Test fun currentResolvedFromRepository() = assertEquals(library.track("t1"), snapshot.toState(PlayerState()).current)

    @Test fun unknownId_fallsBackToMetadataTitle() {
        val state = snapshot.copy(queue = resolveQueue(listOf(StoredItem("x9", "", "From elsewhere", "Someone", true)), library::track), upNextIndices = emptyList())
            .toState(PlayerState())
        assertEquals("From elsewhere", state.current!!.title)
        assertEquals("Someone", state.current!!.artistNames)
        assertTrue(state.current!!.isVideo)
    }

    @Test fun upNext_followsSnapshotOrder() {
        val state = snapshot.toState(PlayerState())
        assertEquals(listOf("v1", "t2"), state.upNext.map { it.track.id })
        assertEquals(listOf(2, 1), state.upNext.map { it.mediaIndex })
    }

    @Test fun repeatShuffleAndSpeedCopied() {
        val state = snapshot.toState(PlayerState())
        assertEquals(RepeatMode.All, state.repeat)
        assertTrue(state.shuffle)
        assertEquals(1.5f, state.speed)
    }

    @Test fun keepsWhatTheSnapshotDoesNotKnow() {
        val before = PlayerState(contextTitle = "Road", contextId = "p1", likedTrackIds = setOf("t1"))
        val state = snapshot.toState(before)
        assertEquals("Road", state.contextTitle)
        assertEquals("p1", state.contextId)
        assertSame(before.likedTrackIds, state.likedTrackIds)
    }

    @Test fun unknownDuration_usesTheTracks() =
        assertEquals(200_000, snapshot.copy(durationMs = 0).toState(PlayerState()).durationMs)

    /** With a subtitle file the player numbers the tracks, without one it doesn't. */
    @Test fun trackKey_staysTheSame_withAndWithoutSubtitleFiles() {
        assertEquals("2", trackKey("2"))
        assertEquals("2", trackKey("0:2"))
        assertEquals("content://docs/a%3Ab.srt", trackKey("3:content://docs/a%3Ab.srt"))
        assertEquals("content://docs/a.srt", trackKey("content://docs/a.srt"))
        assertNull(trackKey(null))
    }
}
