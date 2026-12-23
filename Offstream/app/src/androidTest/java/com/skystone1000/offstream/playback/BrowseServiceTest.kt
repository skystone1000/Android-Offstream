package com.skystone1000.offstream.playback

import android.content.ComponentName
import android.graphics.BitmapFactory
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionError
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.util.concurrent.ListenableFuture
import com.skystone1000.offstream.OffstreamApplication
import com.skystone1000.offstream.media.requiredPermissions
import java.io.FileNotFoundException
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Reads the library the way a car does: through the service, without opening the app. */
@androidx.annotation.OptIn(UnstableApi::class)
class BrowseServiceTest {
    private val app = ApplicationProvider.getApplicationContext<OffstreamApplication>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var browser: MediaBrowser

    @Before fun connect() {
        requiredPermissions(android.os.Build.VERSION.SDK_INT).forEach { instrumentation.uiAutomation.grantRuntimePermission(app.packageName, it) }
        browser = newBrowser()
    }

    private fun newBrowser(): MediaBrowser {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        return onMain { MediaBrowser.Builder(app, token).buildAsync() }.await()
    }

    @After fun disconnect() = onMain { browser.stop(); browser.clearMediaItems(); browser.release() }

    @Test fun root_hasTheFourTabs() {
        val root = onMain { browser.getLibraryRoot(null) }.await().value!!
        assertEquals(listOf("Home", "Playlists", "Albums", "Artists"), children(root.mediaId).map { it.mediaMetadata.title.toString() })
    }

    @Test fun allSongs_holdTheDemoSong_andPlayingItStartsThatList() {
        val song = children(BrowseTree.ALL).first { it.mediaId == "all/$DEMO" }
        onMain { browser.setMediaItem(song); browser.prepare() }
        waitUntil { onMain { browser.currentMediaItem?.mediaId } == DEMO }
        assertEquals("Playing from your phone", onMain { browser.playlistMetadata.subtitle.toString() })
        assertEquals(children(BrowseTree.ALL).size, onMain { browser.mediaItemCount })
        assertNotNull(onMain { browser.currentMediaItem!!.mediaMetadata.title })
    }

    @Test fun askingByVoice_playsWhatWasFound() {
        val title = children(BrowseTree.ALL).first { it.mediaId == "all/$DEMO" }.mediaMetadata.title.toString()
        val asked = MediaItem.Builder().setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery(title).build()).build()
        onMain { browser.setMediaItem(asked) }
        waitUntil { onMain { browser.currentMediaItem?.mediaId } == DEMO }
    }

    @Test fun lists_comeInPages_andSearchFinds() {
        assertEquals(2, onMain { browser.getChildren(BrowseTree.ROOT, 1, 2, null) }.await().value!!.size)
        assertEquals(LibraryResult.RESULT_SUCCESS, onMain { browser.search("demo", null) }.await().resultCode)
        assertTrue(onMain { browser.getSearchResult("demo", 0, 50, null) }.await().value!!.isNotEmpty())
    }

    @Test fun covers_openAsPictures() {
        val cover = children(BrowseTree.ALL).first { it.mediaId == "all/$DEMO" }.mediaMetadata.artworkUri!!
        // The demo song has no cover, so this needs the files of tools/make-test-media.sh on the device.
        val songs = children(BrowseTree.ALL).filter { it.mediaId != "all/$DEMO" }
        assumeTrue("No songs on this device", songs.isNotEmpty())
        val pictures = songs.mapNotNull { song ->
            try {
                app.contentResolver.openInputStream(song.mediaMetadata.artworkUri!!).use { BitmapFactory.decodeStream(it) }
            } catch (_: FileNotFoundException) {
                null // This one has no cover.
            }
        }
        assertTrue(pictures.isNotEmpty() && pictures.all { it.width in 100..640 })
        assertThrows(FileNotFoundException::class.java) { app.contentResolver.openInputStream(cover.buildUpon().path("audio/99999999").build()) }
    }

    @Test fun whatIsGone_isAnError_andKeepsTheQueue() {
        assertEquals(SessionError.ERROR_BAD_VALUE, onMain { browser.getChildren("al99999", 0, 10, null) }.await().resultCode)
        val song = children(BrowseTree.ALL).first { it.mediaId == "all/$DEMO" }
        onMain { browser.setMediaItem(song) }
        waitUntil { onMain { browser.currentMediaItem?.mediaId } == DEMO }
        val size = onMain { browser.mediaItemCount }
        onMain { browser.setMediaItem(MediaItem.Builder().setMediaId("al99999/t1").build()) }
        // The service answers in order, so the first request is done when this one is answered.
        assertEquals(LibraryResult.RESULT_SUCCESS, onMain { browser.getChildren(BrowseTree.ALL, 0, 10, null) }.await().resultCode)
        // This browser may go on showing what it asked for. A new one shows what the service has.
        val other = newBrowser()
        assertEquals(size to DEMO, onMain { other.mediaItemCount to other.currentMediaItem?.mediaId })
        onMain { other.release() }
    }

    /** A play button without media access leaves the player set to play. The queue that comes back then has to stay quiet. */
    @Test fun pausingAnEmptyPlayer_keepsWhatComesNextQuiet() {
        val song = children(BrowseTree.ALL).first { it.mediaId == "all/$DEMO" }
        onMain { browser.clearMediaItems(); browser.prepare(); browser.play(); browser.pause(); browser.setMediaItem(song) }
        waitUntil { onMain { browser.currentMediaItem?.mediaId } == DEMO }
        assertFalse(onMain { browser.playWhenReady })
    }

    private fun children(id: String) = onMain { browser.getChildren(id, 0, Int.MAX_VALUE, null) }.await().value!!

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun <T> ListenableFuture<T>.await(): T = get(10, TimeUnit.SECONDS)

    private fun waitUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Waited too long" }
            Thread.sleep(50)
        }
    }

    private companion object {
        const val DEMO = "t-1"
    }
}
