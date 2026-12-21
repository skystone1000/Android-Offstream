package com.example.musify.userdata

import androidx.datastore.core.CorruptionException
import com.example.musify.player.RepeatMode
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
            lastSession = StoredSession(listOf(StoredItem("t1", "content://1", "T", "A", false)), 0, 5, "l", "t", null, true, RepeatMode.One),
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
}
