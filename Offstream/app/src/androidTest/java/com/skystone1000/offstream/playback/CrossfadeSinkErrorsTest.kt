package com.skystone1000.offstream.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SinglePeriodTimeline
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import org.junit.Assert.assertThrows
import org.junit.Test

/** The player only expects some kinds of errors from each call. Any other ends the app instead of the song. */
@OptIn(UnstableApi::class)
class CrossfadeSinkErrorsTest {
    private val stereo = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_RAW).setPcmEncoding(C.ENCODING_PCM_16BIT).setChannelCount(2).setSampleRate(44_100).build()
    private var isFull = false
    private var error: Exception? = null

    /** An output that takes everything, nothing, or fails. */
    private val out = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AudioSink::class.java)) { _, method, args ->
        when (method.name) {
            "configure" -> error?.let { throw it }
            "handleBuffer" -> {
                error?.let { throw it }
                if (!isFull) (args[0] as ByteBuffer).let { it.position(it.limit()) }
                !isFull
            }
            "getCurrentPositionUs" -> 0L
            "hasPendingData", "isEnded" -> false
            else -> null
        }
    } as AudioSink
    private val sink = CrossfadeSink(out, seconds = { 6 }, level = { false })

    private fun config(id: String, format: Format, type: Int = MediaMetadata.MEDIA_TYPE_MUSIC): AudioSink.AudioSinkConfig {
        val item = MediaItem.Builder().setMediaId(id).setMediaMetadata(MediaMetadata.Builder().setMediaType(type).build()).build()
        val timeline = SinglePeriodTimeline(60_000_000, true, false, false, null, item)
        return AudioSink.AudioSinkConfig.Builder(format).setTimeline(timeline).setMediaPeriodId(MediaSource.MediaPeriodId(timeline.getUidOfPeriod(0))).build()
    }

    private fun sound() = ByteBuffer.allocateDirect(4_096)

    @Test fun theOutputCantBeOpened_atTheEnd() {
        isFull = true
        sink.configure(config("a", stereo))
        sink.handleBuffer(sound(), 0, 1)
        error = AudioSink.InitializationException(0, 44_100, 0, 0, C.ENCODING_PCM_16BIT, stereo, false, null)
        assertThrows(IllegalStateException::class.java) { sink.playToEndOfStream() }
    }

    /** Asking for the position does the same work, and may find the error first. */
    @Test fun theOutputCantBeOpened_whileThePositionIsAsked() {
        isFull = true
        sink.configure(config("a", stereo))
        sink.handleBuffer(sound(), 0, 1)
        error = AudioSink.InitializationException(0, 44_100, 0, 0, C.ENCODING_PCM_16BIT, stereo, false, null)
        sink.getCurrentPositionUs(false)
        error = null
        assertThrows(IllegalStateException::class.java) { sink.playToEndOfStream() }
    }

    @Test fun theOutputDoesntKnowTheNextFormat() {
        sink.configure(config("a", stereo))
        sink.handleBuffer(sound(), 0, 1)
        val mono = stereo.buildUpon().setChannelCount(1).build()
        sink.configure(config("b", mono, MediaMetadata.MEDIA_TYPE_VIDEO))
        error = AudioSink.ConfigurationException("not this one", mono)
        assertThrows(IllegalStateException::class.java) { sink.handleBuffer(sound(), 30_000, 1) }
    }
}
