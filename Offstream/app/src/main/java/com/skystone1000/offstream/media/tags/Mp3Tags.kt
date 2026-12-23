package com.skystone1000.offstream.media.tags

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.RandomAccessFile

/*
 * ID3 tags. The usual ones, version 2, are frames at the start of the file: a name of four letters, a size, flags, and the content.
 * Version 1 is a block of 128 bytes at the end, which old players read.
 */

private const val HEADER = 10
private const val OLD_BLOCK = 128
private const val UTF_16 = 1
private const val UTF_8 = 3

/** Whether two bytes start a frame of MPEG layer 3. AAC without a container and layer 2 start almost the same way. */
internal fun isMp3Frame(first: Byte, second: Byte): Boolean {
    val bits = second.toInt() and 0xFF
    return first == 0xFF.toByte() && bits and 0xE0 == 0xE0 && bits and 0x18 != 0x08 && bits and 0x06 == 0x02
}

/** [raw] with its header. */
private class Frame(val id: String, val raw: ByteArray) {
    /** Compressed or encrypted ones, for example. */
    val isSpecial get() = raw[9].toInt() != 0
    val content get() = raw.copyOfRange(HEADER, raw.size)
}

/** Where the sound is: after the tags at the start, and before the old block at the end. */
private class Mp3(file: RandomAccessFile) {
    /** 3 or 4, or null without tags at the start. */
    val version: Int?
    val flags: Int
    val frames: MutableList<Frame>
    val start: Long
    val end: Long
    val oldBlock: ByteArray?

    init {
        val header = file.bytes(0, HEADER.toLong())
        if (String(header, 0, 3, Charsets.ISO_8859_1) == "ID3") {
            version = header[3].toInt()
            flags = header[5].toInt() and 0xFF
            if (version != 3 && version != 4) cantEdit("ID3 version 2.$version")
            // The first changes the bytes of everything in it. The second is an extra header with a checksum.
            if (flags and 0xC0 != 0) cantEdit("ID3 flags $flags")
            val size = size(header, 6, by7 = true)
            frames = frames(file.bytes(HEADER.toLong(), HEADER + size.toLong()), version)
            start = HEADER + size + if (version == 4 && flags and 0x10 != 0) HEADER.toLong() else 0
        } else {
            version = null
            flags = 0
            frames = ArrayList()
            start = 0
        }
        val length = file.length()
        oldBlock = if (length - start > OLD_BLOCK) file.bytes(length - OLD_BLOCK, length).takeIf { String(it, 0, 3, Charsets.ISO_8859_1) == "TAG" } else null
        end = if (oldBlock != null) length - OLD_BLOCK else length

        // Some programs leave more empty space than they say. It stays where it is.
        val sound = file.bytes(start, minOf(end, start + 64 * 1024))
        val first = sound.indexOfFirst { it != 0.toByte() }
        if (first < 0 || first + 1 >= sound.size || !isMp3Frame(sound[first], sound[first + 1])) cantEdit("no MP3 sound after the tags")
    }

    private fun frames(tags: ByteArray, version: Int): MutableList<Frame> {
        val all = ArrayList<Frame>()
        var at = 0
        while (at < tags.size && tags[at] != 0.toByte()) {
            val id = String(tags, at, 4, Charsets.ISO_8859_1)
            if (!id.all { it in 'A'..'Z' || it in '0'..'9' }) cantEdit("frame $id")
            val end = at + HEADER + size(tags, at + 4, by7 = version == 4)
            all += Frame(id, tags.copyOfRange(at, end.also { if (it > tags.size) cantEdit("frame $id is cut off") }))
            at = end
        }
        // Only empty space may follow. Anything else would be lost.
        if ((at until tags.size).any { tags[it] != 0.toByte() }) cantEdit("something behind the tags")
        return all
    }
}

private fun size(bytes: ByteArray, at: Int, by7: Boolean): Int {
    var size = 0L
    for (i in at until at + 4) {
        if (by7 && bytes[i] < 0) cantEdit("wrong size")
        size = (size shl if (by7) 7 else 8) or (bytes[i].toLong() and 0xFF)
    }
    if (size > Int.MAX_VALUE / 2) cantEdit("wrong size")
    return size.toInt()
}

private fun size7(n: Int): ByteArray {
    if (n ushr 28 != 0) cantEdit("too large")
    return byteArrayOf((n ushr 21).toByte(), (n ushr 14 and 127).toByte(), (n ushr 7 and 127).toByte(), (n and 127).toByte())
}

private fun frame(version: Int, id: String, write: DataOutputStream.() -> Unit): Frame {
    val content = ByteArrayOutputStream().also { DataOutputStream(it).write() }.toByteArray()
    val raw = ByteArrayOutputStream()
    DataOutputStream(raw).apply {
        writeLatin(id)
        if (version == 4) write(size7(content.size)) else writeInt(content.size)
        writeShort(0)
        write(content)
    }
    return Frame(id, raw.toByteArray())
}

/** 2.3 doesn't know UTF-8 yet. */
private fun DataOutputStream.writeText(version: Int, text: String) {
    writeByte(if (version == 4) UTF_8 else UTF_16)
    if (version == 4) write(text.toByteArray()) else {
        writeShort(0xFFFE)
        write(text.toByteArray(Charsets.UTF_16LE))
    }
}

private fun textFrame(version: Int, id: String, text: String) = if (text.isEmpty()) null else frame(version, id) { writeText(version, text) }

