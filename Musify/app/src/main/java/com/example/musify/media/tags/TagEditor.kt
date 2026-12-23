package com.example.musify.media.tags

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

/** The songs' files, wherever they are. Everything here can throw. */
interface SongFiles {
    fun size(uri: String): Long
    fun read(uri: String): InputStream

    /** Makes the song's file the same as [with]. If this throws, the file can be anything. */
    fun replace(uri: String, with: File)

    /** In the storage where the copies are made. */
    fun freeBytes(): Long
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

    /** [onWritten] gets the uri of each song right after its file has changed. */
    suspend fun edit(songs: List<EditedSong>, edit: TagEdit, onWritten: (String) -> Unit = {}): EditResult = locked {
        cleanUp()
        val largest = songs.maxOfOrNull { runCatching { files.size(it.uri) }.getOrDefault(0) } ?: 0
        if (files.freeBytes() < 2 * largest + SPARE_BYTES) return@locked EditResult(notEnoughSpace = true)

        val changed = ArrayList<String>()
        val refused = ArrayList<String>()
        val failed = ArrayList<String>()
        for (song in songs) {
            try {
                edit(song, edit)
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

    private fun edit(song: EditedSong, edit: TagEdit) {
        if (noteOf(song.uri).exists()) throw IOException("damaged by an earlier edit")
        val copy = copyOf(song.uri)
        files.read(song.uri).use { input -> copy.writeSafely { input.copyTo(it, BUFFER) } }
        val new = File(workDir, NEW)
        write(copy, new, edit)
        if (audioHash(copy) != audioHash(new)) throw IOException("the new file has other sound")

        // The note must never be half written, so it gets its name at the end. With it, the song counts as damaged.
        val note = File(workDir, NEW + NOTE)
        note.writeSafely { it.write("${song.uri}\n${song.title}".toByteArray()) }
        if (!note.renameTo(noteOf(song.uri))) throw IOException("no note")
        try {
            replace(song.uri, new)
        } catch (e: Exception) {
            replace(song.uri, copy) // If this throws too, the note and the copy stay.
            noteOf(song.uri).delete()
            throw IOException("couldn't be written", e)
        }
        noteOf(song.uri).delete()
    }

    private fun replace(uri: String, with: File) {
        files.replace(uri, with)
        if (!files.read(uri).use { it.hasSameBytes(with) }) throw IOException("not what was written")
    }

    /** The songs that an edit left damaged, as far as they can be reached now. */
    suspend fun interrupted(): List<EditedSong> = locked { notes().filter { runCatching { files.size(it.uri) }.isSuccess } }

    /** Puts the old files back. False if that failed for one of them; its copy is kept. */
    suspend fun restore(): Boolean = locked {
        notes().filter { runCatching { files.size(it.uri) }.isSuccess }.map { song ->
            runCatching {
                replace(song.uri, copyOf(song.uri))
                noteOf(song.uri).delete()
            }.isSuccess
        }.all { it }.also { cleanUp() }
    }

    private fun notes(): List<EditedSong> = workDir.listFiles().orEmpty().filter { it.name.endsWith(NOTE) && it.name != NEW + NOTE }.map { note ->
        val (uri, title) = note.readText().split('\n', limit = 2)
        EditedSong(uri, title)
    }

    /** Deletes everything that no note needs. */
    private fun cleanUp() {
        val needed = notes().flatMap { listOf(noteOf(it.uri), copyOf(it.uri)) }
        for (file in workDir.listFiles().orEmpty()) if (file !in needed) file.delete()
    }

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
