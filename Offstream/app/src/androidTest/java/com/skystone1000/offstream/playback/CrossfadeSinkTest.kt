package com.skystone1000.offstream.playback

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.test.platform.app.InstrumentationRegistry
import com.skystone1000.offstream.userdata.StoredItem
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.AfterClass
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

/** Plays tones over their song changes and looks at the sound that reaches Android. All players run side by side. */
@androidx.annotation.OptIn(UnstableApi::class)
class CrossfadeSinkTest {
    @Test fun fade_keepsTheLoudness() = result("fade") {
        assertSeconds(15.0)
        assertLoudness(1..149, 0.5)
        assertNoClick()
        assertTrue("both are heard halfway", level(440, 5.9, 6.1) > 0.3 && level(880, 5.9, 6.1) > 0.3)
        assertEquals("the old one is gone after 6 s", 0.0, level(440, 9.1, 9.5), 0.01)
        assertEquals(listOf("a", "b"), songs)
        assertTrue("$changedAt", changedAt[1] in 2_500..4_500)
    }

    /** To the byte. Only at the start, any player may begin one MP3 frame earlier or later. */
    @Test fun off_changesNothing() {
        val (plain, off) = listOf("plain", "off").map { recordings.getValue(it).bytes() }
        val frame = MP3_FRAME * 4 // Two channels of two bytes.
        val ahead = off.size - plain.size
        assertTrue("$ahead", ahead in listOf(0, -frame, frame))
        // The first frame after a jump sounds different, because the one before it is missing.
        assertArrayEquals(plain.copyOfRange(2 * frame, plain.size), off.copyOfRange(2 * frame + ahead, off.size))
        assertEquals(1, recordings.getValue("off").parts.size)
    }

    /**
     * Exactly what a player without the sink makes of it: no overlap, and nothing between the songs. Only the start
     * differs: after a jump into a song, that player also cuts off what the encoder added at its beginning. And any
     * player may start one MP3 frame earlier or later, so the two can be a frame further apart.
     */
    @Test fun album_playsOn() = result("album") {
        assertSeconds(11.0)
        val plain = recordings.getValue("plain").main.left
        val album = main.left
        val ahead = (-2..1).map { ENCODER_DELAY + it * MP3_FRAME }.firstOrNull { d -> (2 * MP3_FRAME until 3 * MP3_FRAME).all { album[it + d] == plain[it] } }
        assertNotNull("the same from the third frame on: ${plain.size} ${album.size}", ahead)
        val end = minOf(plain.size, album.size - ahead!!)
        assertTrue("$end", end > 10.9 * 44_100)
        assertArrayEquals(plain.copyOfRange(2 * MP3_FRAME, end), album.copyOfRange(2 * MP3_FRAME + ahead, end + ahead), 0f)
    }

    @Test fun otherFormat_keepsItsPitch() = result("format") {
        assertEquals("the output isn't opened again", 1, parts.size)
        assertSeconds(12.0)
        assertLoudness(1..118, 0.5)
        assertNoClick()
        assertEquals(0.5, level(880, 7.0, 11.0), 0.005)
    }

    @Test fun otherFormat_withoutAFade_isPlayedAsItIs() = result("video") {
        assertEquals(listOf(44_100 to 2, 48_000 to 1), parts.map { it.rate to it.channels })
        assertEquals(3.0, parts[0].seconds, 0.02)
        assertEquals(6.0, parts[1].seconds, 0.02)
    }

    @Test fun queueChanged_beforeTheFade() = result("replaced") {
        assertEquals(listOf("a", "c"), songs)
        assertEquals("the removed song isn't heard", 0.0, loudest(880), 0.01)
        assertTrue(level(660, seconds - 2, seconds - 1) > 0.49)
        assertTrue("it faded", level(660, seconds - 9, seconds - 8.5) > 0.1)
    }

