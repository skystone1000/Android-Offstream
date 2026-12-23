package com.skystone1000.offstream.userdata

import androidx.datastore.core.CorruptionException
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class UserDataSerializerTest {
    private suspend fun read(json: String) = UserDataSerializer.readFrom(json.byteInputStream())

    @Test fun roundTrip() = runTest {
        val data = UserData(
            likedTrackIds = listOf("t1"), playlists = listOf(StoredPlaylist("p1", "Zoë’s 🚗", listOf("t1", "v2"), 5)),
            playCounts = mapOf("t1" to 3), recentCollectionIds = listOf("al1"), savedIds = listOf("ar1"), videoPositions = mapOf("v2" to 9_000),
            subtitles = mapOf("v2" to listOf(StoredSubtitle("content://s", "Film.vtt"))),
        )
        val out = ByteArrayOutputStream()
        UserDataSerializer.writeTo(data, out)
        assertEquals(data, UserDataSerializer.readFrom(out.toByteArray().inputStream()))
    }

    @Test fun unknownKeys_ignored() = runTest { assertEquals(listOf("t1"), read("""{"likedTrackIds":["t1"],"fromTheFuture":{"a":1}}""").likedTrackIds) }

    @Test fun garbage_throwsCorruptionException() = runTest {
        for (bad in listOf("not json", "", """{"likedTrackIds":""")) {
            try { read(bad); fail("read “$bad”") } catch (_: CorruptionException) { }
        }
    }

    /** Files written before Offstream could keep subtitles. */
    @Test fun oldFile_withoutSubtitles_stillLoads() = runTest { assertEquals(emptyMap<String, List<StoredSubtitle>>(), read("""{"likedTrackIds":["t1"]}""").subtitles) }

    /** Files written before Offstream stored which file an id is: their ids are good. */
    @Test fun oldFile_withoutFiles_isTrusted() = runTest {
        val old = read("""{"likedTrackIds":["t1"]}""")
        assertEquals("", old.mediaVersion)
        assertEquals(listOf("t1"), old.matched(PhoneFiles("v", emptyMap(), emptyMap())).likedTrackIds)
    }
}
