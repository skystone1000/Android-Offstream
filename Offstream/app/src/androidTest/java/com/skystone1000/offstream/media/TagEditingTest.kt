package com.skystone1000.offstream.media

import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.skystone1000.offstream.media.tags.CoverEdit
import com.skystone1000.offstream.media.tags.EditResult
import com.skystone1000.offstream.media.tags.EditedSong
import com.skystone1000.offstream.media.tags.MediaSongFiles
import com.skystone1000.offstream.media.tags.TagEdit
import com.skystone1000.offstream.media.tags.TagEditor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Edits songs of its own in the phone's library. */
@RunWith(AndroidJUnit4::class)
class TagEditingTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val resolver = context.contentResolver
    private val workDir = File(context.filesDir, "edit-test")
    private val files = MediaSongFiles(resolver, workDir)
    @get:Rule val songs = TestSongs()

    @After fun tearDown() { workDir.deleteRecursively() }

    private fun cover() = ByteArrayOutputStream().also { out ->
        Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }.compress(Bitmap.CompressFormat.JPEG, 90, out)
    }.toByteArray()

    private fun row(uri: Uri): List<String?> =
        resolver.query(uri, arrayOf(Media._ID, Media.TITLE, Media.ARTIST, Media.ALBUM, Media.TRACK, Media.YEAR, Media.GENRE, Media.MIME_TYPE), null, null, null)!!
            .use { c -> c.moveToFirst(); List(c.columnCount) { c.getString(it) } }

    private fun picture(uri: Uri): ByteArray? = MediaMetadataRetriever().run {
        try {
            setDataSource(context, uri)
            embeddedPicture
        } finally {
            release()
        }
    }

    private fun assertPlaysToItsEnd(uri: Uri) {
        val done = CountDownLatch(1)
        var error: PlaybackException? = null
        lateinit var player: ExoPlayer
        instrumentation.runOnMainSync {
            player = ExoPlayer.Builder(context).build().apply {
                volume = 0f
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) done.countDown() }
                    override fun onPlayerError(e: PlaybackException) { error = e; done.countDown() }
                })
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
                play()
            }
        }
        val ended = done.await(10, TimeUnit.SECONDS)
        instrumentation.runOnMainSync(player::release)
        assertNull(error)
        assertEquals("ended", true, ended)
    }

    private fun editAndRead(asset: String, type: String) = runBlocking {
        val uri = songs.add(asset, type)
        val before = row(uri)
        val editor = TagEditor(files, workDir)
        var seen = files.generations(listOf("$uri"))
        val edit = TagEdit("Töne ♪", "日本語", "Editing test", trackNumber = "7", year = "2021", genre = "Jazz", cover = CoverEdit.Replace(cover()))
        assertEquals(EditResult(changed = listOf("$uri")), editor.edit(listOf(EditedSong("$uri", "")), edit))
        files.awaitScan(seen)
        assertEquals(listOf(before[0], "Töne ♪", "日本語", "Editing test", "7", "2021", "Jazz", before[7]), row(uri))
        assertNotNull(picture(uri))
        assertPlaysToItsEnd(uri)

        // And shorter again, without a cover.
        seen = files.generations(listOf("$uri"))
        val size = files.open("$uri").use { it.size }
        editor.edit(listOf(EditedSong("$uri", "")), TagEdit(title = "B", cover = CoverEdit.Remove))
        files.awaitScan(seen)
        assertEquals("B", row(uri)[1])
        assertNull(picture(uri))
        assertEquals("the end of the old file is gone", true, files.open("$uri").use { it.size } < size)
        assertPlaysToItsEnd(uri)
        assertEquals(emptyList<EditedSong>(), editor.interrupted())
        println("$asset ${before[7]}")
    }

    @Test fun mp3() = editAndRead("tone.mp3", "audio/mpeg")
    @Test fun flac() = editAndRead("tone.flac", "audio/flac")
    @Test fun m4a_indexFirst() = editAndRead("tone-index-first.m4a", "audio/mp4")
    @Test fun m4a_indexLast() = editAndRead("tone-index-last.m4a", "audio/mp4")
}