    @Test fun pauseAndSpeed_duringTheFade() = result("paused") {
        assertNoClick()
        assertEquals(listOf("a", "b"), songs)
        assertEquals("the old one is gone", 0.0, level(440, seconds - 1.5, seconds - 0.5), 0.01)
    }

    @Test fun goingBack_duringTheFade() = result("back") {
        assertEquals(listOf("a", "b", "a"), songs)
        assertEquals("only the first song is heard again", 0.0, level(880, seconds - 1.5, seconds - 0.5), 0.01)
        assertEquals(0.5, level(440, seconds - 1.5, seconds - 0.5), 0.01)
    }

    @Test fun endOfTrack_stopsAtTheEnd() = result("sleep") {
        assertLoudness(1..88, 0.5)
        assertEquals(listOf("a"), songs)
        assertEquals("the next one doesn't fade in", 0.0, level(880, 3.0, 8.9), 0.001)
        // The player gives the next song's first sound to the paused output, with and without the sink.
        assertEquals(recordings.getValue("sleepPlain").seconds, seconds, 0.05)
    }

    @Test fun leveling_changesWithTheSong() = result("leveled") {
        assertEquals("before the fade", 0.5, level(440, 1.0, 2.5), 0.005)
        assertEquals("after it", MP3 / 4, level(880, 9.5, 10.5), 0.005)
        assertNoClick()
    }

    @Test fun levelingTurnedOff_isHeardSoon() = result("unleveled") {
        assertEquals(MP3 / 4, level(880, 0.5, 1.0), 0.005)
        assertEquals(MP3, level(880, 5.5, 6.5), 0.005)
        assertNoClickFrom(0.0, to = 6.5) // Android's decoder ends an MP3 with 12 ms of silence, also without the sink.
    }

    @Test fun songAddedAtTheEnd_isPlayed() = result("added") {
        assertEquals(listOf("a", "b"), songs)
        assertTrue(level(880, seconds - 2, seconds - 1) > 0.49)
        assertTrue("the first one is heard to its end: $seconds", seconds > 13)
    }

    @Test fun turnedOnWhileASongPlays_countsFromTheNextOne() = result("turnedOn") {
        assertEquals(listOf("a", "b", "c"), songs)
        assertSeconds(3.0 + 8 + 8 - 3)
        assertEquals("no fade yet", 0.0, level(880, 2.0, 2.9), 0.01)
        assertTrue("now there is one", level(880, 9.4, 9.6) > 0.3 && level(660, 9.4, 9.6) > 0.3)
        assertLoudness(1..158, 0.5)
    }

    @Test fun twoSongsInAnotherFormat_fadeIntoEachOther() = result("formats") {
        assertEquals(listOf("a", "b", "c"), songs)
        assertEquals("the output isn't opened again", 1, parts.size)
        assertSeconds(4.0 + 9 + 9 - 2 * 3)
        assertLoudness(1..158, 0.5)
        assertNoClick()
        assertEquals(0.5, level(660, 11.0, 15.0), 0.005)
    }

    @Test fun shuffled_beforeTheFade() = result("shuffled") {
        assertEquals(listOf("a", "c", "b"), songs)
        assertEquals("the song that was next isn't heard yet", 0.0, level(880, 0.0, 8.0), 0.01)
        assertTrue("it fades into the new next one", level(660, 7.0, 8.0) > 0.1)
    }

    @Test fun setToRepeat_beforeTheFade() = result("repeated") {
        assertEquals("the next song isn't heard", 0.0, loudest(880), 0.01)
        assertTrue("$seconds", seconds > 9.5)
        assertEquals(listOf("a", "a"), songs)
    }

    @Test fun aShortSong_fadesForHalfOfItself() = result("short") {
        assertEquals(listOf("a", "b", "c"), songs)
        assertSeconds(3.0 + 2 + 8 - 1 - 1)
        assertLoudness(1..108, 0.5)
        assertNoClick()
    }

