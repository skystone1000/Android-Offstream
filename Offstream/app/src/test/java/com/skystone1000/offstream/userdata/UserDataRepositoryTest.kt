package com.skystone1000.offstream.userdata

import androidx.datastore.core.DataStore
import com.skystone1000.offstream.media.phoneFilesOf
import com.skystone1000.offstream.media.row
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UserDataRepositoryTest {
    private class MemoryStore(initial: UserData) : DataStore<UserData> {
        var writes = 0
        override val data = MutableStateFlow(initial)
        override suspend fun updateData(transform: suspend (t: UserData) -> UserData): UserData =
            transform(data.value).also { if (it != data.value) { writes++; data.value = it } }
    }

    private val rain = row(id = 1, displayName = "rain.mp3")
    private val sun = row(id = 2, displayName = "sun.mp3")
    private val before = phoneFilesOf("old", listOf(rain, sun), emptyList())
    private val after = phoneFilesOf("new", listOf(rain.copy(id = 2), sun.copy(id = 1)), emptyList())
    private val phone = MutableStateFlow<PhoneFiles?>(null)

    private fun TestScope.repository(store: MemoryStore, canReadSubtitle: (String) -> Boolean = { true }) =
        UserDataRepository(store, TestScope(UnconfinedTestDispatcher(testScheduler)), phone, canReadSubtitle, UnconfinedTestDispatcher(testScheduler))

    @Test fun scan_savesTheFiles_once() = runTest {
        val store = MemoryStore(UserData(likedTrackIds = listOf("t1")))
        repository(store)
        assertEquals(0, store.writes)
        phone.value = before
        assertEquals("rain.mp3", store.data.value.files.getValue("t1").name)
        phone.value = phoneFilesOf("old", listOf(rain, sun), emptyList())
        assertEquals(1, store.writes)
    }

    @Test fun newIds_areSeenAndSaved() = runTest {
        val store = MemoryStore(UserData(likedTrackIds = listOf("t1")))
        val repository = repository(store)
        phone.value = before
        phone.value = after
        assertEquals(listOf("t2"), repository.data.value!!.likedTrackIds)
        assertEquals(listOf("t2"), store.data.value.likedTrackIds)
    }

    /** The screen already shows the new ids when the user taps, even if the stored data still has the old ones. */
    @Test fun changeMadeBeforeTheNewIdsAreSaved_isNotTakenForAnOldId() = runTest {
        val store = MemoryStore(UserData(likedTrackIds = listOf("t1")).matched(before))
        phone.value = after
        val repository = repository(store)
        store.data.value = UserData(likedTrackIds = listOf("t1")).matched(before)
        repository.update { toggleLike("t1") } // The sun, now.
        assertEquals(listOf("sun.mp3", "rain.mp3"), store.data.value.likedTrackIds.map { store.data.value.files.getValue(it).name })
    }

    @Test fun newLike_getsItsFile() = runTest {
        val store = MemoryStore(UserData())
        phone.value = before
        repository(store).update { toggleLike("t2") }
        assertEquals("sun.mp3", store.data.value.files.getValue("t2").name)
    }

    @Test fun subtitlesOfAnotherPhone_areLeftOut_butOwnOnesStay() = runTest {
        val data = UserData(subtitles = mapOf("v1" to listOf(StoredSubtitle("content://s", "a.srt"))), files = mapOf("v1" to StoredFile("", "a.mp4", "a", "", 0)), mediaVersion = "old")
        val store = MemoryStore(data)
        repository(store) { false }
        phone.value = before
        assertEquals(data.subtitles, store.data.value.subtitles)
        phone.value = after
        assertEquals(emptyMap<String, Any>(), store.data.value.subtitles)
    }

    /** Android moved the data of a version that didn't store files yet to this phone. */
    @Test fun dataWithoutAVersion_isNotTrusted_onANewInstall() = runTest {
        val store = MemoryStore(UserData(likedTrackIds = listOf("t1", "t-1")))
        phone.value = after
        UserDataRepository(store, TestScope(UnconfinedTestDispatcher(testScheduler)), phone, { true }, UnconfinedTestDispatcher(testScheduler), isNewInstall = { true })
        assertEquals(listOf("t-1"), store.data.value.likedTrackIds)
    }

    @Test fun restore_addsABackupOfAnotherPhone() = runTest {
        val store = MemoryStore(UserData())
        phone.value = before
        val repository = repository(store)
        repository.update { toggleLike("t1") }
        repository.restore(UserData(likedTrackIds = listOf("t1"), files = mapOf("t1" to StoredFile("Music/", "sun.mp3", "Title 2", "Artist", 200_000)), mediaVersion = "their phone"))
        assertEquals(listOf("t1", "t2"), store.data.value.likedTrackIds)
    }

    /** DataStore makes a change where it was asked for, which is the main thread. */
    @Test fun matching_isOffTheCallersThread() {
        val worker = Executors.newSingleThreadExecutor { Thread(it, "matching") }.asCoroutineDispatcher()
        val threads = mutableListOf<String>()
        val store = MemoryStore(UserData(likedTrackIds = listOf("t1")))
        phone.value = before
        worker.use {
            val scope = CoroutineScope(Dispatchers.Unconfined)
            val repository = UserDataRepository(store, scope, phone, { true }, worker)
            runBlocking { repeat(3) { i -> repository.updateAndGet { threads += Thread.currentThread().name; toggleLike("t2") to i } } }
            scope.cancel()
        }
        assertEquals(listOf("matching"), threads.map { it.substringBefore(" @") }.distinct())
        assertEquals(3, threads.size)
    }

    @Test fun removeMissing_goesByTheSameScanAsTheData() = runTest {
        val store = MemoryStore(UserData(likedTrackIds = listOf("t1", "t2", "t9")))
        phone.value = before
        val repository = repository(store)
        repository.removeMissing("liked")
        assertEquals(listOf("t1", "t2"), store.data.value.likedTrackIds)
        // Nobody knows what is missing.
        val unknown = MemoryStore(UserData(likedTrackIds = listOf("t9")))
        phone.value = null
        repository(unknown).removeMissing("liked")
        assertEquals(listOf("t9"), unknown.data.value.likedTrackIds)
    }

    /** What the screens show goes by the same rules as what is stored. */
    @Test fun movedDataWithoutAVersion_isNeverShownUnderOldIds() = runTest {
        val old = UserData(likedTrackIds = listOf("t1", "t-1"))
        val repository = UserDataRepository(MemoryStore(UserData()), TestScope(UnconfinedTestDispatcher(testScheduler)), phone, { true }, UnconfinedTestDispatcher(testScheduler), isNewInstall = { true })
        assertEquals(listOf("t-1"), repository.on(after, old).likedTrackIds)
    }
}
