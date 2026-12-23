package com.skystone1000.offstream.userdata

import com.skystone1000.offstream.settings.BackgroundVideoMode
import com.skystone1000.offstream.settings.Settings
import java.io.InputStream
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private fun file(name: String) = StoredFile("Music/", "$name.mp3", name, "Artist", 200_000)

    private val user = UserData(
        likedTrackIds = listOf("t1", "xt:Music/b.mp3"), playlists = listOf(StoredPlaylist("p1", "Zoë’s 🚗", listOf("t1", "v2"), 5)),
        playCounts = mapOf("t1" to 3), recentCollectionIds = listOf("al1"), savedIds = listOf("al1", "f:Music/"), videoPositions = mapOf("v2" to 9_000),
        files = mapOf("t1" to file("a"), "xt:Music/b.mp3" to file("b"), "v2" to file("v")), groups = mapOf("al1" to StoredGroup("Blue", "One")), mediaVersion = "old",
    )
    private val settings = Settings(BackgroundVideoMode.Pause, resumeVideos = false, minTrackDurationSec = 60, excludedFolders = setOf("Memos/"), levelVolume = true, crossfadeSec = 6)

    private fun read(text: String) = readBackup(text.byteInputStream())

    @Test fun writtenAndRead_isTheSame_withoutTheSubtitleFiles() {
        val bytes = writeBackup(user.copy(subtitles = mapOf("v2" to listOf(StoredSubtitle("content://s", "a.srt")))), settings, nowMs = 77)
        assertEquals(BackupResult.Ok(Backup(createdAtMs = 77, user = user, settings = settings)), readBackup(bytes.inputStream()))
    }

    @Test fun anythingElse_isNotABackup() {
        val whole = writeBackup(user, settings, 1)
        val others = listOf(
            "Dear diary", "", "{}", "[]", "null", """{"app":"another","format":1}""", """{"likedTrackIds":["t1"]}""", """{"format":1,"createdAtMs":1,"user":{},"settings":{}}""",
            """{"app":"offstream","format":1}""", whole.decodeToString().take(whole.size / 2), "\u0000\u0001ÿØÿà",
        )
        others.forEach { assertEquals(it.take(30), BackupResult.NotABackup, read(it)) }
    }

    /**
     * The app was called Musify before, and only those backups bring its likes, play counts and settings here. Written out as
     * Musify made them, so that this test notices when a renamed or changed field would break them. Don't adapt it to the code.
     */
    @Test fun backupsOfMusify_canBeRestored() {
        val old = """
            {"app":"musify","format":1,"createdAtMs":1798029520260,"user":{"likedTrackIds":["t1","xt:Music/b.mp3"],"playlists":[{"id":"p1","name":"Zoë’s 🚗","trackIds":["t1","v2"],"createdAtMs":5}],
            "playCounts":{"t1":3},"recentCollectionIds":["al1"],"savedIds":["al1","f:Music/"],"videoPositions":{"v2":9000},"files":{
            "t1":{"folder":"Music/","name":"a.mp3","title":"a","artist":"Artist","durationMs":200000},"xt:Music/b.mp3":{"folder":"Music/","name":"b.mp3","title":"b","artist":"Artist","durationMs":200000},
            "v2":{"folder":"Music/","name":"v.mp3","title":"v","artist":"Artist","durationMs":200000}},"groups":{"al1":{"title":"Blue","artist":"One"}},"mediaVersion":"old"},
            "settings":{"backgroundVideo":"Pause","resumeVideos":false,"minTrackDurationSec":60,"excludedFolders":["Memos/"],"levelVolume":true,"crossfadeSec":6}}
        """
        assertEquals(BackupResult.Ok(Backup(app = "musify", createdAtMs = 1_798_029_520_260, user = user, settings = settings)), read(old))
        assertEquals(BackupResult.TooNew, read("""{"app":"musify","format":2}"""))
        assertTrue(writeBackup(user, settings, 1).decodeToString().startsWith("""{"app":"offstream""""))
    }

    @Test fun aNewerFormat_saysSo() = assertEquals(BackupResult.TooNew, read("""{"app":"offstream","format":2,"somethingElse":{}}"""))

    /** From a version of Offstream with one more setting, or one more way to leave a video, but the same format. */
    @Test fun unknownValues_areLeftOut() {
        val read = read("""{"app":"offstream","format":1,"createdAtMs":1,"user":{"likedTrackIds":["t1"],"mood":1},"settings":{"backgroundVideo":"Hologram","levelVolume":true}}""")
        assertEquals(Settings(levelVolume = true), (read as BackupResult.Ok).backup.settings)
    }

    @Test fun hugeFile_isNotReadToItsEnd() {
        var given = 0L
        val endless = object : InputStream() {
            override fun read(): Int { given++; return ' '.code }
            override fun read(b: ByteArray, off: Int, len: Int): Int { b.fill(' '.code.toByte(), off, off + len); given += len; return len }
        }
        assertEquals(BackupResult.NotABackup, readBackup(endless))
        assertTrue("$given bytes", given < 40L shl 20)
    }

    // Adding a backup to what is there

    private fun playlist(id: String, vararg ids: String, name: String = id) = StoredPlaylist(id, name, ids.toList(), 1)

    @Test fun plus_addsWhatIsNew_andOursStaysFirst() {
        val mine = UserData(
            likedTrackIds = listOf("t1", "t2"), playlists = listOf(playlist("p1", "t1", "t2", name = "Mine")), playCounts = mapOf("t1" to 5, "t2" to 1),
            recentCollectionIds = listOf("p1"), savedIds = listOf("al1"), videoPositions = mapOf("v1" to 10), mediaVersion = "new",
        )
        val theirs = UserData(
            likedTrackIds = listOf("t3", "t1"), playlists = listOf(playlist("p2", "t3"), playlist("p1", "t3", "t1", name = "Theirs")), playCounts = mapOf("t1" to 2, "t2" to 9),
            recentCollectionIds = listOf("al1", "p1"), savedIds = listOf("ar1", "al1"), videoPositions = mapOf("v1" to 99, "v2" to 7), mediaVersion = "new",
        )
        val both = mine.plus(theirs)
        assertEquals(listOf("t1", "t2", "t3"), both.likedTrackIds)
        assertEquals(listOf(playlist("p1", "t1", "t2", "t3", name = "Mine"), playlist("p2", "t3")), both.playlists)
        assertEquals(mapOf("t1" to 5, "t2" to 9), both.playCounts)
        assertEquals(listOf("p1", "al1"), both.recentCollectionIds)
        assertEquals(listOf("al1", "ar1"), both.savedIds)
        assertEquals(mapOf("v1" to 10L, "v2" to 7L), both.videoPositions)
        assertEquals("new", both.mediaVersion)
    }

    @Test fun plus_keepsTwentyRecents() =
        assertEquals((1..20).map { "p$it" }, UserData(recentCollectionIds = (1..15).map { "p$it" }).plus(UserData(recentCollectionIds = (10..40).map { "p$it" })).recentCollectionIds)

    /** Two different songs that wait under the same folder and name. */
    @Test fun plus_doesNotMixUpWaitingFiles() {
        fun waiting(title: String) = UserData(likedTrackIds = listOf("xt:Music/a.mp3"), files = mapOf("xt:Music/a.mp3" to file("a").copy(title = title)))
        val both = waiting("Rain").plus(waiting("Sun"))
        assertEquals(listOf("Rain", "Sun"), both.likedTrackIds.map { both.files.getValue(it).title })
        assertEquals(both, both.plus(waiting("Sun")))
    }

    private fun random(random: Random): UserData {
        fun ids(n: Int) = List(random.nextInt(n)) { listOf("t", "v").random(random) + random.nextInt(12) }.distinct()
        return UserData(
            likedTrackIds = ids(8), playlists = (0..random.nextInt(4)).map { playlist("p${random.nextInt(6)}", *ids(6).toTypedArray()) }.distinctBy { it.id },
            playCounts = ids(9).associateWith { random.nextInt(1, 9) }, savedIds = ids(3),
        ).let { data -> data.copy(files = (data.likedTrackIds + data.playlists.flatMap { it.trackIds } + data.playCounts.keys).associateWith(::file)) }
    }

    @Test fun nothingIsLost_andTwiceChangesNothing() {
        val random = Random(7)
        repeat(100) {
            val (mine, theirs) = random(random) to random(random)
            val both = mine.plus(theirs)
            for (one in listOf(mine, theirs)) {
                assertTrue(both.likedTrackIds.containsAll(one.likedTrackIds) && both.savedIds.containsAll(one.savedIds))
                one.playlists.forEach { p -> assertTrue(both.playlists.single { it.id == p.id }.trackIds.containsAll(p.trackIds)) }
                one.playCounts.forEach { (id, count) -> assertTrue(both.playCounts.getValue(id) >= count) }
                assertTrue(both.files.keys.containsAll(one.files.keys))
            }
            assertEquals(both, both.plus(theirs))
            assertEquals(mine, mine.plus(UserData()))
        }
    }

    // On another phone

    @Test fun onAnotherPhone_theRightSongs_andTheOthersWait() {
        val phone = PhoneFiles("new", mapOf("t9" to file("a"), "t1" to file("other")), mapOf("al5" to StoredGroup("Blue", "One")))
        val there = user.forPhone(phone)
        assertEquals(listOf("t9", "xt:Music/b.mp3"), there.likedTrackIds)
        assertEquals(listOf("t9", "xv:Music/v.mp3"), there.playlists.single().trackIds)
        assertEquals(RestoreSummary(playlists = 1, liked = 2, missing = 2, missingVideos = 1), there.summary(phone))
        assertEquals(0, there.summary(null).missing) // Nobody knows.
    }

    /** Music isn't allowed yet: every id waits, and none is taken for a song of this phone. */
    @Test fun withoutAccess_everythingWaits() {
        val there = user.forPhone(null)
        assertEquals(listOf("xt:Music/a.mp3", "xt:Music/b.mp3"), there.likedTrackIds)
        assertEquals("", there.mediaVersion)
        val mine = UserData(likedTrackIds = listOf("t1"), files = mapOf("t1" to file("mine")), mediaVersion = "new")
        val later = mine.plus(there).matched(PhoneFiles("new", mapOf("t1" to file("mine"), "t4" to file("a"), "t5" to file("b")), emptyMap()))
        assertEquals(listOf("t1", "t4", "t5"), later.likedTrackIds)
    }

    /** On the phone it was made on, also a song that was never seen since Offstream stores files keeps its id. */
    @Test fun onTheSamePhone_idsAreGood() {
        val phone = PhoneFiles("old", mapOf("t1" to file("a")), emptyMap())
        assertEquals(listOf("t1", "t7"), UserData(likedTrackIds = listOf("t1", "t7"), mediaVersion = "old").forPhone(phone).likedTrackIds)
    }

    @Test fun nothingToAdd_isTheSameObject() = user.let { assertSame(it, it.plus(it)) }

    /** The picker offers every file, also songs and videos. Holding 30 MB of one as text could end the app. */
    @Test fun otherFiles_areNotReadToTheirEnd() {
        for (start in listOf("fLaC", "ID3", "Dear diary", "[1,2]", "\u0000\u0000 ftyp")) {
            var given = 0
            val song = object : InputStream() {
                override fun read(): Int = (if (given < start.length) start[given].code else 7).also { given++ }
            }
            assertEquals(start, BackupResult.NotABackup, readBackup(song))
            assertTrue("$given bytes of $start", given <= 100_000)
        }
    }

    @Test fun whatAnEditorPutsInFront_doesNotMatter() {
        val text = writeBackup(user, settings, 1).decodeToString()
        assertEquals(read(text), read("\uFEFF\r\n $text"))
        assertTrue(read(text) is BackupResult.Ok)
    }
}
