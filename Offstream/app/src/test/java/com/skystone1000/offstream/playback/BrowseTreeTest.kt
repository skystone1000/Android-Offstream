package com.skystone1000.offstream.playback

import com.skystone1000.offstream.data.LocalMusicRepository
import com.skystone1000.offstream.media.MediaIndex
import com.skystone1000.offstream.media.index
import com.skystone1000.offstream.media.row
import com.skystone1000.offstream.media.videoRow
import com.skystone1000.offstream.userdata.StoredPlaylist
import com.skystone1000.offstream.userdata.UserData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseTreeTest {
    private val library = index(
        row(id = 1, title = "Coast", artist = "One", artistId = 1, album = "Shore", albumId = 1, folder = "Music/Rock/"),
        row(id = 2, title = "Bay", artist = "Two", artistId = 2, album = "Tide", albumId = 2, folder = "Music/Rock/"),
        row(id = 3, title = "Anchor", artist = "Two", artistId = 2, album = "Tide", albumId = 2, folder = "Music/Jazz/"),
        videos = listOf(videoRow(id = 1, folder = "Music/Rock/")),
    )
    private val user = UserData(
        playlists = listOf(
            StoredPlaylist("p5", "Road", listOf("t2", "v1", "t1"), 5),
            StoredPlaylist("p6", "Only a video", listOf("v1"), 6),
            StoredPlaylist("p7", "Empty", emptyList(), 7),
        ),
    )
    private val tree = tree()

    private fun tree(index: MediaIndex = library, user: UserData = this.user) = BrowseTree(LocalMusicRepository(index, user))
    private fun BrowseTree.ids(parent: String) = children(parent)?.map { it.id }

    @Test fun root_hasFourTabs() {
        assertEquals(listOf("home", "playlists", "albums", "artists"), tree.ids("root"))
        assertEquals(listOf("Home", "Playlists", "Albums", "Artists"), tree.children("root")!!.map { it.title })
        assertTrue(tree.children("root")!!.all { it.browsable })
    }

    @Test fun home_startsWithAllSongs_thenQuickPicks() {
        val home = tree.children("home")!!
        assertEquals("all" to "3 songs", home.first().let { it.id to it.subtitle })
        assertEquals(setOf("al1", "al2"), home.drop(1).map { it.id }.toSet()) // Liked is empty.
    }

    @Test fun home_withoutSongs_isEmpty() = assertEquals(emptyList<String>(), tree(index(videos = listOf(videoRow()))).ids("home"))

    @Test fun playlists_leaveOutThoseWithoutSongs() = assertEquals(listOf("p5"), tree.ids("playlists"))

    @Test fun likedSongs_areAPlaylist() = assertEquals(listOf("liked", "p5"), tree(user = user.copy(likedTrackIds = listOf("t3"))).ids("playlists"))

    @Test fun songs_carryTheirParent_andVideosAreLeftOut() {
        assertEquals(listOf("p5/t2", "p5/t1"), tree.ids("p5"))
        val song = tree.children("p5")!!.first()
        assertEquals("Bay" to "Two", song.title to song.subtitle)
        assertFalse(song.browsable)
        assertNotNull(song.artworkUri)
    }

    @Test fun artistsAndAlbums_openToTheirSongs() {
        assertEquals(listOf("ar1", "ar2"), tree.ids("artists"))
        assertEquals(setOf("ar2/t2", "ar2/t3"), tree.ids("ar2")!!.toSet())
        assertEquals(setOf("al2/t2", "al2/t3"), tree.ids("al2")!!.toSet())
    }

    @Test fun request_playsTheSongInItsList() {
        val request = tree.request("p5/t1")!!
        assertEquals(listOf("t2", "t1") to 1, request.tracks.map { it.id } to request.index)
        assertEquals(PlayContext("Playing from playlist", "Road", "p5"), request.context)
    }

    @Test fun request_knowsWhereItCameFrom() {
        assertEquals(PlayContext("Playing from your phone", "Songs"), tree.request("all/t3")!!.context)
        assertEquals(PlayContext("Playing from artist", "Two", "ar2"), tree.request("ar2/t3")!!.context)
        assertEquals(PlayContext("Playing from album", "Tide", "al2"), tree.request("al2/t3")!!.context)
    }

    @Test fun request_forAFolder_whoseIdHasSlashes() {
        val request = tree.request("f:Music/Rock//t1")!!
        assertEquals("f:Music/Rock/" to "t1", request.context.id to request.tracks[request.index].id)
    }

    @Test fun request_forAWholeList_startsAtTheFirst() = assertEquals(listOf("t2", "t1") to 0, tree.request("p5")!!.let { r -> r.tracks.map { it.id } to r.index })

    @Test fun request_forWhatIsGone_isNull() = listOf("p5/t99", "p99/t1", "p5/v1", "nope", "", "/", "root", "home", "p7").forEach { assertNull(it, tree.request(it)) }

    @Test fun children_ofUnknown_isNull() = listOf("al99", "p5/t1", "").forEach { assertNull(it, tree.children(it)) }

    @Test fun node_findsTabsListsAndSongs() {
        assertEquals("Offstream", tree.node("root")!!.title)
        assertEquals("Albums", tree.node("albums")!!.title)
        assertEquals("All songs", tree.node("all")!!.title)
        assertEquals("Road", tree.node("p5")!!.title)
        assertEquals("Two", tree.node("ar2")!!.title)
        assertEquals("Coast", tree.node("p5/t1")!!.title)
        listOf("p5/t99", "nope", "").forEach { assertNull(it, tree.node(it)) }
    }

    @Test fun search_findsListsAndSongs_andASongFoundPlaysAmongTheOthers() {
        val found = tree.search("a")
        assertTrue(found.none { it.id.endsWith("/v1") } && found.none { it.id == "p7" })
        val song = found.first { it.title == "Coast" }
        val request = tree.request(song.id)!!
        assertEquals("Coast", request.tracks[request.index].title)
        assertEquals(PlayContext("Playing from search", "“Coast”"), request.context)
        assertEquals(emptyList<BrowseNode>(), tree.search("zzz"))
        assertEquals(listOf("p5"), tree.search("road").map { it.id })
    }

    @Test fun search_withASlash_stillPlaysTheSong() {
        val found = tree(index(row(id = 1, title = "Live 24/7"))).run { request(search("24/7").first { !it.browsable }.id) }
        assertEquals("Live 24/7", found!!.tracks[found.index].title)
    }

    @Test fun requestFor_prefersAnExactName() {
        assertEquals("ar2", tree.requestFor("two")!!.context.id)
        assertEquals("p5", tree.requestFor("ROAD ")!!.context.id)
        assertEquals("al1", tree.requestFor("Shore")!!.context.id)
        assertEquals("Anchor", tree.requestFor("anchor")!!.let { it.tracks[it.index].title })
        assertEquals("p5", tree.requestFor("roa")!!.context.id)
    }

    @Test fun requestFor_nothing_playsEverything() = assertEquals(library.tracks.map { it.id } to 0, tree.requestFor("")!!.let { r -> r.tracks.map { it.id } to r.index })

    @Test fun requestFor_unknown_isNull() {
        assertNull(tree.requestFor("zzz"))
        assertNull(tree(MediaIndex.Empty).requestFor(""))
    }

    @Test fun children_of10kSongs_under2s() {
        val big = tree(index(*Array(10_000) { row(id = it + 1L, artistId = it % 100L, albumId = it % 1_000L) }))
        val start = System.nanoTime()
        assertEquals(10_000, big.children("all")!!.size)
        assertEquals(9_999, big.request(big.children("all")!!.last().id)!!.index)
        assertTrue((System.nanoTime() - start) / 1e9 < 2)
    }
}
