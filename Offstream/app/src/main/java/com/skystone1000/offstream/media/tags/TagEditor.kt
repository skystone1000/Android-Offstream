package com.skystone1000.offstream.media.tags

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

/** The songs' files, wherever they are. Everything here can throw. */
interface SongFiles {
    /** Only what everybody may see: Android hides a recorded place from it. */
    fun read(uri: String): InputStream

    /** For reading everything, and for writing. Needs Android's permission, but only at this moment. */
    fun open(uri: String): SongFile

    /** In the storage where the copies are made. */
    fun freeBytes(): Long
}

interface SongFile : Closeable {
    val size: Long

    /** From the start each time. */
    fun read(): InputStream

    /** Makes the song's file the same as [with]. If this throws, the file can be anything. */
    fun replace(with: File)
}

/** [title] is kept, because a damaged file may not say it any more. */
data class EditedSong(val uri: String, val title: String)

/** The uris by what became of them. [refused] are files whose tags aren't understood, [failed] is everything else. */
data class EditResult(
    val changed: List<String> = emptyList(),
    val refused: List<String> = emptyList(),
    val failed: List<String> = emptyList(),
    val notEnoughSpace: Boolean = false,
)

/**
 * Changes tags without risking a song. The new file is made in [workDir] and checked there. Before the song itself is written to,
 * [workDir] has a copy of it and a note about it, and both stay until the new file is in place and was read back. So whatever happens, even an
 * empty battery, the old file can be put back: right away, or with [restore] at the next start.
 */
class TagEditor(
    private val files: SongFiles,
    private val workDir: File,
    private val write: (source: File, target: File, edit: TagEdit) -> Unit = ::writeTags,
) {
    private val oneAtATime = Mutex()

    private fun name(uri: String) = "%08x".format(uri.hashCode())
    private fun copyOf(uri: String) = File(workDir, name(uri) + COPY)
    private fun noteOf(uri: String) = File(workDir, name(uri) + NOTE)

    /**
     * [onWritten] gets the uri of each song right after its file has changed. All songs are opened at the start, because Android's permission
     * ends with the screen that asked for it. An open file can still be written to.
     */
    suspend fun edit(songs: List<EditedSong>, edit: TagEdit, onWritten: (String) -> Unit = {}): EditResult = locked {
        cleanUp()
        withOpen(songs) { open ->
            val largest = open.values.maxOfOrNull { it?.size ?: 0 } ?: 0
            if (files.freeBytes() < 2 * largest + SPARE_BYTES) return@withOpen EditResult(notEnoughSpace = true)

            val changed = ArrayList<String>()
            val refused = ArrayList<String>()
            val failed = ArrayList<String>()
            for ((song, file) in open) {
                try {
                    (file ?: throw IOException("can't be opened")).use { edit(song, it, edit) }
                    changed += song.uri
                    onWritten(song.uri)
                } catch (_: CantEditException) {
                    refused += song.uri
                } catch (_: Exception) {
                    failed += song.uri
                }
                cleanUp()
            }
            EditResult(changed, refused, failed)
        }
    }

    /** Null for a song that can't be opened. */
    private fun <T> withOpen(songs: List<EditedSong>, block: (Map<EditedSong, SongFile?>) -> T): T {
        val open = LinkedHashMap<EditedSong, SongFile?>()
        try {
            for (song in songs) open[song] = runCatching { files.open(song.uri) }.getOrNull()
            return block(open)
        } finally {
            open.values.forEach { runCatching { it?.close() } }
        }
    }

    private fun edit(song: EditedSong, file: SongFile, edit: TagEdit) {
        if (noteOf(song.uri).exists()) throw IOException("damaged by an earlier edit")
        val copy = copyOf(song.uri)
        file.read().use { input -> copy.writeSafely { input.copyTo(it, BUFFER) } }
        val new = File(workDir, NEW)
        write(copy, new, edit)
        if (audioHash(copy) != audioHash(new)) throw IOException("the new file has other sound")

        // The note must never be half written, so it gets its name at the end. With it, the song counts as damaged.
        val note = File(workDir, NEW + NOTE)
        note.writeSafely { it.write("${song.uri}\n${song.title}".toByteArray()) }
        if (!note.renameTo(noteOf(song.uri))) throw IOException("no note")
        syncWorkDir()
        try {
            replace(file, new)
        } catch (e: Exception) {
            replace(file, copy) // If this throws too, the note and the copy stay.
            noteOf(song.uri).delete()
            throw IOException("couldn't be written", e)
        }
        noteOf(song.uri).delete()
    }

    private fun replace(file: SongFile, with: File) {
        file.replace(with)
        if (!file.read().use { it.hasSameBytes(with) }) throw IOException("not what was written")
    }

    /** The songs that an edit left damaged, as far as they can be reached now. */
    suspend fun interrupted(): List<EditedSong> = locked { damaged().also { cleanUp() } }

    /** Puts the old files back. False if that failed for one of them; its copy is kept. */
    suspend fun restore(): Boolean = locked {
        withOpen(damaged()) { open ->
            open.map { (song, file) ->
                runCatching {
                    replace(checkNotNull(file), copyOf(song.uri))
                    noteOf(song.uri).delete()
                }.isSuccess
            }.all { it }
        }.also { cleanUp() }
    }

    /** Forgets songs that are the same as their copy: the edit ended before the first byte was written, or after the old file was back. */
    private fun damaged(): List<EditedSong> = notes().filter { song ->
        val isWhole = runCatching { files.read(song.uri).use { it.hasSameBytes(copyOf(song.uri)) } }
        if (isWhole.getOrNull() == true) noteOf(song.uri).delete()
        isWhole.getOrNull() == false
    }

    private fun notes(): List<EditedSong> = workDir.listFiles().orEmpty().filter { it.name.endsWith(NOTE) && it.name != NEW + NOTE }.map { note ->
        val (uri, title) = note.readText().split('\n', limit = 2)
        EditedSong(uri, title)
    }.filter { copyOf(it.uri).exists() }

    /** Deletes everything that no note needs. */
    private fun cleanUp() {
        val needed = notes().flatMap { listOf(noteOf(it.uri), copyOf(it.uri)) }
        for (file in workDir.listFiles().orEmpty()) if (file !in needed) file.delete()
    }

    /** A new name is only safe in the storage once its folder is. */
    private fun syncWorkDir() = FileChannel.open(workDir.toPath(), StandardOpenOption.READ).use { it.force(true) }

    private suspend fun <T> locked(block: () -> T): T = withContext(Dispatchers.IO) {
        oneAtATime.withLock {
            workDir.mkdirs()
            block()
        }
    }

    private companion object {
        const val COPY = ".song"
        const val NOTE = ".note"
        const val NEW = "new"
        const val BUFFER = 256 * 1024

        /** For a new cover, and so that the phone isn't completely full. */
        const val SPARE_BYTES = 20L * 1024 * 1024
    }
}

/** Only returns once it is really in the storage, and not only on its way there. */
private fun File.writeSafely(write: (FileOutputStream) -> Unit) = FileOutputStream(this).use {
    write(it)
    it.fd.sync()
}

private fun InputStream.hasSameBytes(file: File): Boolean = file.inputStream().buffered().use { other ->
    val mine = buffered()
    do {
        val byte = mine.read()
        if (byte != other.read()) return@use false
    } while (byte >= 0)
    true
}
