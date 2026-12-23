package com.skystone1000.offstream.media

import com.skystone1000.offstream.userdata.PhoneFiles
import com.skystone1000.offstream.userdata.StoredFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uTest {
    private fun parse(text: String) = parseM3u(text.encodeToByteArray())

    private fun phone(vararg paths: String) = PhoneFiles(
        "1", paths.withIndex().associate { (i, path) -> (if (path.endsWith(".mp4")) "v$i" else "t$i") to StoredFile(path.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }, path.substringAfterLast('/'), "Title $i", "Artist", 200_000) },
        emptyMap(),
    )

    @Test fun details_belongToTheNextPath() = assertEquals(
        listOf(M3uEntry("a.mp3", "Remix - Rain", "Kasbo", 215_000), M3uEntry("b.mp3"), M3uEntry("c.mp3", "Only a title")),
        parse("#EXTM3U\r\n#PLAYLIST:Road\r\n\r\n#EXTINF:215,Kasbo - Remix - Rain\r\n#EXTGRP:x\r\na.mp3\r\n  b.mp3  \r\n#EXTINF:-1,Only a title\r\nc.mp3"),
    )

    @Test fun lengths() {
        assertEquals(1_500L, parse("#EXTINF:1.5,x\na").single().durationMs)
        assertEquals(20_000L, parse("#EXTINF:20 group=\"x\",x\na").single().durationMs)
        for (odd in listOf("", "abc,x", "NaN,x", "1e999,x", "-5,x")) assertEquals(odd, 0L, parse("#EXTINF:$odd\na").single().durationMs)
    }

    @Test fun byteOrderMark_isNotPartOfThePath() = assertEquals(listOf("a.mp3"), parse("\uFEFFa.mp3").map { it.path })

    @Test fun oldEncoding() = assertEquals("Café – 1.mp3", parseM3u(byteArrayOf(0x43, 0x61, 0x66, 0xE9.toByte(), 0x20, 0x96.toByte()) + " 1.mp3".encodeToByteArray()).single().path)

    @Test fun emptyFile() = assertEquals(emptyList<M3uEntry>(), parse(""))

    @Test fun relativePaths_startAtThePlaylist() {
        val phone = phone("Music/Rock/a.mp3", "Music/Lists/a.mp3", "a.mp3")
        assertEquals("t0", phone.findPath("../Rock/a.mp3", "Music/Lists/"))
        assertEquals("t1", phone.findPath("a.mp3", "Music/Lists/"))
        assertEquals("t1", phone.findPath("./x/../a.mp3", "Music/Lists/"))
        assertEquals("t2", phone.findPath("a.mp3", ""))
    }

    @Test fun pathsOfOtherDevices_fitFromTheEnd() {
        val phone = phone("Music/Rock/a.mp3", "Music/Pop/a.mp3", "Music/Rock/a b.mp3", "Movies/clip.mp4")
        for (path in listOf("/storage/emulated/0/Music/Rock/a.mp3", "D:\\Music\\Rock\\a.mp3", "/home/me/music/ROCK/A.mp3", "..\\..\\Rock\\a.mp3")) {
            assertEquals(path, "t0", phone.findPath(path, "Music/Lists/"))
        }
        assertEquals("t2", phone.findPath("file:///x/Music/Rock/a%20b.mp3", null))
        assertEquals("t2", phone.findPath("Rock/a%20b.mp3", null))
        assertEquals("v3", phone.findPath("/x/clip.mp4", null))
    }

    @Test fun onlyWhenItIsClear() {
        val phone = phone("Music/Rock/a.mp3", "Music/Pop/a.mp3", "Music/Pop/only.mp3")
        assertNull(phone.findPath("/x/a.mp3", null))
        assertNull(phone.findPath("a.mp3", "Lists/"))
        assertEquals("t1", phone.findPath("/x/a.mp3", null, M3uEntry("", "Title 1")))
        assertEquals("t2", phone.findPath("only.mp3", "Lists/"))
        for (other in listOf("https://example.com/only.mp3", "content://x/only.mp3", "gone.mp3", "", "/", "..")) assertNull(other, phone.findPath(other, "Music/Pop/"))
    }

    /** One of them on a memory card: it doesn't matter which one plays. */
    @Test fun twoCopies_areEquallyGood() {
        val file = StoredFile("Music/", "a.mp3", "A", "B", 1_000)
        assertEquals("t1", PhoneFiles("1", mapOf("t1" to file, "t2" to file), emptyMap()).findPath("/storage/1234-5678/Music/a.mp3", null))
    }

    /** A Mac writes é as e and an accent. */
    @Test fun accents_canBeWrittenInTwoWays() = assertEquals("t0", phone("Music/Caf\u00e9.mp3").findPath("Music/Cafe\u0301.mp3", null))

    @Test fun aPercentSign_canBePartOfTheName() {
        val phone = phone("Music/100% me.mp3", "Music/50%25.mp3")
        assertEquals("t0", phone.findPath("Music/100% me.mp3", null))
        assertEquals("t1", phone.findPath("Music/50%25.mp3", null))
    }

    @Test fun writtenAndRead_areTheSameSongs() {
        val names = listOf("Ünïcode ♪ 日本語.mp3", "#1 hit.mp3", "a, b - c.mp3", "100%20.mp3")
        val phone = phone(*names.map { "Music/$it" }.toTypedArray())
        val entries = names.map { M3uEntry("/storage/emulated/0/Music/$it", "Two\nlines", "Artist", 200_400) } + M3uEntry("#2.mp3")
        val text = writeM3u("Road\n#EXTM3U", entries)
        assertTrue(text, text.startsWith("#EXTM3U\n#PLAYLIST:Road #EXTM3U\n#EXTINF:200,Artist - Two lines\n/storage/emulated/0/Music/Ünïcode ♪ 日本語.mp3\n"))
        val read = parse(text)
        assertEquals(listOf("t0", "t1", "t2", "t3", null), read.map { phone.findPath(it.path, "Lists/", it) })
        assertEquals("Two lines", read.first().title)
    }

    @Test fun aLargeLibrary_isFast() {
        val phone = phone(*Array(10_000) { "Music/Album ${it / 12}/${it % 12}.mp3" })
        val list = parse((0 until 10_000).joinToString("\n") { "D:\\Songs\\Music\\Album ${it / 12}\\${it % 12}.mp3" })
        val start = System.nanoTime()
        assertEquals((0 until 10_000).map { "t$it" }, list.map { phone.findPath(it.path, null) })
        assertTrue("${(System.nanoTime() - start) / 1_000_000} ms", System.nanoTime() - start < 1_000_000_000)
    }

    /** Many albums have an "01.mp3". */
    @Test fun onlyTheNameFits_andTheDetailsSayItIsAnotherSong() {
        val phone = phone("Music/Blue/01.mp3") // "Title 0", 200 s.
        val path = "D:\\Music\\Queen\\01.mp3"
        assertNull(phone.findPath(path, null, M3uEntry(path, "Rhapsody", "Queen", 355_000)))
        assertEquals("t0", phone.findPath(path, null, M3uEntry(path, "Rhapsody", "Queen", 202_000))) // Other tags.
        assertEquals("t0", phone.findPath(path, null, M3uEntry(path, "title 0", null, 355_000))) // Another recording of it.
        assertEquals("t0", phone.findPath(path, null, M3uEntry(path, "01")))
        assertEquals("t0", phone.findPath("D:\\Blue\\01.mp3", null, M3uEntry(path, "Rhapsody", "Queen", 355_000))) // The folder fits too.
    }

    @Test fun theLength_canDecide() {
        val phone = PhoneFiles("1", mapOf("t1" to StoredFile("A/", "01.mp3", "X", "", 100_000), "t2" to StoredFile("B/", "01.mp3", "Y", "", 250_000)), emptyMap())
        assertEquals("t2", phone.findPath("/x/01.mp3", null, M3uEntry("", "Z", null, 251_000)))
        assertNull(phone.findPath("/x/01.mp3", null, M3uEntry("", "Z", null, 180_000)))
    }

    /** The other one is a copy inside a backup folder. */
    @Test fun theWholePath_isBetterThanItsEnd() {
        val phone = phone("Backup/Music/Rock/a.mp3", "Music/Rock/a.mp3")
        assertEquals("t1", phone.findPath("/storage/emulated/0/Music/Rock/a.mp3", null))
    }

    @Test fun unicodeFromWindows() {
        val text = "#EXTM3U\r\nCaf\u00e9.mp3\r\n"
        assertEquals("Caf\u00e9.mp3", parseM3u(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)).single().path)
        assertEquals("Caf\u00e9.mp3", parseM3u(byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.toByteArray(Charsets.UTF_16BE)).single().path)
    }
}
