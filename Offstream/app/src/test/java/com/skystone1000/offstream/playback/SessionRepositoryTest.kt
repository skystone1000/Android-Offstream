package com.skystone1000.offstream.playback

import androidx.datastore.core.DataStore
import com.skystone1000.offstream.player.RepeatMode
import com.skystone1000.offstream.userdata.StoredItem
import com.skystone1000.offstream.userdata.StoredPlace
import com.skystone1000.offstream.userdata.StoredQueue
import com.skystone1000.offstream.userdata.StoredSession
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionRepositoryTest {
    private class MemoryStore<T>(initial: T) : DataStore<T> {
        var writes = 0
        var broken = false
        override val data = MutableStateFlow(initial)
        override suspend fun updateData(transform: suspend (t: T) -> T): T {
            if (broken) throw IOException("No space left on device")
            writes++
            return transform(data.value).also { data.value = it }
        }
    }

    private val queue = MemoryStore(StoredQueue())
    private val place = MemoryStore(StoredPlace())

    /** A new one stands for the app being started again. */
    private fun TestScope.repository() = SessionRepository(queue, place, TestScope(UnconfinedTestDispatcher(testScheduler)))

    private fun session(vararg ids: String, index: Int = 0, positionMs: Long = 0, order: List<Int> = emptyList()) = StoredSession(
        ids.map { StoredItem(it, "content://$it", it, "", false) }, index, positionMs, "Playing from album", "Blue Hour", "al1",
        shuffle = order.isNotEmpty(), repeat = RepeatMode.All, shuffleOrder = order,
    )

    @Test fun savedQueue_comesBackTheSame() = runTest {
        val saved = session("a", "b", "c", index = 1, positionMs = 9_000, order = listOf(2, 1, 0))
        repository().save(saved)
        assertEquals(saved, repository().load())
    }

    @Test fun nothingSaved_loadsNull() = runTest { assertNull(repository().load()) }

    @Test fun closingWithoutHavingLoadedAnything_keepsTheSavedQueue() = runTest {
        repository().save(session("a", "b"))
        repository().save(session())
        assertEquals(listOf("a", "b"), repository().load()!!.items.map { it.id })
    }

    @Test fun emptyingTheQueue_forgetsIt() = runTest {
        repository().apply { save(session("a")); save(session()) }
        assertNull(repository().load())
    }

    /** Android starts the service just to ask what could be resumed, often in the process that had the queue. */
    @Test fun newPlayerThatNeverHadAQueue_keepsTheSavedOne() = runTest {
        repository().apply { save(session("a", "b")); onNewPlayer(); save(session()) }
        assertEquals(listOf("a", "b"), repository().load()!!.items.map { it.id })
    }

    @Test fun songFromAnotherApp_leavesTheSavedQueueAlone() = runTest {
        repository().apply { save(session("a", "b", index = 1)); save(session("ext:1")); save(session()) }
        assertEquals(session("a", "b", index = 1), repository().load())
    }

    @Test fun videoFromAnotherApp_isLeftOut() = runTest {
        repository().save(session("a", "ext:1", "b", index = 2, positionMs = 5))
        assertEquals(session("a", "b", index = 1, positionMs = 5), repository().load())
    }

    @Test fun queueIsWrittenOnlyWhenItChanges() = runTest {
        repository().apply { repeat(5) { save(session("a", "b", index = 1, positionMs = it * 1_000L)) } }
        assertEquals(1, queue.writes)
        assertEquals(4_000, repository().load()!!.positionMs)
    }

    /** The two files are written one after the other, and the app can be closed in between. */
    @Test fun placeOfAnotherQueue_findsTheSongOrStartsOver() = runTest {
        queue.data.value = StoredQueue(session("a", "b", "c").items)
        place.data.value = StoredPlace("c", index = 0, positionMs = 7)
        assertEquals(2 to 7L, repository().load()!!.let { it.index to it.positionMs })
        place.data.value = StoredPlace("gone", index = 1, positionMs = 7)
        assertEquals(0 to 0L, repository().load()!!.let { it.index to it.positionMs })
    }

    /** The widget reads the queue right after the service has saved it. */
    @Test fun loadingWhileItIsBeingSaved_waitsForIt() = runTest {
        val slow = object : DataStore<StoredQueue> by queue {
            override suspend fun updateData(transform: suspend (t: StoredQueue) -> StoredQueue): StoredQueue {
                delay(500)
                return queue.updateData(transform)
            }
        }
        val repository = SessionRepository(slow, place, TestScope(UnconfinedTestDispatcher(testScheduler)))
        repository.save(session("a"))
        assertEquals(listOf("a"), repository.load()?.items?.map { it.id })
    }

    @Test fun fullStorage_doesNotCrash() = runTest {
        queue.broken = true
        place.broken = true
        repository().save(session("a"))
        assertNull(repository().load())
    }

    @Test fun mediaVersion_isKept_untilAnotherOneIsKnown() = runTest {
        repository().save(session("a").copy(mediaVersion = "v1"))
        repository().apply { load(); save(session("a", "b")) } // The library isn't read yet.
        assertEquals("v1", repository().load()!!.mediaVersion)
        repository().save(session("a", "b").copy(mediaVersion = "v2"))
        assertEquals("v2", repository().load()!!.mediaVersion)
    }
}
