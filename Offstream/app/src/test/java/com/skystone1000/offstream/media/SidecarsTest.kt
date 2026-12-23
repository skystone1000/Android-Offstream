package com.skystone1000.offstream.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SidecarsTest {
    private fun file(name: String, folder: String = "Movies/") = SidecarRow("content://$folder$name", name, folder)

    private val sidecars = Sidecars(
        listOf(
            file("Film.pt-BR.vtt"), file("Film.es.srt"), file("film.SRT"), file("Film.eng.ass"),
            file("Film 2.srt"), file("Film.srt", "Movies/Other/"), file("Film.commentary-notes.srt"), file("Film.txt"), file("Film.lrc"),
            file("song.lrc", "Music/"), file("My.Song.lrc", "Music/"),
        ),
    )
    private val found = sidecars.subtitles("Movies/", "Film.mp4")

    @Test fun subtitles_matchTheVideosName_exactNameFirst() =
        assertEquals(listOf("film.SRT", "Film.eng.ass", "Film.es.srt", "Film.pt-BR.vtt"), found.map { it.label })

    @Test fun subtitles_languageComesFromTheName() = assertEquals(listOf(null, "eng", "es", "pt-BR"), found.map { it.language })

    @Test fun subtitles_typeComesFromTheExtension() = assertEquals(
        listOf("application/x-subrip", "text/x-ssa", "application/x-subrip", "text/vtt"), found.map { it.mimeType },
    )

    @Test fun lyrics_matchTheSongsName() {
        assertEquals("content://Music/song.lrc", sidecars.lyricsUri("Music/", "Song.flac"))
        assertEquals("content://Music/My.Song.lrc", sidecars.lyricsUri("Music/", "My.Song.mp3"))
        assertNull(sidecars.lyricsUri("Music/Other/", "Song.flac"))
        assertNull(sidecars.lyricsUri("Music/", "My.mp3"))
    }

    @Test fun dotsInTheVideosName_areNotALanguage() {
        val s = Sidecars(listOf(file("Holiday.2024.srt"), file("Holiday.2024.de.srt")))
        assertEquals(listOf(null, "de"), s.subtitles("Movies/", "Holiday.2024.mp4").map { it.language })
        assertEquals(emptyList<SubtitleFile>(), s.subtitles("Movies/", "Holiday.mp4"))
    }

    @Test fun pickedFile_typeAndLanguageComeFromItsName() = assertEquals(
        SubtitleFile("content://x", "text/vtt", "es", "Film.es.VTT", picked = true), subtitleFile("content://x", "Film.es.VTT", picked = true),
    )

    @Test fun pickedFile_thatIsNoSubtitleFile_isNull() =
        listOf("notes.txt", "film", "song.lrc", "").forEach { assertNull(it, subtitleFile("content://x", it, picked = true)) }

    /** Where Android's picker opens. */
    @Test fun folderDocumentId_isTheFolderOnThePhone() {
        assertEquals("primary:Movies/Trips", folderDocumentId("Movies/Trips/"))
        assertEquals("primary:", folderDocumentId(""))
    }
}
