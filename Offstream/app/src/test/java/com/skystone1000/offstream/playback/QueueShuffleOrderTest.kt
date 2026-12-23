package com.skystone1000.offstream.playback

import androidx.media3.common.C
import androidx.media3.exoplayer.source.ShuffleOrder
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueShuffleOrderTest {
    private var current = 0
    private fun order(length: Int, start: Int = 0): ShuffleOrder {
        current = start
        return QueueShuffleOrder({ current }, Random(7)).cloneAndInsert(0, length).let { (it as QueueShuffleOrder).startingAt(start) }
    }

    private fun ShuffleOrder.play(): List<Int> = generateSequence(firstIndex.takeIf { it != C.INDEX_UNSET }) { i -> getNextIndex(i).takeIf { it != C.INDEX_UNSET } }.toList()

    @Test fun startingAt_visitsEveryItemOnce() {
        val played = order(6, start = 4).play()
        assertEquals(4, played.first())
        assertEquals((0..5).toList(), played.sorted())
    }

    @Test fun previous_isTheReverseOfNext() {
        val o = order(5, start = 2)
        val back = generateSequence(o.lastIndex) { i -> o.getPreviousIndex(i).takeIf { it != C.INDEX_UNSET } }.toList()
        assertEquals(o.play().reversed(), back)
    }

    @Test fun insertAfterCurrent_playsNext() {
        val before = order(5, start = 2)
        val expectedRest = before.play().drop(1).map { if (it >= 3) it + 1 else it }
        assertEquals(listOf(2, 3) + expectedRest, before.cloneAndInsert(3, 1).play())
    }

    @Test fun insertTwoAfterCurrent_keepTheirOrder() = assertEquals(listOf(2, 3, 4), order(5, start = 2).cloneAndInsert(3, 2).play().take(3))

    @Test fun insertAtEnd_playsLast() {
        val before = order(5, start = 2)
        assertEquals(before.play() + 5, before.cloneAndInsert(5, 1).play())
    }

    @Test fun remove_keepsOrderOfTheRest() {
        val before = order(6, start = 3)
        val expected = before.play().filter { it != 1 }.map { if (it > 1) it - 1 else it }
        assertEquals(expected, before.cloneAndRemove(1, 2).play())
    }

    @Test fun clear_isEmpty() {
        val empty = order(4).cloneAndClear()
        assertEquals(0, empty.length)
        assertEquals(C.INDEX_UNSET, empty.firstIndex)
        assertEquals(C.INDEX_UNSET, empty.lastIndex)
    }

    @Test fun move_carriesItemsWithThem() {
        // Items a..e at 0..4; moving a to index 3 gives b c d a e. The play order of the items must stay.
        val before = order(5, start = 2)
        val names = "abcde".toList()
        val playedNames = before.play().map { names[it] }
        val moved = "bcdae".toList()
        assertEquals(playedNames, before.cloneAndMove(0, 1, 3).play().map { moved[it] })
    }

    @Test fun savedOrder_comesBack() {
        val order = QueueShuffleOrder({ 0 }).cloneAndInsert(0, 4).let { it as QueueShuffleOrder }
        assertEquals(listOf(2, 0, 3, 1), order.withPlayOrder(listOf(2, 0, 3, 1))!!.playOrder)
    }

    @Test fun savedOrderThatDoesNotFit_isIgnored() {
        val order = QueueShuffleOrder({ 0 }).cloneAndInsert(0, 3).let { it as QueueShuffleOrder }
        for (bad in listOf(listOf(0, 1), listOf(0, 1, 1), listOf(0, 1, 3), emptyList())) assertNull(order.withPlayOrder(bad))
    }
}