    @Test fun seekingNearTheEnd_fadesWithWhatIsLeft() = result("seek") {
        assertEquals(listOf("a", "b"), songs)
        assertEquals("the second song starts within the last second", 12.5, seconds - mark, 0.52)
        assertNoClickFrom(mark)
    }

    /** One player, what it plays and what is done to it. */
    private class Scenario(
        val name: String, val items: List<MediaItem>, val seconds: Int, val startMs: Long, val withSink: Boolean = true, val level: Boolean = false,
        val steps: List<Pair<Long, Recording.(ExoPlayer) -> Unit>> = emptyList(),
    )

    private class Part(val rate: Int, val channels: Int) {
        val bytes = ByteArrayOutputStream()
        val left: FloatArray by lazy {
            val shorts = ByteBuffer.wrap(bytes.toByteArray()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            FloatArray(shorts.remaining() / channels) { shorts[it * channels] / 32_768f }
        }
        val seconds get() = left.size.toDouble() / rate
    }

    private class Recording(var crossfade: Int, var level: Boolean) {
        val parts = mutableListOf<Part>()
        val songs = mutableListOf<String>()
        val changedAt = mutableListOf<Long>()
        var error: PlaybackException? = null

        /** How much was recorded before a jump. */
        var mark = 0.0
        val main get() = parts.maxBy { it.left.size }
        val seconds get() = main.seconds

        fun bytes() = parts.map { it.bytes.toByteArray() }.fold(ByteArray(0), ByteArray::plus)

        /** How loud one tone is between two times. */
        fun level(hz: Int, from: Double, to: Double): Double {
            val w = 2 * PI * hz / main.rate
            var re = 0.0
            var im = 0.0
            val range = (from * main.rate).toInt().coerceAtLeast(0) until (to * main.rate).toInt().coerceAtMost(main.left.size)
            // A window that ends softly, so that other tones don't leak in.
            val size = range.last - range.first + 1
            for (i in range) {
                val x = main.left[i] * (1 - cos(2 * PI * (i - range.first) / size))
                re += x * cos(w * i); im += x * sin(w * i)
            }
            return 2 * hypot(re, im) / size
        }

        fun loudest(hz: Int) = (0 until (seconds * 5).toInt() - 1).maxOf { level(hz, it / 5.0, it / 5.0 + 0.2) }

        fun assertSeconds(wanted: Double) = assertEquals("length", wanted, seconds, 0.03)

        /** The same rms in every tenth of a second. Two tones of 0.5 beat, so it is measured over whole beats. */
        fun assertLoudness(tenths: IntRange, amplitude: Double) = tenths.forEach { t ->
            val from = t * main.rate / 10
            val n = main.rate / 10
            val rms = sqrt((from until from + n).sumOf { (main.left[it] * main.left[it]).toDouble() } / n)
            assertEquals("loudness at ${t / 10.0} s of $seconds", amplitude / sqrt(2.0), rms, amplitude / sqrt(2.0) * 0.02)
        }

        /** A click is a bend that no tone up to 880 Hz has. */
        fun assertNoClick() = assertNoClickFrom(0.0)

        fun assertNoClickFrom(from: Double, to: Double = seconds) {
            val limit = 2 * (2 * PI * 880 / main.rate).let { it * it } * 0.5 + 4 / 32_768.0
            val x = main.left
            val click = ((from * main.rate).toInt() + 100 until minOf(x.size, (to * main.rate).toInt())).firstOrNull { abs(x[it] - 2 * x[it - 1] + x[it - 2]) >= limit }
            if (click != null) throw AssertionError("click at ${click.toDouble() / main.rate} s of $seconds")
        }
    }

    private fun result(name: String, check: Recording.() -> Unit) = recordings.getValue(name).run {
        error?.let { throw AssertionError(name, it) }
        check()
    }

