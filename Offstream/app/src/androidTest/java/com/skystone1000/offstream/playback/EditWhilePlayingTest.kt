package com.skystone1000.offstream.playback

import android.content.ComponentName
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.graphics.Color
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.skystone1000.offstream.OffstreamApplication
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.media.TestSongs
import com.skystone1000.offstream.media.requiredPermissions
import com.skystone1000.offstream.media.tags.TagEdit
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** What the player makes of songs whose files change, or that turn out to be damaged. The songs are 8 seconds long. */
class EditWhilePlayingTest {
    @get:Rule val songs = TestSongs()
    private val app = ApplicationProvider.getApplicationContext<OffstreamApplication>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var player: MediaController
    private val jumps = CopyOnWriteArrayList<Int>()

    @Before fun connect() {
        requiredPermissions(android.os.Build.VERSION.SDK_INT).forEach { instrumentation.uiAutomation.grantRuntimePermission(app.packageName, it) }
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        player = onMain { MediaController.Builder(app, token).buildAsync() }.get(10, TimeUnit.SECONDS)
        onMain {
            player.addListener(object : Player.Listener {
                override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
                    jumps += reason
                }
            })
        }
    }

    @After fun disconnect() = onMain { player.stop(); player.clearMediaItems(); player.release() }

    private fun track(uri: Uri) = Track("t${uri.lastPathSegment}", "Test", listOf("ar0"), "Test", "al${uri.lastPathSegment}", Color.Black, 8_000, uri = "$uri", mimeType = "audio/mpeg")
    private fun song() = track(songs.add("part1.mp3", "audio/mpeg"))

    private fun play(vararg tracks: Track) {
        onMain { player.setMediaItems(tracks.map { it.toMediaItem() }); player.prepare(); player.play() }
        waitUntil { onMain { player.isPlaying } }
    }

    private fun at(ms: Long) = waitUntil { onMain { player.currentPosition } >= ms }
    private fun plays(track: Track) = app.container.userData.data.value?.playCounts?.get(track.id) ?: 0

    @Test fun theSongThatPlays_goesOnWhereItWas_andCountsOnce() {
        val song = song()
        play(song)
        at(4_500) // From half of it on, it counts.
        app.container.editing.save(listOf(song), TagEdit(title = "A much longer title than before"))
        waitUntil { jumps.isNotEmpty() }
        assertTrue("${onMain { player.currentPosition }}", onMain { player.currentPosition } in 4_400..6_500)
        assertEquals(1, onMain { player.mediaItemCount })
        onMain { player.seekTo(0) }
        waitUntil { onMain { player.playbackState } == Player.STATE_ENDED }
        waitUntil { plays(song) > 0 }
        Thread.sleep(300)
        assertEquals(1, plays(song))
    }

    /** The player loads a few songs ahead. A short jump makes it drop them. */
    @Test fun theSongAfterTheNext_isReadAgainToo() {
        val (a, b, c) = List(3) { song() }
        play(a, b, c)
        at(2_000)
        app.container.editing.save(listOf(c), TagEdit(title = "New"))
        waitUntil { jumps.isNotEmpty() }
        assertEquals(listOf(Player.DISCONTINUITY_REASON_SEEK), jumps.toList())
        assertEquals(a.id, onMain { player.currentMediaItem?.mediaId })
    }

    @Test fun aSongFarBehind_doesntDisturbTheOneThatPlays() {
        val tracks = List(3) { song() }
        play(tracks[0], tracks[1])
        at(1_000)
        app.container.editing.save(listOf(tracks[2]), TagEdit(title = "New"))
        Thread.sleep(2_500)
        assertEquals(emptyList<Int>(), jumps.toList())
    }

    /** Android's decoder makes no sound from it. With a crossfade, the one that plays fades into the song after it. */
    @Test fun aDamagedNextSong_isPassedOver() {
        val good = songs.asset("tone-index-first.m4a")
        val start = String(good, Charsets.ISO_8859_1).indexOf("mdat") + 4
        val bad = good.copyOf(start) + Random(1).nextBytes(good.size - start)
        val (a, c) = List(2) { song() }
        play(a, track(songs.add("bad.m4a", "audio/mp4", bad)), c)
        val from = SystemClock.elapsedRealtime()
        waitUntil { onMain { player.currentMediaItem?.mediaId } == c.id }
        assertTrue("half of a song is heard at least", SystemClock.elapsedRealtime() - from > 3_500)
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun waitUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Waited too long" }
            Thread.sleep(50)
        }
    }
}