private fun Frame.text(): String {
    if (isSpecial) cantEdit("$id is packed")
    val content = content
    val charset = when (content.firstOrNull()?.toInt()) {
        null, 0 -> Charsets.ISO_8859_1
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> cantEdit("$id has an unknown encoding")
    }
    return if (content.isEmpty()) "" else String(content, 1, content.size - 1, charset).substringBefore('\u0000')
}

private fun Frame.pictureType(): Int? {
    if (id != "APIC") return null
    if (isSpecial) cantEdit("the picture is packed")
    val content = content
    val end = (1 until content.size).first { content[it] == 0.toByte() }
    return content[end + 1].toInt() and 0xFF
}

internal fun mp3Sound(file: RandomAccessFile): List<Piece> = Mp3(file).let { listOf(Piece.Old(it.start, it.end)) }

internal fun withMp3Tags(file: RandomAccessFile, edit: TagEdit): List<Piece> {
    val mp3 = Mp3(file)
    if (edit == TagEdit()) return listOf(Piece.Old(0, file.length()))
    val version = mp3.version ?: 3
    val frames = mp3.frames
    if (mp3.version == null && mp3.oldBlock != null) frames += oldTags(mp3.oldBlock)

    fun set(id: String, text: String?) {
        if (text != null) frames.put(textFrame(version, id, text)) { it.id == id }
    }
    set("TIT2", edit.title)
    set("TPE1", edit.artist)
    set("TALB", edit.album)
    set("TRCK", edit.trackNumber?.let { number -> keepTotal(number, frames.firstOrNull { it.id == "TRCK" }?.text()) })
    set("TYER", edit.year) // Android reads this one, also in 2.4, where the other one replaced it.
    set("TDRC", if (version == 4) edit.year else edit.year?.let { "" })
    set("TCON", edit.genre)
    when (val cover = edit.cover) {
        CoverEdit.Keep -> Unit
        CoverEdit.Remove -> frames.putCover(null) { it.pictureType() }
        is CoverEdit.Replace -> frames.putCover(frame(version, "APIC") {
            writeByte(0)
            writeLatin("image/jpeg\u0000")
            writeByte(FRONT_COVER)
            writeByte(0) // No description.
            write(cover.jpeg)
        }) { it.pictureType() }
    }

    val tags = ByteArrayOutputStream()
    if (frames.isNotEmpty()) DataOutputStream(tags).apply { // Tags without a single frame aren't allowed.
        writeLatin("ID3")
        writeByte(version)
        writeByte(0)
        writeByte(mp3.flags and 0x20) // "Experimental" is only a remark. A copy of the header at the end isn't written again.
        write(size7(frames.sumOf { it.raw.size }))
        for (frame in frames) write(frame.raw)
    }
    return listOfNotNull(Piece.New(tags.toByteArray()), Piece.Old(mp3.start, mp3.end), mp3.oldBlock?.let { Piece.New(withEdit(it, edit)) })
}

private const val TITLE = 3
private const val ARTIST = 33
private const val ALBUM = 63
private const val YEAR = 93
private const val COMMENT = 97
private const val GENRE = 127

private fun ByteArray.field(at: Int, size: Int) = String(this, at, size, Charsets.ISO_8859_1).substringBefore('\u0000').trim()

/** A track number shortens the comment by two bytes: a zero, and the number. */
private val ByteArray.oldNumber get() = if (this[COMMENT + 28] == 0.toByte()) this[COMMENT + 29].toInt() and 0xFF else 0

/**
 * What the block at the end says, as new tags. Players don't read it any more once there are some. It doesn't say in which alphabet it is, so
 * the same bytes are written again, and a player can guess as before.
 */
private fun oldTags(block: ByteArray): List<Frame> {
    fun textFrame(id: String, text: String) = if (text.isEmpty()) null else frame(3, id) {
        writeByte(0)
        writeLatin(text)
    }
    val genre = block[GENRE].toInt() and 0xFF
    val comment = block.field(COMMENT, 30)
    return listOfNotNull(
        textFrame("TIT2", block.field(TITLE, 30)),
        textFrame("TPE1", block.field(ARTIST, 30)),
        textFrame("TALB", block.field(ALBUM, 30)),
        textFrame("TYER", block.field(YEAR, 4)),
        textFrame("TRCK", block.oldNumber.takeIf { it > 0 }?.toString().orEmpty()),
        textFrame("TCON", if (genre < 192) "($genre)" else ""),
        if (comment.isEmpty()) null else frame(3, "COMM") {
            writeByte(0)
            writeLatin("eng\u0000$comment")
        },
    )
}

private fun withEdit(old: ByteArray, edit: TagEdit): ByteArray {
    val block = old.copyOf()
    fun set(at: Int, size: Int, text: String?) {
        if (text != null) text.toByteArray(Charsets.ISO_8859_1).copyOf(size).copyInto(block, at)
    }
    set(TITLE, 30, edit.title)
    set(ARTIST, 30, edit.artist)
    set(ALBUM, 30, edit.album)
    set(YEAR, 4, edit.year)
    if (edit.trackNumber != null && block[COMMENT + 28] == 0.toByte()) block[COMMENT + 29] = (edit.trackNumber.toIntOrNull()?.takeIf { it < 256 } ?: 0).toByte()
    if (edit.genre != null) block[GENRE] = -1 // It only knows the genres of a fixed list. This is "none of them".
    return block
}