    private companion object {
        /** The encoder makes a tone of 0.5 a little quieter. */
        const val MP3 = 0.475
        const val AT_ONCE = -1L

        /** What LAME and the decoder put before the sound, in samples. */
        const val ENCODER_DELAY = 1_105
        const val MP3_FRAME = 1_152
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val folder = File(instrumentation.targetContext.filesDir, "crossfade-test")
        val recordings = mutableMapOf<String, Recording>()

        fun item(id: String, file: String, albumId: String = "al-$id", track: Int? = 1, video: Boolean = false) =
            StoredItem(id, Uri.fromFile(File(folder, file)).toString(), id, "", video).toMediaItem(albumId = albumId, trackNumber = track)

        fun tone(name: String, hz: Int, seconds: Int, rate: Int = 44_100, channels: Int = 2) {
            val data = ByteBuffer.allocate(44 + seconds * rate * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
            data.put("RIFF".toByteArray()).putInt(data.capacity() - 8).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(channels.toShort())
                .putInt(rate).putInt(rate * channels * 2).putShort((channels * 2).toShort()).putShort(16).put("data".toByteArray()).putInt(data.capacity() - 44)
            for (i in 0 until seconds * rate) {
                val sample = (0.5 * 32_767 * sin(2 * PI * hz * i / rate)).toInt().toShort()
                repeat(channels) { data.putShort(sample) }
            }
            File(folder, name).writeBytes(data.array())
        }

        fun play(scenario: Scenario, recording: Recording): ExoPlayer {
            val tee = TeeAudioProcessor(object : TeeAudioProcessor.AudioBufferSink {
                override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
                    val last = recording.parts.lastOrNull()
                    if (last == null || last.rate != sampleRateHz || last.channels != channelCount) recording.parts += Part(sampleRateHz, channelCount)
                }

                override fun handleBuffer(buffer: ByteBuffer) {
                    val bytes = ByteArray(buffer.remaining()).also(buffer::get)
                    recording.parts.last().bytes.write(bytes)
                }
            })
            val context = instrumentation.targetContext
            val factory = object : DefaultRenderersFactory(context) {
                override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink {
                    val out = DefaultAudioSink.Builder(context).setAudioProcessors(arrayOf(tee)).build()
                    return if (scenario.withSink) CrossfadeSink(out, { recording.crossfade }, { recording.level }) else out
                }
            }
            return ExoPlayer.Builder(context, factory).build().apply {
                val start = SystemClock.elapsedRealtime()
                addListener(object : Player.Listener {
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        recording.songs += mediaItem!!.mediaId
                        recording.changedAt += SystemClock.elapsedRealtime() - start
                    }

                    override fun onPlayerError(error: PlaybackException) { recording.error = error }
                })
                setMediaItems(scenario.items, 0, scenario.startMs)
                scenario.steps.filter { it.first == AT_ONCE }.forEach { (_, step) -> recording.step(this) }
                prepare()
                play()
            }
        }

