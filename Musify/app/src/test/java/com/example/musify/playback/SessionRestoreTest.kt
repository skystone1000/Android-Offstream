package com.example.musify.playback

import com.example.musify.player.RepeatMode
import com.example.musify.userdata.StoredItem
import com.example.musify.userdata.StoredSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionRestoreTest {
    private fun session(vararg ids: String, index: Int) = StoredSession(
        ids.map { StoredItem(it, "content://$it", it, "", false) }, index, 1_000, "", "", null, false, RepeatMode.Off,
    )

    private fun StoredSession.restore(vararg existing: String) = toRestorable { it in existing }?.let { r -> r.items.map { it.id } to r.index }

    @Test fun allItemsExist_keepsIndexAndPosition() {
        assertEquals(listOf("a", "b", "c") to 1, session("a", "b", "c", index = 1).restore("a", "b", "c"))
        assertEquals(1_000, session("a", "b", index = 1).toRestorable { true }!!.positionMs)
    }

    @Test fun itemBeforeRemoved_shiftsIndex() = assertEquals(listOf("b", "c") to 1, session("a", "b", "c", index = 2).restore("b", "c"))

    @Test fun currentRemoved_movesToNextSurvivor_fromItsStart() {
        assertEquals(listOf("a", "c") to 1, session("a", "b", "c", index = 1).restore("a", "c"))
        assertEquals(0, session("a", "b", "c", index = 1).toRestorable { it != "b" }!!.positionMs)
    }

    @Test fun currentAndAfterRemoved_movesToPreviousSurvivor() = assertEquals(listOf("a", "b") to 1, session("a", "b", "c", "d", index = 2).restore("a", "b"))

    @Test fun shuffledOrder_survivesMissingItems() {
        val shuffled = session("a", "b", "c", "d", index = 2).copy(shuffle = true, shuffleOrder = listOf(2, 0, 3, 1))
        assertEquals(listOf(2, 0, 3, 1), shuffled.toRestorable { true }!!.shuffleOrder)
        assertEquals(listOf(1, 2, 0), shuffled.toRestorable { it != "a" }!!.shuffleOrder)
    }

    @Test fun currentRemovedWhileShuffled_movesToWhatWouldHavePlayedNext() {
        val shuffled = session("a", "b", "c", "d", index = 0).copy(shuffle = true, shuffleOrder = listOf(0, 3, 1, 2))
        assertEquals("d", shuffled.toRestorable { it != "a" }!!.let { it.items[it.index].id })
        assertEquals("c", shuffled.copy(index = 2).toRestorable { it == "c" || it == "b" }!!.let { it.items[it.index].id })
    }

    @Test fun noneExist_returnsNull() = assertNull(session("a", "b", index = 0).restore())

    @Test fun indexOutOfRange_isPulledIn() = assertEquals(listOf("a", "b") to 1, session("a", "b", index = 9).restore("a", "b"))
}
