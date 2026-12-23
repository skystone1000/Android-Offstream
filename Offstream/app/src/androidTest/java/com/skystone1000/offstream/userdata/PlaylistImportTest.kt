package com.skystone1000.offstream.userdata

import android.net.Uri
import androidx.datastore.core.DataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.skystone1000.offstream.PlaylistFiles
import com.skystone1000.offstream.media.MediaStoreScanner
import com.skystone1000.offstream.media.PlaylistFile
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Playlist files on a real storage, but not with the app's own data. */
@RunWith(AndroidJUnit4::class)
class PlaylistImportTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "import-test-${System.nanoTime()}").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private fun song(name: String) = StoredFile("Music/Rock/", name, name, "Artist", 1_000)
    private val phone = MutableStateFlow<PhoneFiles?>(PhoneFiles("1", mapOf("t1" to song("a.mp3"), "t2" to song("b.mp3")), emptyMap()))
    private val user = UserDataRepository(DataStoreFactory.create(UserDataSerializer, scope = scope) { File(dir, "user.json") }, scope, phone, { true })
    private val files = PlaylistFiles(context.contentResolver, MediaStoreScanner(context.contentResolver), user, phone, scope, isShown = { it != "t2" })

    private fun import(name: String, text: String): String {
        val file = File(dir, name).apply { writeText(text) }
        files.import(PlaylistFile(Uri.fromFile(file).toString(), name, "Music/Lists/"))
        return runBlocking { withTimeout(10_000) { files.messages.first() } }
    }

    private fun playlists() = runBlocking { user.current() }!!.playlists.associate { it.name to it.trackIds }

    @After fun cleanUp() { scope.cancel(); dir.deleteRecursively() }

    @Test fun aFileBecomesAPlaylist() {
        assertEquals("Added “Road” with 2 songs. 1 wasn’t found. Your settings hide 1 of them.", import("Road.m3u8", "#EXTM3U\n../Rock/b.mp3\nD:\\Music\\Rock\\a.mp3\ngone.mp3\n../Rock/b.mp3"))
        assertEquals(mapOf("Road" to listOf("t2", "t1")), playlists())
    }

    @Test fun withoutSongs_noPlaylistIsMade() {
        assertEquals("None of the songs in “Old” are on this phone", import("Old.m3u", "x.mp3\ny.mp3"))
        assertEquals("There are no songs in “Empty”", import("Empty.m3u", ""))
        assertEquals("This file is too large for a playlist", import("Large.m3u", "a.mp3\n".repeat(1_000_000)))
        files.import(PlaylistFile(Uri.fromFile(File(dir, "gone.m3u")).toString(), "gone.m3u", ""))
        assertEquals("This file can’t be opened", runBlocking { withTimeout(10_000) { files.messages.first() } })
        assertEquals(emptyMap<String, List<String>>(), playlists())
    }
}
