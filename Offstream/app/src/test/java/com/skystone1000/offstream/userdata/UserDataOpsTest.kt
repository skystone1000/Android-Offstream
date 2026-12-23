package com.skystone1000.offstream.userdata

import org.junit.Assert.assertEquals
import org.junit.Test

class UserDataOpsTest {
    private val road = StoredPlaylist("p1", "Road", listOf("t1", "t2", "v1", "t3"), 1)
    private val data = UserData(playlists = listOf(road))
    private fun UserData.road() = playlists.first { it.id == "p1" }

    @Test fun toggleLike_addsToFrontThenRemoves() {
        val two = UserData().toggleLike("t1").toggleLike("t2")
        assertEquals(listOf("t2", "t1"), two.likedTrackIds)
        assertEquals(listOf("t1"), two.toggleLike("t2").likedTrackIds)
    }

    @Test fun toggleSaved_addsAndRemoves() {
        assertEquals(listOf("al1"), UserData().toggleSaved("al1").savedIds)
        assertEquals(emptyList<String>(), UserData().toggleSaved("al1").toggleSaved("al1").savedIds)
    }

    @Test fun recordPlay_increments() = assertEquals(mapOf("t1" to 2), UserData().recordPlay("t1").recordPlay("t1").playCounts)

    @Test fun recordCollection_movesToFront_dedupes_caps20() {
        val many = (1..25).fold(UserData()) { d, i -> d.recordCollection("al$i") }
        assertEquals(20, many.recentCollectionIds.size)
        assertEquals("al25", many.recentCollectionIds.first())
        assertEquals(listOf("al10", "al25"), many.recordCollection("al10").recentCollectionIds.take(2))
        assertEquals(20, many.recordCollection("al10").recentCollectionIds.distinct().size)
    }

    @Test fun saveVideoPosition_middle_stores() = assertEquals(mapOf("v1" to 30_000L), UserData().saveVideoPosition("v1", 30_000, 60_000).videoPositions)

    @Test fun saveVideoPosition_nearStartOrEnd_clears() {
        val saved = UserData(videoPositions = mapOf("v1" to 30_000))
        assertEquals(emptyMap<String, Long>(), saved.saveVideoPosition("v1", 4_000, 60_000).videoPositions)
        assertEquals(emptyMap<String, Long>(), saved.saveVideoPosition("v1", 58_000, 60_000).videoPositions)
    }

    @Test fun startPosition_isTheSavedOne_unlessResumingIsOff() {
        val saved = UserData(videoPositions = mapOf("v1" to 30_000))
        assertEquals(30_000L, saved.startPosition("v1", resumeVideos = true))
        assertEquals(0L, saved.startPosition("v1", resumeVideos = false))
        assertEquals(0L, saved.startPosition("t1", resumeVideos = true))
    }

    @Test fun saveVideoPosition_unknownDuration_stores() = assertEquals(mapOf("v1" to 30_000L), UserData().saveVideoPosition("v1", 30_000, 0).videoPositions)

    @Test fun forget_removesIdEverywhere() {
        val full = data.copy(
            likedTrackIds = listOf("v1", "t1"), playCounts = mapOf("v1" to 1, "t1" to 2), videoPositions = mapOf("v1" to 9_000),
        ).forget("v1")
        assertEquals(listOf("t1"), full.likedTrackIds)
        assertEquals(listOf("t1", "t2", "t3"), full.road().trackIds)
        assertEquals(mapOf("t1" to 2), full.playCounts)
        assertEquals(emptyMap<String, Long>(), full.videoPositions)
    }

    @Test fun forget_unknownId_noChange() = assertEquals(data, data.forget("t99"))

    @Test fun createPlaylist_trimsName_andPutsItFirst() {
        val (after, id) = data.createPlaylist("  Night  ", nowMs = 500)
        assertEquals("p500", id)
        assertEquals(StoredPlaylist("p500", "Night", emptyList(), 500), after.playlists.first())
    }

    @Test fun createPlaylist_blankName_numbered() = assertEquals("My playlist #2", data.createPlaylist(" ", 500).first.playlists.first().name)

    @Test fun createPlaylist_sameMillisecond_getsItsOwnId() {
        val (first, a) = UserData().createPlaylist("A", 500)
        val (second, b) = first.createPlaylist("B", 500)
        assertEquals(2, setOf(a, b).size)
        assertEquals(2, second.playlists.size)
    }

    @Test fun renamePlaylist_trims_andIgnoresBlank() {
        assertEquals("Trip", data.renamePlaylist("p1", " Trip ").road().name)
        assertEquals("Road", data.renamePlaylist("p1", "  ").road().name)
    }

