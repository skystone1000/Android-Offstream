package com.example.musify.media

import android.content.ContentValues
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
import com.example.musify.media.tags.CoverEdit
import com.example.musify.media.tags.EditResult
import com.example.musify.media.tags.EditedSong
import com.example.musify.media.tags.MediaSongFiles
import com.example.musify.media.tags.TagEdit
import com.example.musify.media.tags.TagEditor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Edits songs of its own in the phone's library. Android asks nothing for files that an app made itself. */
@RunWith(AndroidJUnit4::class)
class TagEditingTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val resolver = context.contentResolver
    private val workDir = File(context.filesDir, "edit-test")
    private val files = MediaSongFiles(resolver, workDir)
    private val songs = ArrayList<Uri>()

    @After fun tearDown() {
        songs.forEach { resolver.delete(it, null, null) }
        workDir.deleteRecursively()
    }

    private fun song(asset: String, type: String): Uri {
        val values = ContentValues().apply {
            put(Media.DISPLAY_NAME, "edit-test-${System.nanoTime()}.${asset.substringAfterLast('.')}")
            put(Media.MIME_TYPE, type)
            put(Media.RELATIVE_PATH, "Music/MusifyTest")
            put(Media.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(Media.EXTERNAL_CONTENT_URI, values)).also(songs::add)
        resolver.openOutputStream(uri)!!.use { out -> instrumentation.context.assets.open(asset).use { it.copyTo(out) } }
        resolver.update(uri, ContentValues().apply { put(Media.IS_PENDING, 0) }, null, null)
        return uri
    }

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
        val uri = song(asset, type)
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
        val size = files.size("$uri")
        editor.edit(listOf(EditedSong("$uri", "")), TagEdit(title = "B", cover = CoverEdit.Remove))
        files.awaitScan(seen)
        assertEquals("B", row(uri)[1])
        assertNull(picture(uri))
        assertEquals("the end of the old file is gone", true, files.size("$uri") < size)
        assertPlaysToItsEnd(uri)
        assertEquals(emptyList<EditedSong>(), editor.interrupted())
        println("$asset ${before[7]}")
    }

    @Test fun mp3() = editAndRead("tone.mp3", "audio/mpeg")
    @Test fun flac() = editAndRead("tone.flac", "audio/flac")
    @Test fun m4a_indexFirst() = editAndRead("tone-index-first.m4a", "audio/mp4")
    @Test fun m4a_indexLast() = editAndRead("tone-index-last.m4a", "audio/mp4")
}
