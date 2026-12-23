package com.skystone1000.offstream.media

import androidx.annotation.OptIn
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.metadata.id3.InternalFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(UnstableApi::class)
class TagsTest {
    private val nul = byteArrayOf(0)
    private fun uslt(encoding: Int, body: ByteArray) = BinaryFrame("USLT", byteArrayOf(encoding.toByte()) + "eng".toByteArray() + body)
    private fun text(id: String, value: String, description: String? = null) = TextInformationFrame(id, description, listOf(value))
    private fun lyrics(vararg tags: Metadata.Entry) = lyricsIn(tags.toList())
    private fun gain(vararg tags: Metadata.Entry) = replayGainDb(tags.toList())

    @Test fun uslt_isReadInEveryEncoding() {
        val bomLe = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
        assertEquals("caf\u00E9", lyrics(uslt(0, nul + "caf\u00E9".toByteArray(Charsets.ISO_8859_1))))
        assertEquals("caf\u00E9", lyrics(uslt(3, "about".toByteArray() + nul + "caf\u00E9".toByteArray())))
        // "Ā" holds a zero byte that isn't the end of the description.
        assertEquals("\u0100x", lyrics(uslt(1, bomLe + "\u0100d".toByteArray(Charsets.UTF_16LE) + nul + nul + bomLe + "\u0100x".toByteArray(Charsets.UTF_16LE))))
        assertEquals("\u0100x", lyrics(uslt(2, nul + nul + "\u0100x".toByteArray(Charsets.UTF_16BE))))
    }

    @Test fun uslt_cutOff_givesNothing() {
        for (size in 0..4) assertNull("$size bytes", lyrics(BinaryFrame("USLT", ByteArray(size))))
        assertNull("no end of the description", lyrics(uslt(1, byteArrayOf(65))))
        assertNull("an unknown encoding", lyrics(uslt(9, nul + "x".toByteArray())))
    }

    @Test fun otherShapes_areRead() {
        assertEquals("a", lyrics(text("USLT", "a")))
        for (name in listOf("USLT", "lyrics", "UnsyncedLyrics")) assertEquals("a", lyrics(text("TXXX", "a", name)))
        for (name in listOf("LYRICS", "unsyncedlyrics", "SYNCEDLYRICS")) assertEquals("a", lyrics(VorbisComment(name, "a")))
        assertNull(lyrics(text("TIT2", "a"), text("TXXX", "b", "COMMENT"), VorbisComment("TITLE", "c")))
    }

    @Test fun lyricsWithTimes_winOverPlainOnes_andBlankOnesNever() {
        val timed = "[00:01.00]One"
        assertEquals(timed, lyrics(VorbisComment("LYRICS", "One"), VorbisComment("SYNCEDLYRICS", timed)))
        assertEquals("One", lyrics(VorbisComment("LYRICS", " "), VorbisComment("UNSYNCEDLYRICS", "One")))
    }

    @Test fun trackGain_isReadFromEveryShape() {
        assertEquals(-7.3f, gain(text("TXXX", "-7.30 dB", "replaygain_track_gain"))!!, 0.001f)
        assertEquals(-7.3f, gain(VorbisComment("REPLAYGAIN_TRACK_GAIN", "-7.3"))!!, 0.001f)
        assertEquals(3f, gain(InternalFrame("com.apple.iTunes", "REPLAYGAIN_TRACK_GAIN", "+3.00 dB"))!!, 0.001f)
    }

    @Test fun trackGain_winsOverAlbumGain() {
        val album = VorbisComment("REPLAYGAIN_ALBUM_GAIN", "-9 dB")
        assertEquals(-2f, gain(album, VorbisComment("REPLAYGAIN_TRACK_GAIN", "-2 dB"))!!, 0.001f)
        assertEquals(-9f, gain(album)!!, 0.001f)
        assertEquals("a broken one doesn't count", -9f, gain(VorbisComment("REPLAYGAIN_TRACK_GAIN", "loud"), album)!!, 0.001f)
    }

    /** Opus counts in 1/256 dB, from a loudness 5 dB below ReplayGain's. */
    @Test fun opusGain_isConverted() = assertEquals(3f, gain(VorbisComment("R128_TRACK_GAIN", "-512"))!!, 0.001f)

    @Test fun nonsense_givesNoGain() {
        for (value in listOf("abc", "", "NaN", "Infinity", "dB")) assertNull(value, gain(VorbisComment("REPLAYGAIN_TRACK_GAIN", value)))
        assertNull(gain())
    }
}
