package com.skystone1000.offstream.media

import com.skystone1000.offstream.data.model.CollectionType
import com.skystone1000.offstream.data.model.MediaCollection
import kotlin.system.measureTimeMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIndexTest {
    @Test fun nullOrUnknownArtist_fallsBack() {
        val i = index(row(id = 1, artist = null), row(id = 2, artist = "<unknown>"))
        assertEquals(listOf("Unknown artist", "Unknown artist"), i.tracks.map { it.artistNames })
        assertEquals("Unknown artist", i.artists.single().name)
    }

    @Test fun genres_mergeSpellings_andNameThemselvesAfterTheMostCommonOne() {
        val i = index(
            row(id = 1, title = "C", genre = "rock; Blues"), row(id = 2, title = "B", genre = "Rock"),
            row(id = 3, title = "A", genre = "Rock"), row(id = 4, genre = null),
        )
        assertEquals(listOf("g:blues", "g:rock"), i.genres.map { it.id })
        val rock = i.collection("g:rock")!!
        assertEquals("Rock", rock.title)
        assertEquals(CollectionType.Genre, rock.type)
        assertEquals(listOf("t3", "t2", "t1"), i.tracksOf(rock).map { it.id })
    }

    @Test fun genres_leaveOutHiddenSongs() =
        assertEquals(emptyList<MediaCollection>(), index(row(durationMs = 5_000, genre = "Rock")).genres)

    @Test fun sidecars_areAttachedToSongsAndVideos() {
        val files = Sidecars(listOf(SidecarRow("content://l", "file1.lrc", "Music/"), SidecarRow("content://s", "video1.es.srt", "Movies/")))
        val i = index(row(id = 1), videos = listOf(videoRow(id = 1)), sidecars = files)
        assertEquals("content://l", i.track("t1")!!.lyricsUri)
        assertEquals(listOf("content://s"), i.video("v1")!!.subtitles.map { it.uri })
        assertEquals("a queue item keeps them", listOf("content://s"), i.track("v1")!!.subtitles.map { it.uri })
    }

    /** So that nothing that keeps covers by their uri goes on showing the old one. */
    @Test fun aChangedFile_hasANewArtworkUri() {
        val i = index(row(id = 1, modifiedSec = 1_700))
        assertEquals("$AUDIO_BASE/1", i.track("t1")!!.uri)
        assertEquals("$AUDIO_BASE/1#1700", i.track("t1")!!.artworkUri)
        assertEquals(listOf("$AUDIO_BASE/1#1700"), listOf(i.albums, i.folders).flatten().map { it.artworkUri }.distinct())
        assertEquals("$AUDIO_BASE/1#1700", i.artists.single().artworkUri)
    }

    @Test fun discs_areCountedFromOne() {
        val i = index(row(id = 1, rawTrack = 2003), row(id = 2, rawTrack = 3), row(id = 3))
        assertEquals(listOf(2 to 3, 1 to 3, 1 to null), listOf("t1", "t2", "t3").map { id -> i.track(id)!!.let { it.discNumber to it.trackNumber } })
    }

    /** They are in the files of the album too, so an edit of the album has to change them. */
    @Test fun hiddenSongs_areStillPartOfTheirAlbum() {
        val i = index(row(id = 1, albumId = 5), row(id = 2, albumId = 5, durationMs = 20_000), row(id = 3, albumId = 5, folder = "Hidden/"), row(id = 4, albumId = 6, durationMs = 20_000), excluded = setOf("Hidden/"))
        assertEquals(listOf("t1"), i.tracksOf(i.collection("al5")!!).map { it.id })
        assertEquals(listOf("t2", "t3"), i.hiddenIn("al5").map { it.id })
        assertNull("they aren't shown anywhere else", i.track("t2"))
        assertEquals(emptyList<String>(), i.hiddenIn("al1"))
    }

    @Test fun genre_staysAsTheFileHasIt() = assertEquals("rock; Blues", index(row(genre = "rock; Blues")).tracks.single().genre)

    @Test fun nullAlbum_fallsBack() = assertEquals("Unknown album", index(row(album = null)).albums.single().title)

    @Test fun blankTitle_usesDisplayNameWithoutExtension() =
        assertEquals("my song", index(row(title = " ", displayName = "my song.mp3")).tracks.single().title)

    @Test fun albumsWithSameNameDifferentIds_stayApart() =
        assertEquals(2, index(row(id = 1, album = "Album One", albumId = 10), row(id = 2, album = "Album One", albumId = 11)).albums.size)

    @Test fun albumTracks_sortedByTrackNumberThenTitle() {
        val i = index(
            row(id = 1, title = "B", rawTrack = 2, albumId = 5),
            row(id = 2, title = "A", rawTrack = 1004, albumId = 5),
            row(id = 3, title = "Z", rawTrack = 1, albumId = 5),
            row(id = 4, title = "No number", rawTrack = null, albumId = 5),
        )
        assertEquals(listOf("t3", "t1", "t2", "t4"), i.tracksOf(i.collection("al5")!!).map { it.id })
    }

    @Test fun albumTracks_secondDiscComesAfterTheFirst() {
        val i = index(row(id = 1, rawTrack = 2001, albumId = 5), row(id = 2, rawTrack = 1002, albumId = 5), row(id = 3, rawTrack = 1001, albumId = 5))
        assertEquals(listOf("t3", "t2", "t1"), i.tracksOf(i.collection("al5")!!).map { it.id })
    }

    @Test fun albumOwner_isItsMostCommonArtist() {
        val i = index(row(id = 1, artist = "Guest", artistId = 1), row(id = 2, artist = "Main", artistId = 2), row(id = 3, artist = "Main", artistId = 2))
        assertEquals("Main", i.albums.single().owner)
        assertEquals("ar2", i.albums.single().artistId)
    }

    @Test fun artist_countsItsTracks_andListsThemByTitle() {
        val i = index(row(id = 1, title = "b", artistId = 4), row(id = 2, title = "A", artistId = 4), row(id = 3, artistId = 5, artist = "Else"))
        assertEquals(2, i.artist("ar4")!!.trackCount)
        assertEquals(listOf("t2", "t1"), i.tracksByArtist("ar4").map { it.id })
        assertEquals(listOf("al1"), i.albumsByArtist("ar4").map { it.id })
    }

    @Test fun shortTracks_hidden_unknownDurationKept() =
        assertEquals(listOf("t2"), index(row(id = 1, durationMs = 10_000), row(id = 2, durationMs = 0)).tracks.map { it.id })

    @Test fun rowWithOwnUri_keepsIt_andIgnoresMinDuration() {
        val t = index(row(id = -1, durationMs = 7_000, uri = "android.resource://x/1")).tracks.single()
        assertEquals("t-1", t.id)
        assertEquals("android.resource://x/1", t.uri)
    }

    @Test fun track_resolvesVideoIds() {
        val i = index(videos = listOf(videoRow(id = 5, folder = "Movies/Trips/")))
        val t = i.track("v5")!!
        assertTrue(t.isVideo)
        assertEquals("Trips", t.artistNames)
        assertEquals("f:Movies/Trips/", t.collectionId)
        assertTrue(i.tracks.isEmpty())
    }

    @Test fun excludedFolder_hidesItsTracksVideosAndFolder() {
        val i = index(row(folder = "Recordings/"), videos = listOf(videoRow(folder = "Recordings/Clips/")), excluded = setOf("Recordings/"))
        assertTrue(i.tracks.isEmpty())
        assertTrue(i.folders.isEmpty())
        assertTrue(i.videos.isEmpty())
    }

    @Test fun excludingTheStorageRoot_hidesOnlyFilesDirectlyInIt() {
        val i = index(row(id = 1, folder = ""), row(id = 2, folder = "Music/"), excluded = setOf(""))
        assertEquals(listOf("t2"), i.tracks.map { it.id })
    }

    @Test fun ids_followGlobalFormat() {
        val i = index(row(id = 7, albumId = 3, artistId = 9, folder = "Music/"), videos = listOf(videoRow(id = 2)))
        val t = i.tracks.single()
        assertEquals("t7", t.id)
        assertEquals("al3", t.collectionId)
        assertEquals(listOf("ar9"), t.artistIds)
        assertEquals("$AUDIO_BASE/7", t.uri)
        assertEquals("$VIDEO_BASE/2", i.video("v2")!!.uri)
        assertEquals("f:Music/", i.folders.single().id)
        assertNull(i.collection("al99"))
    }

    @Test fun search_matchesTitleArtistAlbumFolderAndVideo_ignoringCase() {
        val i = index(
            row(id = 1, title = "Rock on"),
            row(id = 2, artist = "The ROCKS", artistId = 2),
            row(id = 3, album = "Bedrock", albumId = 3),
            row(id = 4, folder = "Music/Rock/"),
            row(id = 5, title = "Quiet"),
            videos = listOf(videoRow(id = 1, title = "rocket"), videoRow(id = 2, title = "Other")),
        )
        val r = i.search(" rock ")
        assertEquals(setOf("t1", "t2", "t3", "t4"), r.tracks.map { it.id }.toSet())
        assertEquals(listOf("The ROCKS"), r.artists.map { it.name })
        assertEquals(listOf("Bedrock"), r.albums.map { it.title })
        assertEquals(listOf("v1"), r.videos.map { it.id })
    }

    @Test fun search_blank_isEmpty() = assertTrue(index(row()).search("  ").isEmpty)

    @Test fun search_onlyVideos_isNotEmpty() = assertEquals(false, index(videos = listOf(videoRow(title = "Zebra"))).search("zebra").isEmpty)

    @Test fun build_10kTracks_under2s() {
        val rows = (1..10_000L).map { row(id = it, albumId = it % 800, artistId = it % 300) }
        val ms = measureTimeMillis { MediaIndex.build(rows, emptyList(), AUDIO_BASE, VIDEO_BASE) }
        assertTrue("took $ms ms", ms < 2_000)
    }
}