        @BeforeClass @JvmStatic fun record() {
            folder.mkdirs()
            for (name in listOf("part1.mp3", "part2.mp3", "quieter.mp3")) {
                instrumentation.context.assets.open(name).use { from -> File(folder, name).outputStream().use(from::copyTo) }
            }
            tone("a12.wav", 440, 12); tone("b12.wav", 880, 12); tone("b2.wav", 880, 2); tone("b8.wav", 880, 8); tone("c8.wav", 660, 8); tone("c12.wav", 660, 12)
            tone("mono6.wav", 880, 6, rate = 48_000, channels = 1); tone("mono9.wav", 880, 9, rate = 48_000, channels = 1); tone("monoC9.wav", 660, 9, rate = 48_000, channels = 1)
            val a = item("a", "a12.wav")
            val b = item("b", "b12.wav")
            val halves = listOf(item("a", "part1.mp3", "album", 1), item("b", "part2.mp3", "album", 2))
            val scenarios = listOf(
                Scenario("fade", listOf(a, b), 6, 3_000),
                Scenario("plain", halves, 0, 5_000, withSink = false),
                Scenario("off", halves, 0, 5_000),
                Scenario("album", halves, 6, 5_000),
                Scenario("format", listOf(a, item("b", "mono9.wav")), 3, 6_000),
                Scenario("formats", listOf(a, item("b", "mono9.wav"), item("c", "monoC9.wav")), 3, 8_000),
                Scenario("shuffled", listOf(a, b, item("c", "c12.wav")), 4, 3_000, steps = listOf(2_000L to { it.setShuffleOrder(DefaultShuffleOrder(intArrayOf(0, 2, 1), 0)); it.shuffleModeEnabled = true })),
                Scenario("repeated", listOf(a, b), 4, 3_000, steps = listOf(2_000L to { it.repeatMode = Player.REPEAT_MODE_ONE }, 10_500L to { it.pause() })),
                Scenario("video", listOf(a, item("b", "mono6.wav", video = true)), 6, 9_000),
                Scenario("replaced", listOf(a, b), 6, 3_000, steps = listOf(2_000L to { it.replaceMediaItem(1, item("c", "c12.wav")) })),
                Scenario("paused", listOf(a, b), 6, 4_000, steps = listOf(3_500L to { it.pause() }, 4_500L to { it.play() }, 5_000L to { it.playbackParameters = PlaybackParameters(1.5f) })),
                Scenario("back", listOf(a, b), 6, 4_000, steps = listOf(4_000L to { it.seekTo(0, 4_000) }, 5_000L to { it.pauseAtEndOfMediaItems = true })),
                Scenario("sleep", listOf(a, b), 6, 3_000, steps = listOf(AT_ONCE to { it.pauseAtEndOfMediaItems = true })),
                Scenario("sleepPlain", listOf(a, b), 0, 3_000, withSink = false, steps = listOf(AT_ONCE to { it.pauseAtEndOfMediaItems = true })),
                Scenario("leveled", listOf(a, item("b", "quieter.mp3")), 4, 5_000, level = true),
                Scenario("unleveled", listOf(item("b", "quieter.mp3")), 6, 1_000, level = true, steps = listOf(2_500L to { level = false })),
                Scenario("added", listOf(a), 6, 3_000, steps = listOf(6_000L to { it.addMediaItem(b) })),
                Scenario("turnedOn", listOf(a, item("b", "b8.wav"), item("c", "c8.wav")), 0, 9_000, steps = listOf(1_000L to { crossfade = 3 })),
                Scenario("short", listOf(a, item("b", "b2.wav"), item("c", "c8.wav")), 6, 9_000),
                Scenario("seek", listOf(a, b), 6, 0, steps = listOf(1_000L to { mark = (parts.lastOrNull()?.bytes?.size() ?: 0) / 4.0 / 44_100; it.seekTo(0, 11_000) })),
            )
            val players = mutableMapOf<String, ExoPlayer>()
            instrumentation.runOnMainSync {
                for (scenario in scenarios) players[scenario.name] = play(scenario, recordings.getOrPut(scenario.name) { Recording(scenario.seconds, scenario.level) })
            }
            val start = SystemClock.elapsedRealtime()
            val steps = scenarios.flatMap { s -> s.steps.filter { it.first != AT_ONCE }.map { (at, step) -> Triple(at, s.name, step) } }.sortedBy { it.first }.toMutableList()
            var playing = true
            while (playing && SystemClock.elapsedRealtime() - start < 40_000) {
                Thread.sleep(50)
                instrumentation.runOnMainSync {
                    while (steps.isNotEmpty() && SystemClock.elapsedRealtime() - start >= steps.first().first) {
                        val (_, name, step) = steps.removeAt(0)
                        recordings.getValue(name).step(players.getValue(name))
                    }
                    playing = steps.isNotEmpty() || players.values.any { it.playbackState != Player.STATE_ENDED && it.playbackState != Player.STATE_IDLE && it.playWhenReady }
                }
            }
            instrumentation.runOnMainSync { players.values.forEach { it.release() } }
            Thread.sleep(200)
        }

        @AfterClass @JvmStatic fun cleanUp() { folder.deleteRecursively() }
    }
}
