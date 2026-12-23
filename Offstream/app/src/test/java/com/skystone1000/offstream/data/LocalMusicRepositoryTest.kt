package com.skystone1000.offstream.data

import com.skystone1000.offstream.data.model.CollectionType
import com.skystone1000.offstream.media.MediaIndex
import com.skystone1000.offstream.media.SidecarRow
import com.skystone1000.offstream.media.Sidecars
import com.skystone1000.offstream.media.index
import com.skystone1000.offstream.media.phoneFilesOf
import com.skystone1000.offstream.media.row
import com.skystone1000.offstream.media.videoRow
import com.skystone1000.offstream.ui.components.contentsOf
import com.skystone1000.offstream.userdata.StoredPlaylist
import com.skystone1000.offstream.userdata.StoredSubtitle
import com.skystone1000.offstream.userdata.UserData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalMusicRepositoryTest {
    private val three = index(
        row(id = 1, title = "C", albumId = 1, artistId = 1, artist = "One", dateAddedSec = 10),
        row(id = 2, title = "B", albumId = 2, artistId = 2, artist = "Two", dateAddedSec = 30),
        row(id = 3, title = "A", albumId = 3, artistId = 2, artist = "Two", dateAddedSec = 20),
        videos = listOf(videoRow(id = 1)),
    )

    private fun repo(user: UserData = UserData(), index: MediaIndex = three) = LocalMusicRepository(index, user)

    @Test fun emptyIndex_everyListEmpty_andLikedSongsStillPresent() {
        val r = repo(index = MediaIndex.Empty)
        assertTrue(r.allTracks.isEmpty() && r.albums.isEmpty() && r.artists.isEmpty() && r.folders.isEmpty() && r.videos.isEmpty())
        assertTrue(r.recentlyPlayed.isEmpty() && r.recentlyAdded.isEmpty() && r.topArtists.isEmpty())
        assertEquals(listOf("liked"), r.playlists.map { it.id })
        assertFalse(r.hasDeviceMedia)
    }

    @Test fun likedSongs_listsLikedTracksNewestFirst_skippingMissing() {
        val r = repo(UserData(likedTrackIds = listOf("t3", "t99", "t1")))
        assertEquals(listOf("t3", "t1"), r.tracksOf(r.collection("liked")!!).map { it.id })
    }

    @Test fun liked_holdsVideos() {
        val r = repo(UserData(likedTrackIds = listOf("v1", "t1")))
        val liked = r.collection("liked")!!
        assertEquals("Liked", liked.title)
        assertEquals("1 song, 1 video", r.contentsOf(liked))
    }

    @Test fun userPlaylist_resolvesTrackIdsInOrder_skippingMissing() {
        val r = repo(UserData(playlists = listOf(StoredPlaylist("p5", "Road", listOf("t2", "t99", "t1"), 5))))
        val p = r.collection("p5")!!
        assertEquals("Road", p.title)
        assertEquals(CollectionType.Playlist, p.type)
        assertEquals(listOf("t2", "t1"), r.tracksOf(p).map { it.id })
        assertEquals(listOf("t2", "t1"), p.trackIds)
    }

    @Test fun userPlaylist_canMixSongsAndVideos() {
        val r = repo(UserData(playlists = listOf(StoredPlaylist("p5", "Mix", listOf("v1", "t1"), 5))))
        assertEquals(listOf(true, false), r.tracksOf(r.collection("p5")!!).map { it.isVideo })
    }

    @Test fun library_showsOnlySavedGenres() {
        val i = index(row(id = 1, genre = "Rock"), row(id = 2, genre = "Jazz"))
        val r = repo(UserData(savedIds = listOf("g:rock")), i)
        assertEquals(listOf("g:jazz", "g:rock"), r.genres.map { it.id })
        assertEquals(listOf("g:rock"), r.library.map { it.id }.filter { it.startsWith("g:") })
        assertEquals("Rock", r.collection("g:rock")!!.title)
    }

    @Test fun recentlyPlayed_ignoresUnknownIds() =
        assertEquals(listOf("al3", "al1"), repo(UserData(recentCollectionIds = listOf("al3", "al99", "ar1", "al1"))).recentlyPlayed.map { it.id })

    @Test fun recentlyAdded_ordersAlbumsByNewestTrack() = assertEquals(listOf("al2", "al3", "al1"), repo().recentlyAdded.map { it.id })

    @Test fun quickPicks_distinctMax8_likedFirst() {
        val many = index(*(1..12L).map { row(id = it, albumId = it, dateAddedSec = it) }.toTypedArray())
        val picks = repo(UserData(recentCollectionIds = listOf("al5", "al12")), many).quickPicks.map { it.id }
        assertEquals(listOf("liked", "al5", "al12", "al11", "al10", "al9", "al8", "al7"), picks)
    }

    @Test fun popularTracks_ordersByPlayCountThenTitle_max5() {
        val many = index(*(1..7L).map { row(id = it, title = "T$it", artistId = 1) }.toTypedArray())
        val r = repo(UserData(playCounts = mapOf("t6" to 3, "t7" to 9)), many)
        assertEquals(listOf("t7", "t6", "t1", "t2", "t3"), r.popularTracks("ar1").map { it.id })
        assertEquals(9L, r.popularTracks("ar1").first().plays)
    }

    @Test fun topArtists_ordersBySummedPlayCounts() {
        assertEquals(listOf("ar2", "ar1"), repo().topArtists.map { it.id })
        assertEquals(listOf("ar1", "ar2"), repo(UserData(playCounts = mapOf("t1" to 5, "t2" to 2, "t3" to 2))).topArtists.map { it.id })
    }

    @Test fun library_savedFirst_thenRecent_thenTitle() {
        val ids = repo(UserData(savedIds = listOf("ar1"), recentCollectionIds = listOf("al3"))).library.map { it.id }
        assertEquals(listOf("liked", "ar1", "al3"), ids.take(3))
        assertEquals(setOf("al1", "al2", "ar2", "f:Music/"), ids.drop(3).toSet())
        assertTrue(repo(UserData(savedIds = listOf("ar1"))).library.first { it.id == "ar1" }.pinned)
    }

    @Test fun search_includesVideosAndPlaylists() {
        val r = repo(UserData(playlists = listOf(StoredPlaylist("p5", "Video night", emptyList(), 5)))).search("video")
        assertEquals(listOf("v1"), r.videos.map { it.id })
        assertEquals(listOf("p5"), r.playlists.map { it.id })
    }

    @Test fun collection_unknownId_isNull() = assertNull(repo().collection("p404"))

    @Test fun hasDeviceMedia_falseWithOnlyDemoItems() {
        val demo = MediaIndex.build(listOf(DemoMedia.audio("x")), listOf(DemoMedia.video("x")), "a", "v")
        assertFalse(repo(index = demo).hasDeviceMedia)
        assertTrue(repo().hasDeviceMedia)
    }

    private val withSubtitles = index(
        videos = listOf(videoRow(id = 1, displayName = "Film.mp4")),
        sidecars = Sidecars(listOf(SidecarRow("content://found", "Film.srt", "Movies/"), SidecarRow("content://es", "Film.es.srt", "Movies/"))),
    )

    @Test fun pickedSubtitles_comeFirst_everywhereTheVideoIs() {
        val r = repo(UserData(likedTrackIds = listOf("v1"), subtitles = mapOf("v1" to listOf(StoredSubtitle("content://mine", "Mine.vtt")))), withSubtitles)
        val expected = listOf("Mine.vtt", "Film.srt", "Film.es.srt")
        assertEquals(expected, r.video("v1")!!.subtitles.map { it.label })
        assertEquals(expected, r.track("v1")!!.subtitles.map { it.label })
        assertEquals(expected, r.videos.single().subtitles.map { it.label })
        assertEquals(expected, r.tracksOf(r.collection("liked")!!).single().subtitles.map { it.label })
        assertEquals(listOf(true, false, false), r.track("v1")!!.subtitles.map { it.picked })
    }

    @Test fun pickedSubtitle_thatWasFoundToo_isListedOnce() {
        val r = repo(UserData(subtitles = mapOf("v1" to listOf(StoredSubtitle("content://mine", "film.ES.srt")))), withSubtitles)
        assertEquals(listOf("content://mine", "content://found"), r.video("v1")!!.subtitles.map { it.uri })
    }

    private fun scanned(hiddenFolder: String? = null, readsAllVideos: Boolean = true): MediaIndex {
        val rows = listOf(row(id = 1), row(id = 2, folder = "Memos/"))
        return MediaIndex.build(
            rows, emptyList(), "", "", excludedFolders = setOfNotNull(hiddenFolder), phone = phoneFilesOf("v", rows, emptyList(), readsAllVideos = readsAllVideos),
        )
    }

    @Test fun playlist_saysHowManyAreMissing() {
        val user = UserData(likedTrackIds = listOf("t9"), playlists = listOf(StoredPlaylist("p1", "Road", listOf("t1", "t2", "t8", "xt:Music/a.mp3", "v7"), 1)))
        val r = repo(user, scanned())
        assertEquals(3 to 1, r.collection("p1")!!.let { it.missing to it.missingVideos })
        assertEquals(1 to 0, r.collection("liked")!!.let { it.missing to it.missingVideos })
        assertTrue(r.isMissing("t8") && !r.isMissing("t1"))
        assertEquals(2, repo(user, scanned(readsAllVideos = false)).collection("p1")!!.missing)
        assertEquals(0, repo(user).collection("p1")!!.missing) // Without a scan nobody knows.
    }

    @Test fun songInAHiddenFolder_isNotMissing() {
        val r = repo(UserData(playlists = listOf(StoredPlaylist("p1", "Road", listOf("t1", "t2"), 1))), scanned(hiddenFolder = "Memos/"))
        assertEquals(listOf("t1") to 0, r.collection("p1")!!.let { it.trackIds to it.missing })
    }
}
