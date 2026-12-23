package com.skystone1000.offstream.data

import com.skystone1000.offstream.media.index
import com.skystone1000.offstream.media.row
import com.skystone1000.offstream.media.videoRow
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchResultsTest {
    @Test fun top_capsEverySection_soNoneIsBuried() {
        val rows = (1L..9L).map { row(id = it, title = "a$it", artist = "a$it", artistId = it, album = "a$it", albumId = it) }
        val top = index(*rows.toTypedArray(), videos = (1L..9L).map { videoRow(id = it, title = "a$it") }).search("a").top(5)
        assertEquals(listOf(5, 5, 5, 5), listOf(top.tracks.size, top.artists.size, top.albums.size, top.videos.size))
    }
}
