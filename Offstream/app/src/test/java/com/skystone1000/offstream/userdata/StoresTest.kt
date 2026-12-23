package com.skystone1000.offstream.userdata

import androidx.datastore.core.DataStore
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoresTest {
    /** Storage that is full, and that can't be read the first time. */
    private class BrokenStore(private val stored: UserData) : DataStore<UserData> {
        private var reads = 0
        override val data: Flow<UserData> = flow {
            if (reads++ == 0) throw IOException("I/O error")
            emit(stored)
        }
        override suspend fun updateData(transform: suspend (t: UserData) -> UserData): UserData = throw IOException("No space left on device")
    }

    private val stored = UserData(likedTrackIds = listOf("t1"))

    @Test fun failedRead_givesTheFallbackAndTriesAgain() = runTest {
        assertEquals(listOf(UserData(), stored), BrokenStore(stored).dataOr(UserData()).take(2).toList())
    }

    @Test fun failedUpdate_doesNotCrash_andSaysSo() = runTest {
        val failure = CompletableDeferred<Throwable>()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler) + CoroutineExceptionHandler { _, e -> failure.complete(e) })
        val repository = UserDataRepository(BrokenStore(stored), scope, MutableStateFlow(null), { true })
        repository.update { toggleLike("t2") }
        assertNull(repository.updateAndGet { createPlaylist("Road", 1) })
        assertEquals(false, failure.isCompleted)
    }
}
