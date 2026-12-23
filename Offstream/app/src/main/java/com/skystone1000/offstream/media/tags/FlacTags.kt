package com.skystone1000.offstream.media.tags

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.RandomAccessFile

/*
 * A FLAC file starts with blocks: a type, a size, and the content. One of them has the tags as lines such as "TITLE=Glass Highway",
 * and each picture is a block of its own. The sound follows after the last one.
 */

private const val STREAM_INFO = 0
private const val COMMENTS = 4
private const val PICTURE = 6

private class FlacBlock(val type: Int, val content: Piece, val size: Int)

private fun newBlock(type: Int, content: ByteArray): FlacBlock {
    if (content.size > 0xFFFFFF) cantEdit("too large")
    return FlacBlock(type, Piece.New(content), content.size)
}

private class Flac(private val file: RandomAccessFile) {
    val blocks = ArrayList<FlacBlock>()
    val start: Long

    init {
        var at = 4L
        do {
            val header = file.bytes(at, at + 4)
            val size = (header[1].toInt() and 0xFF shl 16) or (header[2].toInt() and 0xFF shl 8) or (header[3].toInt() and 0xFF)
            at += 4
            blocks += FlacBlock(header[0].toInt() and 0x7F, Piece.Old(at, at + size), size)
            at += size
        } while (header[0] >= 0)
        start = at
        if (blocks[0].type != STREAM_INFO || blocks[0].size != 34) cantEdit("no stream info")
        val sound = file.bytes(start, start + 2)
        if (sound[0] != 0xFF.toByte() || sound[1].toInt() and 0xFE != 0xF8) cantEdit("no FLAC sound after the tags")
    }

    fun read(block: FlacBlock) = when (val content = block.content) {
        is Piece.New -> content.bytes
        is Piece.Old -> file.bytes(content.from, content.to)
    }

    fun pictureType(block: FlacBlock): Int? = if (block.type != PICTURE) null else read(block).let { Reader(it).bigInt() }
}

private class Reader(private val bytes: ByteArray) {
    var at = 0
    fun bigInt() = Integer.reverseBytes(int())
    fun int(): Int = (3 downTo 0).fold(0) { n, i -> (n shl 8) or (bytes[at + i].toInt() and 0xFF) }.also { at += 4 }
    fun rest() = bytes.copyOfRange(at, bytes.size)
    fun block(): ByteArray {
        val size = int()
        if (size < 0 || size > bytes.size - at) cantEdit("wrong size")
        return bytes.copyOfRange(at, at + size).also { at += size }
    }
}

private fun DataOutputStream.writeLittle(n: Int) = writeInt(Integer.reverseBytes(n))

internal fun flacSound(file: RandomAccessFile): List<Piece> = Flac(file).let { listOf(it.blocks[0].content, Piece.Old(it.start, file.length())) }

internal fun withFlacTags(file: RandomAccessFile, edit: TagEdit): List<Piece> {
    val flac = Flac(file)
    if (edit == TagEdit()) return listOf(Piece.Old(0, file.length()))
    val blocks = flac.blocks
    if (blocks.count { it.type == COMMENTS } > 1) cantEdit("tags twice")
    val old = blocks.firstOrNull { it.type == COMMENTS }
    val new = newBlock(COMMENTS, withLines(old?.let(flac::read), edit))
    if (old != null) blocks[blocks.indexOf(old)] = new else blocks.add(1, new)

    when (val cover = edit.cover) {
        CoverEdit.Keep -> Unit
        CoverEdit.Remove -> blocks.putCover(null, flac::pictureType)
        is CoverEdit.Replace -> blocks.putCover(newBlock(PICTURE, picture(cover.jpeg)), flac::pictureType)
    }

    return buildList {
        add(Piece.Old(0, 4))
        blocks.forEachIndexed { i, block ->
            val type = if (i == blocks.lastIndex) block.type or 0x80 else block.type
            add(Piece.New(byteArrayOf(type.toByte(), (block.size ushr 16).toByte(), (block.size ushr 8).toByte(), block.size.toByte())))
            add(block.content)
        }
        add(Piece.Old(flac.start, file.length()))
    }
}

private fun withLines(old: ByteArray?, edit: TagEdit): ByteArray {
    val reader = Reader(old ?: ByteArray(8))
    val program = reader.block()
    val lines = ArrayList<ByteArray>()
    val count = reader.int()
    if (count < 0) cantEdit("$count lines")
    repeat(count) { lines += reader.block() }
    if (reader.rest().any { it != 0.toByte() }) cantEdit("more lines than it says")

    fun name(line: ByteArray) = String(line, Charsets.UTF_8).substringBefore('=').uppercase()
    fun set(name: String, text: String?, vararg others: String) {
        if (text != null) lines.put(if (text.isEmpty()) null else "$name=$text".toByteArray()) { name(it) == name || name(it) in others }
    }
    set("TITLE", edit.title)
    set("ARTIST", edit.artist)
    set("ALBUM", edit.album)
    set("TRACKNUMBER", edit.trackNumber?.let { number -> keepTotal(number, lines.firstOrNull { name(it) == "TRACKNUMBER" }?.let { String(it, Charsets.UTF_8).substringAfter('=') }) })
    set("DATE", edit.year)
    set("YEAR", edit.year) // Not a standard name, but the one that Android reads.
    set("GENRE", edit.genre)

    val out = ByteArrayOutputStream()
    DataOutputStream(out).apply {
        writeLittle(program.size)
        write(program)
        writeLittle(lines.size)
        for (line in lines) {
            writeLittle(line.size)
            write(line)
        }
    }
    return out.toByteArray()
}

private fun picture(jpeg: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    DataOutputStream(out).apply {
        writeInt(FRONT_COVER)
        writeInt("image/jpeg".length)
        writeLatin("image/jpeg")
        writeInt(0) // No description.
        repeat(4) { writeInt(0) } // Width, height and colors. The picture says them itself, and 0 means just that.
        writeInt(jpeg.size)
        write(jpeg)
    }
    return out.toByteArray()
}
