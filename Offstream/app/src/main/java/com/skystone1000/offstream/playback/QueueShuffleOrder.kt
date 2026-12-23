package com.skystone1000.offstream.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.ShuffleOrder
import kotlin.random.Random

/**
 * A shuffle order that respects "play next". Media3's own order puts inserted items at a random place, so a
 * song added to play next could come up any time. Here an item inserted right after the current one plays
 * next, and an item added at the end plays last.
 *
 * Known limit: when the current item is also the last one in the unshuffled queue, those two places are the
 * same index, so an item added at the end plays next.
 *
 * @param currentIndex the index of the item that is playing.
 */
@OptIn(UnstableApi::class)
class QueueShuffleOrder private constructor(
    private val currentIndex: () -> Int,
    private val random: Random,
    /** Item indices in play order. */
    private val order: IntArray,
) : ShuffleOrder {

    constructor(currentIndex: () -> Int, random: Random = Random.Default) : this(currentIndex, random, IntArray(0))

    /** Where each item is in [order]. */
    private val positions = IntArray(order.size).also { for (i in order.indices) it[order[i]] = i }

    private fun with(order: IntArray) = QueueShuffleOrder(currentIndex, random, order)

    /** A new random order that starts with [index], so every item still plays once. */
    fun startingAt(index: Int): QueueShuffleOrder {
        val shuffled = order.indices.shuffled(random)
        return with((if (index in order.indices) listOf(index) + (shuffled - index) else shuffled).toIntArray())
    }

    /** Item indices in play order, to save with the queue. */
    val playOrder: List<Int> get() = order.asList()

    /** This queue in a saved play order, or null when [saved] belongs to another queue. */
    fun withPlayOrder(saved: List<Int>): QueueShuffleOrder? = if (saved.sorted() == order.indices.toList()) with(saved.toIntArray()) else null

    override fun getLength() = order.size
    override fun getNextIndex(index: Int) = order.getOrElse(positions[index] + 1) { C.INDEX_UNSET }
    override fun getPreviousIndex(index: Int) = order.getOrElse(positions[index] - 1) { C.INDEX_UNSET }
    override fun getFirstIndex() = order.firstOrNull() ?: C.INDEX_UNSET
    override fun getLastIndex() = order.lastOrNull() ?: C.INDEX_UNSET

    override fun cloneAndInsert(insertionIndex: Int, insertionCount: Int): ShuffleOrder {
        val inserted = insertionIndex until insertionIndex + insertionCount
        if (order.isEmpty()) return with(inserted.shuffled(random).toIntArray())
        val shifted = order.map { if (it >= insertionIndex) it + insertionCount else it }
        val current = currentIndex()
        val at = if (insertionIndex == current + 1 && current in order.indices) positions[current] + 1 else shifted.size
        return with((shifted.take(at) + inserted + shifted.drop(at)).toIntArray())
    }

    override fun cloneAndRemove(indexFrom: Int, indexToExclusive: Int): ShuffleOrder {
        val removed = indexFrom until indexToExclusive
        return with(order.filter { it !in removed }.map { if (it >= indexToExclusive) it - removed.count() else it }.toIntArray())
    }

    /** Moving items in the queue doesn't change when they play while shuffled. */
    override fun cloneAndMove(indexFrom: Int, indexToExclusive: Int, newIndexFrom: Int): ShuffleOrder {
        val items = order.indices.toMutableList()
        val moved = items.subList(indexFrom, indexToExclusive).toList()
        items.removeAll(moved)
        items.addAll(newIndexFrom.coerceAtMost(items.size), moved)
        val newIndexOf = IntArray(items.size).also { for (i in items.indices) it[items[i]] = i }
        return with(IntArray(order.size) { newIndexOf[order[it]] })
    }

    override fun cloneAndSet(insertionCount: Int, startIndex: Int): ShuffleOrder = with(IntArray(insertionCount) { it }).startingAt(startIndex)

    override fun cloneAndClear(): ShuffleOrder = with(IntArray(0))
}
