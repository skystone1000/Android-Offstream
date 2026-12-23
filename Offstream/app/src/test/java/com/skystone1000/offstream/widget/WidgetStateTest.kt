package com.skystone1000.offstream.widget

import androidx.compose.ui.graphics.Color
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.player.RepeatMode
import com.skystone1000.offstream.userdata.StoredItem
import com.skystone1000.offstream.userdata.StoredSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStateTest {
    private fun item(id: String) = StoredItem(id, "content://$id", id.uppercase(), "Ann", false)

    private fun stored(vararg ids: String, index: Int = 0) =
        StoredSession(ids.map(::item), index, 0, "", "", null, shuffle = false, repeat = RepeatMode.Off)

    @Test fun serviceRunning_showsItsItem() = assertEquals(
        WidgetState("a", "A", "Ann", "content://a", isPlaying = true, canSkip = true),
        widgetState(item("a"), isPlaying = true, stored("b")),
    )

    @Test fun appClosed_showsTheLastQueue_withoutSkipping() = assertEquals(
        WidgetState("b", "B", "Ann", "content://b", isPlaying = false, canSkip = false),
        widgetState(null, isPlaying = false, stored("a", "b", index = 1)),
    )

    /** What was saved with the queue is old after an edit. */
    @Test fun whatTheLibraryKnows_isNewer() {
        val track = Track("b", "New", emptyList(), "Bob", "al1", Color.Red, 1, artworkUri = "content://b#17")
        val state = widgetState(null, isPlaying = false, stored("b")) { track.takeIf { t -> t.id == it } }!!
        assertEquals(listOf("New", "Bob", "content://b#17"), listOf(state.title, state.artist, state.artworkUri))
    }

    /** It isn't in the saved queue, but it is what plays. */
    @Test fun fileFromAnotherApp_isShownWhilePlaying() = assertEquals("EXT:1", widgetState(item("ext:1"), true, null)!!.title)

    /** Play would start over, so the widget shows the first song and not the last. */
    @Test fun finishedQueue_goesOnFromItsStart() {
        val ended = stored("a", "b", index = 1).copy(positionMs = 60_000)
        assertEquals(0, ended.goingOn(exists = { true }, durationMs = { 60_000 })!!.index)
        assertEquals(1, ended.goingOn(exists = { true }, durationMs = { 90_000 })!!.index)
        assertEquals(listOf("a"), ended.goingOn(exists = { it == "a" }, durationMs = { 90_000 })!!.items.map { it.id })
        assertNull(ended.goingOn(exists = { false }, durationMs = { 0 }))
    }

    @Test fun nothingPlayedYet_isNull() = assertNull(widgetState(null, isPlaying = false, null))

    @Test fun storedIndexOutOfRange_showsTheLastItem() = assertEquals("B", widgetState(null, false, stored("a", "b", index = 5))!!.title)

    @Test fun storedQueueWithoutItems_isNull() = assertNull(widgetState(null, false, stored()))

    /** The cover, the buttons and the space around them: less would cut something off. */
    @Test fun tall_from160dp() {
        assertFalse(isTall(159))
        assertTrue(isTall(160))
    }
}
