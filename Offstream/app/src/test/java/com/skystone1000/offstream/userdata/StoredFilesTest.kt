package com.skystone1000.offstream.userdata

import com.skystone1000.offstream.media.phoneFilesOf
import com.skystone1000.offstream.media.row
import com.skystone1000.offstream.media.videoRow
import java.io.ByteArrayOutputStream
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StoredFilesTest {
    private fun file(name: String, folder: String = "Music/", title: String = name, artist: String = "Artist", durationMs: Long = 200_000) =
        StoredFile(folder, name, title, artist, durationMs)

    private fun phone(vararg files: Pair<String, StoredFile>, version: String = "new", groups: Map<String, StoredGroup> = emptyMap()) =
        PhoneFiles(version, files.toMap(), groups)

    private fun playlist(vararg ids: String) = listOf(StoredPlaylist("p1", "Road", ids.toList(), 1))
    private val UserData.playlist get() = playlists.single().trackIds

    private val a = file("a.mp3")
    private val b = file("b.mp3")
    private val c = file("c.mp3")

    /** What the user has, as stored under the ids of [version]. */
    private fun old(vararg files: Pair<String, StoredFile>, version: String = "old") = UserData(files = files.toMap(), mediaVersion = version)

    // The ids are still good

    @Test fun everyIdInUse_getsItsFile_andOthersLoseTheirs() {
        val data = UserData(likedTrackIds = listOf("t1"), playlists = playlist("t2"), playCounts = mapOf("t3" to 1), videoPositions = mapOf("v1" to 9), files = mapOf("t9" to c))
        val files = mapOf("t1" to a, "t2" to b, "t3" to c, "t4" to file("d.mp3"), "v1" to file("v.mp4"))
        val matched = data.matched(PhoneFiles("new", files, emptyMap()))
        assertEquals(files - "t4", matched.files)
        assertEquals("new", matched.mediaVersion)
        assertEquals(data.copy(files = matched.files, mediaVersion = "new"), matched)
    }

    @Test fun renamedFile_updatesItsEntry() {
        val matched = old("t1" to a, version = "new").copy(likedTrackIds = listOf("t1")).matched(phone("t1" to b))
        assertEquals(mapOf("t1" to b), matched.files)
    }

    @Test fun fileThatIsAway_keepsItsIdAndEntry() {
        val data = old("t1" to a, version = "new").copy(likedTrackIds = listOf("t1", "t2"))
        assertSame(data, data.matched(phone()))
    }

    /** Copied to another folder and deleted here, or downloaded again: MediaStore gives it a new id. */
    @Test fun fileWithANewId_isFound_whileTheIdsAreGood() {
        val data = old("t1" to a, version = "new").copy(playlists = playlist("t1", "t2"))
        assertEquals(listOf("t7", "t2"), data.matched(phone("t7" to a.copy(folder = "Music/Rock/"))).playlist)
    }

    // They aren't

    @Test fun sameFolderAndName_getsTheNewId() =
        assertEquals(listOf("t7"), old("t1" to a).copy(likedTrackIds = listOf("t1")).matched(phone("t7" to a.copy(title = "Another title"))).likedTrackIds)

    @Test fun swappedIds_areSwapped() {
        val matched = old("t1" to a, "t2" to b).copy(likedTrackIds = listOf("t1"), playlists = playlist("t1", "t2"), playCounts = mapOf("t1" to 5, "t2" to 3))
            .matched(phone("t2" to a, "t1" to b))
        assertEquals(listOf("t2"), matched.likedTrackIds)
        assertEquals(listOf("t2", "t1"), matched.playlist)
        assertEquals(mapOf("t2" to 5, "t1" to 3), matched.playCounts)
        assertEquals(mapOf("t2" to a, "t1" to b), matched.files)
    }

    @Test fun movedToAnotherFolder_isFound_ifThereIsOnlyOne() {
        val data = old("t1" to a).copy(likedTrackIds = listOf("t1"))
        val moved = a.copy(folder = "Download/", durationMs = a.durationMs + 400) // Other phones measure a little differently.
        assertEquals(listOf("t7"), data.matched(phone("t7" to moved)).likedTrackIds)
        assertEquals(listOf(waitingId(false, a)), data.matched(phone("t7" to moved, "t8" to a.copy(folder = "Old/"))).likedTrackIds)
    }

    @Test fun sameNameButAnotherSong_isNotTaken() {
        val data = old("t1" to file("track01.mp3", title = "Rain")).copy(likedTrackIds = listOf("t1"))
        assertEquals(listOf("xt:Music/track01.mp3"), data.matched(phone("t7" to file("track01.mp3", folder = "Other/", title = "Sun"))).likedTrackIds)
    }

    /** A memory card can have the same folder and name as the phone itself. */
    @Test fun samePathTwice_takesTheSongThatIsTheSame() {
        val data = old("t1" to a).copy(likedTrackIds = listOf("t1"))
        assertEquals(listOf("t8"), data.matched(phone("t7" to a.copy(title = "Another"), "t8" to a)).likedTrackIds)
    }

    @Test fun songAndVideoWithTheSameName_stayApart() {
        val clip = file("clip.mp4")
        val matched = old("t1" to clip, "v1" to clip).copy(playlists = playlist("t1", "v1")).matched(phone("t7" to clip, "v8" to clip))
        assertEquals(listOf("t7", "v8"), matched.playlist)
    }

    @Test fun notOnThePhone_waits_andComesBackInItsPlace() {
        val waiting = old("t1" to a, "t2" to b, "t3" to c).copy(playlists = playlist("t1", "t2", "t3"), playCounts = mapOf("t2" to 4)).matched(phone("t5" to a, "t6" to c))
        assertEquals(listOf("t5", "xt:Music/b.mp3", "t6"), waiting.playlist)
        val back = waiting.matched(phone("t5" to a, "t6" to c, "t7" to b))
        assertEquals(listOf("t5", "t7", "t6"), back.playlist)
        assertEquals(mapOf("t7" to 4), back.playCounts)
        // And once more on yet another phone.
        assertEquals(listOf("t3", "t2", "t1"), waiting.matched(phone("t3" to a, "t2" to b, "t1" to c, version = "newer")).playlist)
    }

    @Test fun twoFilesWithTheSamePath_bothWait() {
        val other = a.copy(title = "On the card")
        val waiting = old("t1" to a, "t2" to other).copy(playlists = playlist("t1", "t2")).matched(phone())
        assertEquals(setOf(a, other), waiting.playlist.map { waiting.files[it] }.toSet())
        assertEquals(listOf("t7", "t8"), waiting.matched(phone("t7" to a, "t8" to other)).playlist)
    }

    @Test fun twoOldIdsForOneFile_becomeOne() {
        val matched = old("t1" to a, "t2" to a, "v1" to b, "v2" to b).copy(playlists = playlist("t1", "t3", "t2"), likedTrackIds = listOf("t2", "t1"), playCounts = mapOf("t1" to 2, "t2" to 9))
            .matched(phone("t7" to a))
        assertEquals(listOf("t7"), matched.playlist)
        assertEquals(listOf("t7"), matched.likedTrackIds)
        assertEquals(mapOf("t7" to 9), matched.playCounts)
    }

    @Test fun withoutAFile_anIdIsDropped_becauseItCouldMeanAnySongNow() {
        val data = UserData(likedTrackIds = listOf("t1"), playCounts = mapOf("t1" to 1), savedIds = listOf("al1"), mediaVersion = "old")
        assertEquals(UserData(mediaVersion = "new"), data.matched(phone("t1" to a)))
    }

    @Test fun albumsAndArtists_followByName_andTheRestStays() {
        val groups = mapOf("al1" to StoredGroup("Blue", "One"), "ar1" to StoredGroup("", "One"), "al2" to StoredGroup("Gone", "Two"))
        val saved = listOf("al1", "ar1", "f:Music/", "g:rock", "p1", "al2", "al-1", "ar-1")
        val matched = UserData(savedIds = saved, recentCollectionIds = listOf("al1", "liked"), groups = groups, mediaVersion = "old")
            .matched(phone(groups = mapOf("al7" to StoredGroup("Blue", "One"), "al1" to StoredGroup("Red", "One"), "ar8" to StoredGroup("", "One"))))
        assertEquals(listOf("al7", "ar8", "f:Music/", "g:rock", "p1"), matched.savedIds.take(5))
        assertEquals(listOf("al-1", "ar-1"), matched.savedIds.takeLast(2))
        assertEquals(listOf("al7", "liked"), matched.recentCollectionIds)
        val later = matched.matched(phone(groups = mapOf("al9" to StoredGroup("Gone", "Two"), "al7" to StoredGroup("Blue", "One"), "ar8" to StoredGroup("", "One"))))
        assertEquals("al9", later.savedIds[5])
    }

    @Test fun demoPair_alwaysStays() {
        val data = UserData(likedTrackIds = listOf("t-1", "v-1"), mediaVersion = "old")
        assertEquals(listOf("t-1", "v-1"), data.matched(phone()).likedTrackIds)
    }

    @Test fun videoPlacesAndSubtitles_follow() {
        val subtitle = listOf(StoredSubtitle("content://s", "a.srt"))
        val matched = old("v1" to a).copy(videoPositions = mapOf("v1" to 9_000), subtitles = mapOf("v1" to subtitle)).matched(phone("v5" to a))
        assertEquals(mapOf("v5" to 9_000L), matched.videoPositions)
        assertEquals(mapOf("v5" to subtitle), matched.subtitles)
    }

    @Test fun twice_isTheSameObject() {
        val phone = phone("t2" to a, "t1" to b, groups = mapOf("al1" to StoredGroup("Blue", "One")))
        val matched = old("t1" to a, "t2" to b, "t3" to c).copy(playlists = playlist("t1", "t2", "t3"), savedIds = listOf("al1")).matched(phone)
        assertSame(matched, matched.matched(phone))
        assertSame(matched, matched.matched(phone, trustIds = false))
    }

    @Test fun matching_andSaving_areFast() = runTest {
        fun many(range: IntRange, id: (Int) -> String) = range.associate { id(it) to file("song$it.mp3", folder = "Music/${it / 12}/", title = "Song $it") }
        val phone = PhoneFiles("new", many(1..10_000) { "t${10_001 - it}" }, emptyMap())
        val data = UserData(playCounts = (1..5_000).associate { "t$it" to it }, files = many(1..5_000) { "t$it" }, mediaVersion = "old")
        data.copy(files = data.files.toMap()).matched(phone) // Warms up; a phone starts cold, but is only asked once.
        lateinit var matched: UserData
        val matching = measureTimeMillis { matched = data.matched(PhoneFiles("new", phone.files, emptyMap())) }
        assertEquals(1, matched.playCounts["t10000"])
        assertTrue("matching took $matching ms", matching < 1_000)
        val saving = measureTimeMillis { ByteArrayOutputStream().also { UserDataSerializer.writeTo(matched, it) }.let { assertEquals(matched, UserDataSerializer.readFrom(it.toByteArray().inputStream())) } }
        assertTrue("saving took $saving ms", saving < 200)
    }

    // What a scan says about files

    @Test fun phoneFiles_haveEveryRow_andNotTheDemo() {
        val files = phoneFilesOf("v", listOf(row(id = 1, title = null, displayName = "x.mp3", artist = "<unknown>"), row(id = -1)), listOf(videoRow(id = 2)))
        assertEquals(StoredFile("Music/", "x.mp3", "x", "", 200_000), files.files["t1"])
        assertEquals(setOf("t1", "v2"), files.files.keys)
        assertEquals(mapOf("al1" to StoredGroup("Album", ""), "ar1" to StoredGroup("", "")), files.groups)
    }

    @Test fun missing_isOnlyWhatOffstreamMayRead() {
        val rows = listOf(row(id = 1))
        val all = phoneFilesOf("v", rows, emptyList())
        assertEquals(listOf(false, true, true, true, true), listOf("t1", "t2", "v2", "xt:a", "xv:a").map(all::isMissing))
        val music = phoneFilesOf("v", rows, emptyList(), readsAllVideos = false)
        assertEquals(listOf(true, false, true, false), listOf("t2", "v2", "xt:a", "xv:a").map(music::isMissing))
        assertEquals(listOf(false, true), listOf("t2", "v2").map(phoneFilesOf("v", emptyList(), emptyList(), readsAudio = false)::isMissing))
        assertTrue(!all.isMissing("t-1") && !all.isMissing("v-1"))
    }

    @Test fun removeMissing_takesOnlyThoseOut() {
        val data = UserData(likedTrackIds = listOf("t1", "t2"), playlists = playlist("t1", "xt:b", "v3"))
        val isMissing = { id: String -> id != "t1" && id[0] != 'v' }
        assertEquals(listOf("t1", "v3"), data.removeMissing("p1", isMissing).playlist)
        assertEquals(data.likedTrackIds, data.removeMissing("p1", isMissing).likedTrackIds)
        assertEquals(listOf("t1"), data.removeMissing("liked", isMissing).likedTrackIds)
    }

    @Test fun subtitlesOffstreamMayNotRead_areLeftOut() {
        val (mine, theirs) = StoredSubtitle("content://mine", "a.srt") to StoredSubtitle("content://theirs", "b.srt")
        val data = UserData(subtitles = mapOf("v1" to listOf(mine, theirs), "v2" to listOf(theirs)))
        assertEquals(mapOf("v1" to listOf(mine)), data.keepSubtitles { it == mine.uri }.subtitles)
    }

    /** A memory card is out, and the phone has another song with the same folder and name. Or somebody used a name again. */
    @Test fun anotherSongInTheSamePlace_isNotTaken() {
        val rain = file("track01.mp3", title = "Rain", durationMs = 200_000)
        val sun = file("track01.mp3", title = "Sun", artist = "Other", durationMs = 150_000)
        val data = old("t1" to rain, version = "new").copy(likedTrackIds = listOf("t1"))
        assertSame(data, data.matched(phone("t7" to sun)))
        assertEquals(listOf("xt:Music/track01.mp3"), data.matched(phone("t7" to sun, version = "newer")).likedTrackIds)
        // Without tags, the title is only the file's name.
        val untagged = old("t1" to file("audio.mp3", title = "audio", artist = ""), version = "new").copy(likedTrackIds = listOf("t1"))
        assertSame(untagged, untagged.matched(phone("t7" to file("audio.mp3", title = "audio", artist = "", durationMs = 90_000))))
    }

    @Test fun theSameSongInTheSamePlace_mayHaveNewTags_orAnotherLength() {
        val data = old("t1" to a).copy(likedTrackIds = listOf("t1"))
        assertEquals(listOf("t7"), data.matched(phone("t7" to a.copy(title = "New", artist = "New"))).likedTrackIds)
        assertEquals(listOf("t7"), data.matched(phone("t7" to a.copy(durationMs = 90_000))).likedTrackIds)
    }

    /** Copied through an older Mac, which writes é as e and an accent. */
    @Test fun accentsWrittenInTwoWays_areTheSame() {
        val data = old("t1" to file("Caf\u00e9.mp3", folder = "\u00c9t\u00e9/")).copy(likedTrackIds = listOf("t1"))
        assertEquals(listOf("t7"), data.matched(phone("t7" to file("Cafe\u0301.mp3", folder = "E\u0301te\u0301/"))).likedTrackIds)
        assertEquals(listOf("t7"), data.matched(phone("t7" to file("Cafe\u0301.mp3", folder = "Other/"))).likedTrackIds)
    }
}
