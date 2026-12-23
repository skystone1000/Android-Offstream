package com.skystone1000.offstream.media.tags

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

class TagEditorTest {
    @get:Rule val folder = TemporaryFolder()
    private val tone = checkNotNull(javaClass.getResourceAsStream("/tone.mp3")).readBytes()
    private val edit = TagEdit(title = "New")
    private val workDir get() = File(folder.root, "work")

    /** Songs as files, with a storage that can break. */
    private inner class FakeFiles : SongFiles {
        var free = Long.MAX_VALUE

        /** How many of the next writes break off after 1000 bytes. */
        var broken = 0
        var writes = 0
        fun file(uri: String) = File(folder.root, uri)
        fun add(uri: String, bytes: ByteArray = tone) = EditedSong(uri, "Title of $uri").also { file(uri).writeBytes(bytes) }

        /** Android's permission to write, which can end while an edit runs. */
        var allowed = true
        var open = 0

        override fun read(uri: String): InputStream = file(uri).inputStream()
        override fun open(uri: String): SongFile {
            if (!allowed) throw SecurityException("no permission")
            if (!file(uri).exists()) throw FileNotFoundException(uri)
            open++
            return object : SongFile {
                private var isOpen = true
                override val size get() = file(uri).length()
                override fun read(): InputStream = file(uri).inputStream()
                override fun replace(with: File) = write(uri, with)
                override fun close() {
                    if (isOpen) open--
                    isOpen = false
                }
            }
        }

        /** What a test does instead of writing. */
        var write: (uri: String, with: File) -> Unit = { uri, with ->
            writes++
            if (broken-- > 0) {
                file(uri).writeBytes(with.readBytes().copyOf(1_000))
                throw IOException("the storage broke")
            }
            file(uri).writeBytes(with.readBytes())
        }

        override fun freeBytes() = free
    }

    private lateinit var files: FakeFiles
    private lateinit var editor: TagEditor

    @Before fun setUp() {
        files = FakeFiles()
        editor = TagEditor(files, workDir)
    }

    @After fun nothingStaysOpen() = assertEquals(0, files.open)

    private fun assertUnchanged(uri: String) = assertArrayEquals(tone, files.file(uri).readBytes())
    private fun leftOver() = workDir.list().orEmpty().toList()

    @Test fun edit_replacesTheFile() = runBlocking {
        val result = editor.edit(listOf(files.add("a")), edit)
        assertEquals(EditResult(changed = listOf("a")), result)
        assertTrue(String(files.file("a").readBytes(), Charsets.ISO_8859_1).startsWith("ID3"))
        assertEquals(emptyList<String>(), leftOver())
        assertEquals(emptyList<EditedSong>(), editor.interrupted())
    }

    @Test fun aNewFileWithOtherSound_isNeverUsed() = runBlocking {
        editor = TagEditor(files, workDir) { source, target, _ -> target.writeBytes(source.readBytes().also { it[5_000]++ }) }
        assertEquals(EditResult(failed = listOf("a")), editor.edit(listOf(files.add("a")), edit))
        assertUnchanged("a")
        assertEquals(0, files.writes)
        assertEquals(emptyList<String>(), leftOver())
    }

    @Test fun whenWritingFails_theOldFileIsWrittenBack() = runBlocking {
        files.broken = 1
        assertEquals(EditResult(failed = listOf("a")), editor.edit(listOf(files.add("a")), edit))
        assertUnchanged("a")
        assertEquals(emptyList<String>(), leftOver())
    }

    @Test fun whenThatFailsToo_itCanBeRestoredLater() = runBlocking {
        files.broken = 2
        val song = files.add("a")
        assertEquals(EditResult(failed = listOf("a")), editor.edit(listOf(song), edit))
        assertEquals(1_000L, files.file("a").length())

        val later = TagEditor(files, workDir) // After a new start of the app.
        assertEquals(listOf(song), later.interrupted())
        files.broken = 1
        assertEquals("still broken", false, later.restore())
        assertEquals(listOf(song), later.interrupted())
        assertEquals(true, later.restore())
        assertUnchanged("a")
        assertEquals(emptyList<EditedSong>(), later.interrupted())
        assertEquals(emptyList<String>(), leftOver())
    }

    /** Another edit would take the damaged file for the good one. */
    @Test fun aDamagedSong_isNotEditedAgain() = runBlocking {
        files.broken = 2
        val song = files.add("a")
        editor.edit(listOf(song), edit)
        assertEquals(EditResult(failed = listOf("a")), editor.edit(listOf(song), edit))
        editor.restore()
        assertUnchanged("a")
    }

