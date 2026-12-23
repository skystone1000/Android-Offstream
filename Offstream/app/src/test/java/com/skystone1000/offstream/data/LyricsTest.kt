package com.skystone1000.offstream.data

import com.skystone1000.offstream.data.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsTest {
    private fun synced(text: String): List<Pair<Long, String>> {
        val lyrics = parseLyrics(text)!!
        assertTrue(lyrics.synced)
        return lyrics.lines.map { it.timeMs to it.text }
    }

    @Test fun times_areSorted_andHeadersLeftOut() =
        assertEquals(listOf(2_000L to "One", 6_500L to "Two"), synced("[ti:X]\r\n[00:06.50]Two\r\n[00:02.00]One"))

    @Test fun severalTimesOnALine_repeatIt() =
        assertEquals(listOf(1_000L to "Chorus", 61_500L to "Chorus"), synced("[00:01.00][01:01.5]Chorus"))

    @Test fun offset_movesTheLines_butNeverBelowZero() {
        assertEquals(listOf(1_500L to "One"), synced("[offset:+500]\n[00:02.00]One"))
        assertEquals(listOf(2_500L to "One"), synced("[offset:-500]\n[00:02.00]One"))
        assertEquals(listOf(0L to "A"), synced("[00:00.20]A\n[offset:900]"))
    }

    @Test fun wordTimes_areRemoved() =
        assertEquals(listOf(1_000L to "Word by word"), synced("[00:01.00]<00:01.00>Word <00:01.50>by word"))

    @Test fun otherTimeStyles_work() =
        assertEquals(listOf(1_234L to "A", 62_000L to "B", 63_120L to "C"), synced("[0:01.234]A\n[1:02]B\n[01:03:12]C"))

    @Test fun textThatLooksLikeATag_staysInTheLine() =
        assertEquals(listOf(1_000L to "[Chorus] <3 you"), synced("[00:01.00][Chorus] <3 you"))

    @Test fun aLineWithoutATime_amongTimes_isLeftOut() =
        assertEquals(listOf(1_000L to "One"), synced("Made by hand\n[00:01.00]One"))

    @Test fun absurdTimes_dontCrash() {
        assertFalse(parseLyrics("[99999999999999999999:00.00]Later")!!.synced)
        assertEquals(listOf(1_000L to "A"), synced("[offset:99999999999999999999]\n[00:01.00]A"))
    }

    @Test fun withoutTimes_theTextStaysAsItIs() {
        val lyrics = parseLyrics("\nPlain\r\n\r\nwords\n\n")!!
        assertFalse(lyrics.synced)
        assertEquals(listOf("Plain", "", "words"), lyrics.lines.map { it.text })
        assertEquals("a heading isn't a tag", listOf("[Chorus]", "La"), parseLyrics("[Chorus]\nLa")!!.lines.map { it.text })
    }

    @Test fun nothingToRead_givesNoLyrics() = listOf("", "  \n ", "[ti:X]", "[00:01.00]", "[00:01.00] \n[00:02.00]").forEach { assertNull("for '$it'", parseLyrics(it)) }

    @Test fun decodeText_readsTheUsualEncodings() {
        val text = "caf\u00E9 \u4F60"
        fun bytes(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }
        assertEquals(text, decodeText(text.toByteArray()))
        assertEquals(text, decodeText(bytes(0xEF, 0xBB, 0xBF) + text.toByteArray()))
        assertEquals(text, decodeText(bytes(0xFF, 0xFE) + text.toByteArray(Charsets.UTF_16LE)))
        assertEquals(text, decodeText(bytes(0xFE, 0xFF) + text.toByteArray(Charsets.UTF_16BE)))
        assertEquals("caf\u00E9 \u2019", decodeText(bytes('c'.code, 'a'.code, 'f'.code, 0xE9, ' '.code, 0x92)))
        assertEquals("", decodeText(ByteArray(0)))
    }

    @Test fun decodeText_recognisesUtf16WithoutAMark() {
        val text = "[00:01.00]caf\u00E9 \u4F60\n[00:02.00]One"
        assertEquals(text, decodeText(text.toByteArray(Charsets.UTF_16LE)))
        assertEquals(text, decodeText(text.toByteArray(Charsets.UTF_16BE)))
    }

    @Test fun decodeText_oneBadByte_doesNotSpoilTheRest() =
        assertEquals("caf\u00E9 \uFFFD na\u00EFve", decodeText("caf\u00E9 ".toByteArray() + 0xE9.toByte() + " na\u00EFve".toByteArray()))

    @Test fun decodeText_whatItCannotRead_isNotShown() {
        for ((charset, text) in listOf("GBK" to "[00:01.00]\u4F60\u597D\u4E16\u754C", "windows-1251" to "[00:01.00]\u041F\u0440\u0438\u0432\u0435\u0442", "Shift_JIS" to "[00:01.00]\u3053\u3093\u306B\u3061\u306F")) {
            assertEquals(charset, "", decodeText(text.toByteArray(charset(charset))))
        }
        assertEquals("a file that isn't text", "", decodeText(ByteArray(300) { (it % 7).toByte() }))
        assertEquals("a stray end mark", "One line", decodeText("One line\u0000".toByteArray()))
    }

    @Test fun shareText_namesTheSong_andItsArtistWhenKnown() {
        assertEquals("One\nTwo\n\n“Song” by Artist", shareText(listOf("One", "Two"), "Song", "Artist"))
        assertEquals("One\n\n“Song”", shareText(listOf("One"), "Song", "Unknown artist"))
    }

    @Test fun toggleLine_keepsOneBlockOfAtMostFive() {
        assertEquals(3..3, toggleLine(null, 3))
        assertEquals(3..4, toggleLine(3..3, 4))
        assertEquals(2..3, toggleLine(3..3, 2))
        assertEquals("the last one goes", 3..4, toggleLine(3..5, 5))
        assertEquals("the first one goes", 4..5, toggleLine(3..5, 3))
        assertNull(toggleLine(3..3, 3))
        assertEquals("inside: starts over", 4..4, toggleLine(3..5, 4))
        assertEquals("not a neighbour: starts over", 9..9, toggleLine(3..4, 9))
        assertEquals("a sixth line: starts over", 8..8, toggleLine(3..7, 8))
    }

    @Test fun currentLine_isTheLastOneThatHasStarted() {
        val lines = listOf(LyricLine(1_000, "A"), LyricLine(2_000, "B"))
        assertEquals(listOf(-1, 0, 0, 1), listOf(0L, 1_000L, 1_999L, 9_000L).map { currentLineIndex(lines, it) })
    }
}
