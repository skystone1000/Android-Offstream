package com.example.musify.media.tags

import com.example.musify.media.index
import com.example.musify.media.row
import org.junit.Assert.assertEquals
import org.junit.Test

class MovedIdsTest {
    private val before = index(row(id = 1, artistId = 1, albumId = 1), row(id = 2, artistId = 1, albumId = 1))

    @Test fun aRenamedAlbum_isWhereItsSongsAre() {
        val after = index(row(id = 1, artistId = 1, albumId = 9), row(id = 2, artistId = 1, albumId = 9))
        assertEquals(mapOf("al1" to "al9"), movedIds(before.tracks, after))
    }

    /** The other song still has the old names. */
    @Test fun oneSongMovesAway_theRestStays() {
        val after = index(row(id = 1, artistId = 8, albumId = 9), row(id = 2, artistId = 1, albumId = 1))
        assertEquals(emptyMap<String, String>(), movedIds(listOf(before.track("t1")!!), after))
    }

    @Test fun aRenamedArtist() {
        val after = index(row(id = 1, artistId = 8, albumId = 1), row(id = 2, artistId = 8, albumId = 1))
        assertEquals(mapOf("ar1" to "ar8"), movedIds(before.tracks, after))
    }

    @Test fun aSongThatIsGone_saysNothing() = assertEquals(emptyMap<String, String>(), movedIds(before.tracks, index()))
}
