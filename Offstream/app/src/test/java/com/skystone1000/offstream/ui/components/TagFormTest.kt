package com.skystone1000.offstream.ui.components

import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.media.UNKNOWN_ALBUM
import com.skystone1000.offstream.media.UNKNOWN_ARTIST
import com.skystone1000.offstream.media.tags.TagEdit
import com.skystone1000.offstream.ui.theme.OffstreamColors
import org.junit.Assert.assertEquals
import org.junit.Test

class TagFormTest {
    private val old = TagForm("Neon Tides", "Halcyon Drive", "Glass Highway", "3", "2019", "Synthwave")
    private fun errors(new: TagForm) = new.errors(old)

    @Test fun onlyWhatWasChanged_isWritten() {
        assertEquals(TagEdit(), old.changes(old))
        assertEquals(TagEdit(title = "Neon Tide", year = ""), old.copy(title = "Neon Tide", year = "").changes(old))
    }

    @Test fun spacesAtTheEnds_dontCount() {
        assertEquals(TagEdit(), old.copy(title = " Neon Tides ").changes(old))
        assertEquals(TagEdit(artist = "Halcyon"), old.copy(artist = " Halcyon ").changes(old))
    }

    @Test fun aSongNeedsATitle_andAnAlbumAName() {
        assertEquals(mapOf(TagField.Title to "A song needs a title"), errors(old.copy(title = "  ")))
        assertEquals("a song can be without one", emptyMap<TagField, String>(), errors(old.copy(album = "")))
        val album = TagForm(title = null, artist = null, album = "Glass Highway", trackNumber = null, year = "2019", genre = "")
        assertEquals(mapOf(TagField.Album to "An album needs a name"), album.copy(album = "").errors(album))
        assertEquals(TagEdit(year = "2020"), album.copy(year = "2020").changes(album))
    }

    @Test fun numbers_haveLimits() {
        for (good in listOf("", "1", "999", " 12 ", "007")) assertEquals(good, emptyMap<TagField, String>(), errors(old.copy(trackNumber = good)))
        for (bad in listOf("0", "1000", "3/12", "a", "-1", "٣")) assertEquals(bad, mapOf(TagField.TrackNumber to "Use 1 to 999"), errors(old.copy(trackNumber = bad)))
        for (good in listOf("", "1000", "2999")) assertEquals(good, emptyMap<TagField, String>(), errors(old.copy(year = good)))
        for (bad in listOf("999", "3000", "19", "2019-05", "02020")) assertEquals(bad, mapOf(TagField.Year to "Use 1000 to 2999"), errors(old.copy(year = bad)))
        assertEquals("7", old.copy(trackNumber = "007").changes(old).trackNumber)
    }

    /** Files can say anything. That is no reason to keep someone from fixing the title. */
    @Test fun whatWasWrongBefore_isNoError() {
        val odd = old.copy(year = "20190503")
        assertEquals(emptyMap<TagField, String>(), odd.copy(title = "New").errors(odd))
    }

    private fun song(year: Int?, genre: String?, artist: String = "A") = Track(
        id = "t$year$genre", title = "T", artistIds = emptyList(), artistNames = artist, collectionId = "al1", color = OffstreamColors.Ember, durationMs = 1,
        albumTitle = "Album", trackNumber = 2, year = year, genre = genre,
    )

    @Test fun anAlbum_startsWithWhatMostOfItsSongsHave() =
        assertEquals(TagForm(null, null, "Album", null, "2019", "Jazz"), albumForm("Album", listOf(song(2019, "Jazz"), song(2019, "Jazz"), song(null, null), song(2001, "Pop"))))

    @Test fun placeholders_areNotTags() {
        val nothing = song(null, null, artist = UNKNOWN_ARTIST).copy(albumTitle = UNKNOWN_ALBUM, trackNumber = null)
        assertEquals(TagForm("T", "", "", "", "", ""), songForm(nothing))
        assertEquals(TagForm("T", "A", "Album", "2", "2019", "Jazz"), songForm(song(2019, "Jazz")))
        assertEquals("", albumForm(UNKNOWN_ALBUM, listOf(nothing)).album)
    }
}