    @Test fun theAppEnds_whileItWrites() = runBlocking {
        val song = files.add("a")
        val write = files.write
        files.write = { uri, _ ->
            files.file(uri).writeBytes(ByteArray(10))
            throw ThreadDeath()
        }
        try {
            TagEditor(files, workDir).edit(listOf(song), edit)
        } catch (_: ThreadDeath) {
        }
        files.write = write
        assertEquals(listOf(song), editor.interrupted())
        assertTrue(editor.restore())
        assertUnchanged("a")
    }

    /** Then the song wasn't touched yet, and there is nothing to restore. */
    @Test fun theAppEnds_beforeItWrites() = runBlocking {
        val song = files.add("a")
        try {
            TagEditor(files, workDir) { _, _, _ -> throw ThreadDeath() }.edit(listOf(song), edit)
        } catch (_: ThreadDeath) {
        }
        assertEquals(emptyList<EditedSong>(), editor.interrupted())
        assertEquals(listOf("a"), editor.edit(listOf(song), edit).changed)
        assertEquals(emptyList<String>(), leftOver())
    }

    /** The app can end between the last byte and the deletion of the note, or before the first byte. The song is fine then. */
    @Test fun aSongThatIsTheSameAsItsCopy_isNotDamaged() = runBlocking {
        files.write = { _, _ -> throw IOException("not one byte was written") }
        assertEquals(EditResult(failed = listOf("a")), editor.edit(listOf(files.add("a")), edit))
        assertEquals(emptyList<EditedSong>(), editor.interrupted())
        assertEquals(emptyList<String>(), leftOver())
        assertUnchanged("a")
    }

    @Test fun withoutPermission_nothingIsTouched_andNothingIsDamaged() = runBlocking {
        files.allowed = false
        assertEquals(EditResult(failed = listOf("a", "b")), editor.edit(listOf(files.add("a"), files.add("b")), edit))
        assertEquals(0, files.writes)
        assertEquals(emptyList<EditedSong>(), editor.interrupted())
        assertEquals(emptyList<String>(), leftOver())
    }

    /** Android's permission goes when the screen that asked for it is closed. A song that is open by then can still be written. */
    @Test fun thePermissionEnds_whileItEdits() = runBlocking {
        val songs = listOf(files.add("a"), files.add("b"), files.add("c"))
        assertEquals(EditResult(changed = listOf("a", "b", "c")), editor.edit(songs, edit) { files.allowed = false })
        assertEquals(emptyList<String>(), leftOver())
    }

    /** The player reads it again then. */
    @Test fun aSong_isClosedBeforeItIsReported() = runBlocking {
        val open = ArrayList<Int>()
        editor.edit(listOf(files.add("a"), files.add("b")), edit) { open += files.open }
        assertEquals(listOf(1, 0), open)
    }

    @Test fun copiesWithoutANote_areDeletedAtTheNextStart() = runBlocking {
        workDir.mkdirs()
        File(workDir, "new").writeBytes(tone)
        File(workDir, "0000abcd.song").writeBytes(tone)
        assertEquals(emptyList<EditedSong>(), editor.interrupted())
        assertEquals(emptyList<String>(), leftOver())
    }

    /** Nothing can be restored then, and the song would never be editable again. */
    @Test fun aNoteWithoutItsCopy_isForgotten() = runBlocking {
        files.broken = 2
        val song = files.add("a")
        editor.edit(listOf(song), edit)
        workDir.listFiles()!!.single { it.name.endsWith(".song") }.delete()
        assertEquals(emptyList<EditedSong>(), editor.interrupted())
        assertEquals(emptyList<String>(), leftOver())
    }

    /** On a memory card that was taken out, for example. The copy waits until the song is back. */
    @Test fun aSongThatIsAway_isNotAskedAbout() = runBlocking {
        files.broken = 2
        val song = files.add("a")
        editor.edit(listOf(song), edit)
        files.file("a").renameTo(File(folder.root, "away"))
        assertEquals(emptyList<EditedSong>(), editor.interrupted())
        File(folder.root, "away").renameTo(files.file("a"))
        assertEquals(listOf(song), editor.interrupted())
    }

    @Test fun withoutSpaceForTwoCopies_nothingIsTouched() = runBlocking {
        val songs = listOf(files.add("a"), files.add("b", tone + ByteArray(20_000)))
        files.free = 2 * (tone.size + 20_000L)
        assertEquals(EditResult(notEnoughSpace = true), editor.edit(songs, edit))
        assertUnchanged("a")
        assertEquals(0, files.writes)
    }

    @Test fun theOthersAreStillEdited() = runBlocking {
        val songs = listOf(files.add("a"), files.add("text", "only text, no music".toByteArray()), EditedSong("gone", "Gone"), files.add("b"))
        assertEquals(EditResult(changed = listOf("a", "b"), refused = listOf("text"), failed = listOf("gone")), editor.edit(songs, edit))
        assertEquals("only text, no music", files.file("text").readText())
        assertEquals(emptyList<String>(), leftOver())
    }
}
