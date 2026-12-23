package com.example.musify.userdata

import androidx.datastore.core.DataStore
import com.example.musify.media.phoneFilesOf
import com.example.musify.media.row
import kotlinx.coroutines.flow.MutableStateFlow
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
}
