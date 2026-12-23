package com.skystone1000.offstream.media.tags

import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.DigestOutputStream
import java.security.MessageDigest

/** What to change in a file's tags. Null leaves a tag as it is, and an empty text removes it. */
data class TagEdit(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val trackNumber: String? = null,
    val year: String? = null,
    val genre: String? = null,
    val cover: CoverEdit = CoverEdit.Keep,
)

sealed interface CoverEdit {
    data object Keep : CoverEdit
    data object Remove : CoverEdit
    class Replace(val jpeg: ByteArray) : CoverEdit
}

enum class TagFormat { Mp3, Flac, Mp4 }

/** The tags can't be changed without losing something, or without being sure that the song still plays. */
class CantEditException(message: String, cause: Throwable? = null) : IOException(message, cause)

internal fun cantEdit(why: String): Nothing = throw CantEditException(why)

/** By the first 12 bytes of a file, because its name can say anything. */
fun tagFormat(start: ByteArray): TagFormat? = when {
    start.size < 12 -> null
    start.startsWith("ID3") || isMp3Frame(start[0], start[1]) -> TagFormat.Mp3
    start.startsWith("fLaC") -> TagFormat.Flac
    String(start, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> TagFormat.Mp4
    else -> null
}

private fun ByteArray.startsWith(text: String) = String(this, 0, text.length, Charsets.ISO_8859_1) == text

/**
 * Makes [target], which is [source] with other tags. Everything that isn't edited is copied as it is.
 * Throws [CantEditException] for a file that isn't understood completely, and then leaves no [target] behind.
 */
fun writeTags(source: File, target: File, edit: TagEdit) {
    RandomAccessFile(source, "r").use { file ->
        val pieces = understand {
            when (file.format()) {
                TagFormat.Mp3 -> withMp3Tags(file, edit)
                TagFormat.Flac -> withFlacTags(file, edit)
                TagFormat.Mp4 -> withMp4Tags(file, edit)
            }
        }
        var isDone = false
        try {
            target.outputStream().buffered().use { pieces.writeTo(it, file) }
            isDone = true
        } finally {
            if (!isDone) target.delete()
        }
    }
}

/** Of the sound alone, and of what is needed to find it in the file. Two files with the same one sound the same, whatever their tags are. */
fun audioHash(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    RandomAccessFile(file, "r").use { source ->
        val pieces = understand {
            when (source.format()) {
                TagFormat.Mp3 -> mp3Sound(source)
                TagFormat.Flac -> flacSound(source)
                TagFormat.Mp4 -> mp4Sound(source)
            }
        }
        DigestOutputStream(NoOutput, digest).use { pieces.writeTo(it, source) }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

private object NoOutput : OutputStream() {
    override fun write(b: Int) = Unit
    override fun write(b: ByteArray, off: Int, len: Int) = Unit
}

private fun RandomAccessFile.format(): TagFormat = tagFormat(bytes(0, minOf(12, length()))) ?: cantEdit("not an MP3, FLAC or M4A file")

/** A damaged file can say anything about itself, so whatever goes wrong while reading it means that it isn't understood. */
private fun <T> understand(read: () -> T): T = try {
    read()
} catch (e: EOFException) {
    throw CantEditException("cut off", e)
} catch (e: RuntimeException) {
    throw CantEditException("damaged", e)
}

/** A part of a new file: [New] bytes, or a part of the old file. */
internal sealed interface Piece {
    class New(val bytes: ByteArray) : Piece
    class Old(val from: Long, val to: Long) : Piece
}

private fun List<Piece>.writeTo(out: OutputStream, source: RandomAccessFile) {
    val buffer = ByteArray(256 * 1024)
    for (piece in this) when (piece) {
        is Piece.New -> out.write(piece.bytes)
        is Piece.Old -> {
            source.seek(piece.from)
            var left = piece.to - piece.from
            while (left > 0) {
                val n = source.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                if (n < 0) throw EOFException()
                out.write(buffer, 0, n)
                left -= n
            }
        }
    }
}

/** Far more than any tags need. A damaged file could ask for all the memory there is. */
private const val MOST_BYTES = 64L * 1024 * 1024

internal fun RandomAccessFile.bytes(from: Long, to: Long): ByteArray {
    if (from < 0 || to < from || to > length()) throw EOFException()
    if (to - from > MOST_BYTES) cantEdit("tags of ${to - from} bytes")
    seek(from)
    return ByteArray((to - from).toInt()).also(::readFully)
}

internal fun DataOutputStream.writeLatin(text: String) = write(text.toByteArray(Charsets.ISO_8859_1))

/** Puts [new] where the first of the old ones was, or at the end. Null only removes them. */
internal fun <T> MutableList<T>.put(new: T?, isOld: (T) -> Boolean) {
    val at = indexOfFirst(isOld).takeIf { it >= 0 } ?: size
    removeAll(isOld)
    if (new != null) add(at, new)
}

internal const val FRONT_COVER = 3

/**
 * A file can have several pictures. Most say that they are the front cover. If none does, players show the first one, so that is the cover.
 * The new one becomes the first, because Android shows the first in any case. The others stay.
 */
internal fun <T : Any> MutableList<T>.putCover(new: T?, pictureType: (T) -> Int?) {
    val types = map(pictureType)
    val first = types.indexOfFirst { it != null }
    if (first >= 0) for (i in indices.reversed()) if (types[i] == FRONT_COVER || (FRONT_COVER !in types && i == first)) removeAt(i)
    if (new != null) add(if (first >= 0) first else size, new)
}

/** "7" instead of "3/12" is "7/12". */
internal fun keepTotal(number: String, old: String?): String {
    val total = old?.substringAfter('/', "")?.trim().orEmpty()
    return if (number.isEmpty() || total.isEmpty()) number else "$number/$total"
}
