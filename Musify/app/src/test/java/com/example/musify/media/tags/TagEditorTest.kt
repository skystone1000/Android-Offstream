package com.example.musify.media.tags

import kotlinx.coroutines.runBlocking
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

        override fun size(uri: String): Long = if (file(uri).exists()) file(uri).length() else throw FileNotFoundException(uri)
        override fun read(uri: String): InputStream = file(uri).inputStream()
        override fun replace(uri: String, with: File) {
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
        assertEquals(1_000L, files.size("a"))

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
        val dying = object : SongFiles by files {
            override fun replace(uri: String, with: File) {
                files.file(uri).writeBytes(ByteArray(10))
                throw ThreadDeath()
            }
        }
        try {
            TagEditor(dying, workDir).edit(listOf(song), edit)
        } catch (_: ThreadDeath) {
        }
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