    @Test fun addToPlaylist_skipsDuplicates_returnsAddedCount() {
        val (after, added) = data.addToPlaylist("p1", listOf("t2", "t9", "t9", "t8"))
        assertEquals(2, added)
        assertEquals(listOf("t1", "t2", "v1", "t3", "t9", "t8"), after.road().trackIds)
    }

    @Test fun addToPlaylist_unknownPlaylist_addsNothing() = assertEquals(data to 0, data.addToPlaylist("p9", listOf("t1")))

    @Test fun removeFromPlaylist_removesOnlyThatTrack() = assertEquals(listOf("t1", "v1", "t3"), data.removeFromPlaylist("p1", "t2").road().trackIds)

    @Test fun removeFromPlaylist_unknownTrack_noChange() = assertEquals(data, data.removeFromPlaylist("p1", "t99"))

    @Test fun movePlaylistItem_movesDown_and_up() {
        assertEquals(listOf("t2", "v1", "t1", "t3"), data.movePlaylistItem("p1", "t1", "v1").road().trackIds)
        assertEquals(listOf("t3", "t1", "t2", "v1"), data.movePlaylistItem("p1", "t3", "t1").road().trackIds)
    }

    @Test fun movePlaylistItem_leavesMissingItemsInPlace() {
        // t2 isn't on the phone right now, so the screen shows t1, v1, t3 and moves v1 above t1.
        assertEquals(listOf("v1", "t1", "t2", "t3"), data.movePlaylistItem("p1", "v1", "t1").road().trackIds)
    }

    @Test fun movePlaylistItem_unknown_noChange() {
        assertEquals(data, data.movePlaylistItem("p1", "t99", "t1"))
        assertEquals(data, data.movePlaylistItem("p1", "t1", "t99"))
    }

    @Test fun deletePlaylist_alsoRemovesFromRecentsAndSaved() {
        val after = data.copy(recentCollectionIds = listOf("p1", "al1"), savedIds = listOf("al2", "p1")).deletePlaylist("p1")
        assertEquals(emptyList<StoredPlaylist>(), after.playlists)
        assertEquals(listOf("al1"), after.recentCollectionIds)
        assertEquals(listOf("al2"), after.savedIds)
    }

    private fun subtitle(n: Int) = StoredSubtitle("content://$n", "Film $n.vtt")

    @Test fun addSubtitle_newestFirst_eachFileOnce() {
        val after = UserData().addSubtitle("v1", subtitle(1)).addSubtitle("v1", subtitle(2)).addSubtitle("v1", subtitle(1))
        assertEquals(mapOf("v1" to listOf(subtitle(1), subtitle(2))), after.subtitles)
    }

    @Test fun addSubtitle_keepsFivePerVideo() {
        val after = (1..7).fold(UserData()) { data, n -> data.addSubtitle("v1", subtitle(n)) }
        assertEquals((7 downTo 3).map(::subtitle), after.subtitles["v1"])
    }

    @Test fun addSubtitle_notForFilesFromOtherApps() = assertEquals(UserData(), UserData().addSubtitle("ext:1", subtitle(1)))

    @Test fun removeSubtitle_theLastOneAlsoRemovesTheVideo() {
        val two = UserData().addSubtitle("v1", subtitle(1)).addSubtitle("v1", subtitle(2))
        assertEquals(mapOf("v1" to listOf(subtitle(2))), two.removeSubtitle("v1", "content://1").subtitles)
        assertEquals(UserData(), two.removeSubtitle("v1", "content://1").removeSubtitle("v1", "content://2"))
        assertEquals(two, two.removeSubtitle("v9", "content://1"))
    }

    @Test fun forget_dropsItsSubtitles() = assertEquals(UserData(), UserData().addSubtitle("v1", subtitle(1)).forget("v1"))

    /** Android gives an album or artist a new id when its name changes. */
    @Test fun moved_keepsThePlace() {
        val user = UserData(savedIds = listOf("al1", "p5", "al2"), recentCollectionIds = listOf("al2", "al1"))
        assertEquals(listOf("al9", "p5", "al2"), user.moved("al1", "al9").savedIds)
        assertEquals("it was already saved: once, at the newer place", listOf("al2", "p5"), user.moved("al1", "al2").savedIds)
        assertEquals(listOf("al2"), user.moved("al1", "al2").recentCollectionIds)
        assertEquals("what wasn't saved isn't now", user, user.moved("al7", "al8"))
    }
}
