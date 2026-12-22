package com.example.musify.widget

import com.example.musify.player.RepeatMode
import com.example.musify.userdata.StoredItem
import com.example.musify.userdata.StoredSession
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

    /** It isn't in the saved queue, but it is what plays. */
    @Test fun fileFromAnotherApp_isShownWhilePlaying() = assertEquals("EXT:1", widgetState(item("ext:1"), true, null)!!.title)

    @Test fun nothingPlayedYet_isNull() = assertNull(widgetState(null, isPlaying = false, null))

    @Test fun storedIndexOutOfRange_showsTheLastItem() = assertEquals("B", widgetState(null, false, stored("a", "b", index = 5))!!.title)

    @Test fun storedQueueWithoutItems_isNull() = assertNull(widgetState(null, false, stored()))

    /** The cover, the buttons and the space around them: less would cut something off. */
    @Test fun tall_from160dp() {
        assertFalse(isTall(159))
        assertTrue(isTall(160))
    }
}
