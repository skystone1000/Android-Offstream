package com.skystone1000.offstream.playback

import androidx.datastore.core.DataStore
import com.skystone1000.offstream.userdata.StoredPlace
import com.skystone1000.offstream.userdata.StoredQueue
import com.skystone1000.offstream.userdata.StoredSession
import com.skystone1000.offstream.userdata.dataOr
import com.skystone1000.offstream.userdata.tryUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The last queue, so it can be brought back after the app was closed. The queue can be long, so it is a file of
 * its own that is only written when the queue changes. The place in it changes all the time and is a tiny one.
 */
class SessionRepository(
    private val queueStore: DataStore<StoredQueue>, private val placeStore: DataStore<StoredPlace>, private val scope: CoroutineScope,
) {
    /** What the queue file holds, as far as this process knows. */
    private var written: StoredQueue? = null
    private val writing = Mutex()

    /** MediaStore's version that the last known queue is from. */
    private var mediaVersion = ""

    /** The player's queue is the saved one. Only then does emptying the player empty the file. */
    private var holdsQueue = false

    /** The service was started again, with an empty player. */
    fun onNewPlayer() {
        holdsQueue = false
    }

    /**
     * Remembers what the player holds. An empty player that never had a queue changes nothing, because the saved
     * queue may just not be available right now. Nor does a queue of files that were opened from other apps.
     */
    fun save(session: StoredSession) {
        val kept = session.toRestorable { true }
        if (kept != null) {
            holdsQueue = true
            if (session.mediaVersion.isNotEmpty()) mediaVersion = session.mediaVersion
            write(
                StoredQueue(kept.items, session.contextLabel, session.contextTitle, session.contextId, kept.shuffleOrder, mediaVersion),
                StoredPlace(kept.items[kept.index].id, kept.index, kept.positionMs, session.shuffle, session.repeat),
            )
        } else {
            if (holdsQueue && session.items.isEmpty()) write(StoredQueue(), StoredPlace())
            holdsQueue = false
        }
    }

    private fun write(queue: StoredQueue, place: StoredPlace) {
        val changed = queue != written
        written = queue
        scope.launch {
            writing.withLock { // Keeps an older place from landing after a newer one.
                if (changed && !queueStore.tryUpdate { queue }) written = null
                placeStore.tryUpdate { place }
            }
        }
    }

    /** Waits for a save that is under way. */
    suspend fun load(): StoredSession? = writing.withLock {
        val queue = queueStore.dataOr(StoredQueue()).first()
        val place = placeStore.dataOr(StoredPlace()).first()
        if (queue.items.isEmpty()) return@withLock null
        if (mediaVersion.isEmpty()) mediaVersion = queue.mediaVersion
        // The app can be closed between writing the two files, so the place may belong to the queue before this one.
        val index = if (queue.items.getOrNull(place.index)?.id == place.itemId) place.index else queue.items.indexOfFirst { it.id == place.itemId }
        StoredSession(
            queue.items, index.coerceAtLeast(0), if (index >= 0) place.positionMs else 0,
            queue.contextLabel, queue.contextTitle, queue.contextId, place.shuffle, place.repeat, queue.shuffleOrder, queue.mediaVersion,
        )
    }
}
