package com.skystone1000.offstream.media.tags

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/*
 * An M4A file is made of boxes: a size, a type of four letters, and the content, which can be more boxes. The sound is in "mdat".
 * The index, "moov", says where in the file each piece of it is, and also has the tags, in moov/udta/meta/ilst. If the index comes
 * first, longer tags push the sound back, and all those places have to move with it.
 */

private const val JPEG = 13
private const val UTF_8 = 1
private const val NUMBERS = 0

private class TopBox(val type: String, val start: Long, val content: Long, val end: Long)

/** A box in memory, with its header. */
private class Box(val type: String, val raw: ByteArray) {
    val content get() = raw.copyOfRange(8, raw.size)
}

private fun ByteArray.typeAt(at: Int) = String(this, at, 4, Charsets.ISO_8859_1)
private fun ByteArray.intAt(at: Int) = ByteBuffer.wrap(this).getInt(at)

private fun box(type: String, content: ByteArray): Box {
    val raw = ByteBuffer.allocate(8 + content.size).putInt(8 + content.size).put(type.toByteArray(Charsets.ISO_8859_1)).put(content)
    return Box(type, raw.array())
}

private fun List<Box>.join() = ByteArrayOutputStream().also { out -> forEach { out.write(it.raw) } }.toByteArray()

/** Android writes zeros over a recorded place before an app without permission for it may read the file. Saving that would really delete it. */
private const val HIDDEN = "\u0000\u0000\u0000\u0000"

private fun boxes(bytes: ByteArray): MutableList<Box> {
    val all = ArrayList<Box>()
    var at = 0
    while (at < bytes.size) {
        val size = bytes.intAt(at)
        if (size < 8 || size > bytes.size - at) cantEdit("a box of $size bytes")
        if (bytes.typeAt(at + 4) == HIDDEN) cantEdit("something is hidden")
        all += Box(bytes.typeAt(at + 4), bytes.copyOfRange(at, at + size))
        at += size
    }
    return all
}

private class Mp4(file: RandomAccessFile) {
    val top = ArrayList<TopBox>()
    val index: TopBox
    val content: MutableList<Box>
    val sound: List<TopBox>

    init {
        var at = 0L
        while (at < file.length()) {
            val header = file.bytes(at, at + 8)
            val small = header.intAt(0).toLong() and 0xFFFFFFFFL
            val (size, headerSize) = when (small) {
                0L -> file.length() - at to 8 // Up to the end of the file.
                1L -> ByteBuffer.wrap(file.bytes(at + 8, at + 16)).long to 16
                else -> small to 8
            }
            if (size < headerSize || size > file.length() - at) cantEdit("cut off")
            top += TopBox(header.typeAt(4), at, at + headerSize, at + size)
            at += size
        }
        index = top.singleOrNull { it.type == "moov" } ?: cantEdit("no index")
        if (index.content - index.start != 8L) cantEdit("a very large index")
        content = boxes(file.bytes(index.content, index.end))
        sound = top.filter { it.type == "mdat" }
        // Files for streaming have many small indexes, which point to places in the file in their own ways.
        if (sound.isEmpty() || top.any { it.type in setOf("moof", "sidx", "mfra") } || content.any { it.type == "mvex" }) cantEdit("made for streaming")
    }
}

/** Changes the places in the file that a track's index names. */
private fun moved(track: Box, move: (Long) -> Long): Box {
    val raw = track.raw.copyOf()
    val buffer = ByteBuffer.wrap(raw)
    fun visit(from: Int, to: Int) {
        var at = from
        while (at < to) {
            val size = buffer.getInt(at)
            if (size < 8 || size > to - at) cantEdit("a box of $size bytes")
            when (raw.typeAt(at + 4)) {
                "mdia", "minf", "stbl" -> visit(at + 8, at + size)
                "stco" -> repeat(buffer.getInt(at + 12)) {
                    val place = at + 16 + it * 4
                    if (place + 4 > at + size) cantEdit("a wrong index")
                    val new = move(buffer.getInt(place).toLong() and 0xFFFFFFFFL)
                    if (new > 0xFFFFFFFFL) cantEdit("too large")
                    buffer.putInt(place, new.toInt())
                }
                "co64" -> repeat(buffer.getInt(at + 12)) {
                    val place = at + 16 + it * 8
                    if (place + 8 > at + size) cantEdit("a wrong index")
                    buffer.putLong(place, move(buffer.getLong(place)))
                }
                "saio" -> cantEdit("protected")
            }
            at += size
        }
    }
    visit(8, raw.size)
    return Box(track.type, raw)
}

/** The sound, and the tracks, with places counted from the start of the sound. */
internal fun mp4Sound(file: RandomAccessFile): List<Piece> {
    val mp4 = Mp4(file)
    val starts = LongArray(mp4.sound.size)
    for (i in 1 until starts.size) starts[i] = starts[i - 1] + mp4.sound[i - 1].let { it.end - it.content }
    val tracks = mp4.content.filter { it.type == "trak" }.map { track ->
        moved(track) { place ->
            val i = mp4.sound.indexOfFirst { place >= it.content && place < it.end }
            if (i < 0) cantEdit("the index points outside the sound")
            starts[i] + place - mp4.sound[i].content
        }
    }
    return tracks.map { Piece.New(it.raw) } + mp4.sound.map { Piece.Old(it.content, it.end) }
}

internal fun withMp4Tags(file: RandomAccessFile, edit: TagEdit): List<Piece> {
    val mp4 = Mp4(file)
    if (edit == TagEdit()) return listOf(Piece.Old(0, file.length()))
    val content = mp4.content
    if (content.count { it.type == "udta" } > 1) cantEdit("tags twice")
    val old = content.firstOrNull { it.type == "udta" }
    val new = box("udta", withTags(old?.content, edit))
    if (old != null) content[content.indexOf(old)] = new else content += new

    val delta = new.raw.size - (old?.raw?.size ?: 0)
    val index = box("moov", content.map { if (it.type == "trak") moved(it) { place -> if (place >= mp4.index.end) place + delta else place } else it }.join())
    return listOf(Piece.Old(0, mp4.index.start), Piece.New(index.raw), Piece.Old(mp4.index.end, file.length()))
}

private fun withTags(old: ByteArray?, edit: TagEdit): ByteArray {
    // QuickTime ends the list with four zeros.
    val hasEnd = old != null && old.size >= 4 && old.intAt(old.size - 4) == 0 && runCatching { boxes(old) }.isFailure
    val all = if (old == null) ArrayList() else boxes(if (hasEnd) old.copyOf(old.size - 4) else old)
    if (all.count { it.type == "meta" } > 1) cantEdit("tags twice")
    val meta = all.firstOrNull { it.type == "meta" }
    val new = box("meta", withList(meta?.content, edit))
    if (meta != null) all[all.indexOf(meta)] = new else all += new
    return all.join() + if (hasEnd) ByteArray(4) else ByteArray(0)
}

private fun withList(old: ByteArray?, edit: TagEdit): ByteArray {
    // "meta" has a version before its boxes, except in files by QuickTime.
    val start = if (old != null && old.size >= 8 && old.typeAt(4) == "hdlr") ByteArray(0) else old?.copyOf(4) ?: ByteArray(4)
    val all = if (old == null) ArrayList() else boxes(old.copyOfRange(start.size, old.size))
    val handler = all.firstOrNull { it.type == "hdlr" }
    if (handler == null) {
        if (all.isNotEmpty()) cantEdit("unknown tags")
        all += box("hdlr", ByteArray(8) + "mdirappl".toByteArray() + ByteArray(9))
    } else if (handler.content.typeAt(8) != "mdir") {
        cantEdit("tags of another kind")
    }
    if (all.count { it.type == "ilst" } > 1) cantEdit("tags twice")
    val list = all.firstOrNull { it.type == "ilst" }
    val new = box("ilst", withItems(list?.let { boxes(it.content) } ?: ArrayList(), edit).join())
    if (list != null) all[all.indexOf(list)] = new else all += new
    return start + all.join()
}

private fun item(type: String, kind: Int, value: ByteArray) = box(type, data(kind, value).raw)

private fun data(kind: Int, value: ByteArray) = box("data", ByteBuffer.allocate(8 + value.size).putInt(kind).putInt(0).put(value).array())

private fun withItems(items: MutableList<Box>, edit: TagEdit): MutableList<Box> {
    fun set(type: String, text: String?, vararg others: String) {
        if (text != null) items.put(if (text.isEmpty()) null else item(type, UTF_8, text.toByteArray())) { it.type == type || it.type in others }
    }
    set("©nam", edit.title)
    set("©ART", edit.artist)
    set("©alb", edit.album)
    set("©day", edit.year)
    set("©gen", edit.genre, "gnre")

    if (edit.trackNumber != null) {
        // Two zeros, the number, how many there are, and two more zeros.
        val old = items.firstOrNull { it.type == "trkn" }?.let { boxes(it.content).first { data -> data.type == "data" }.content.drop(8) }
        val new = if (edit.trackNumber.isEmpty()) null else {
            val number = edit.trackNumber.toIntOrNull()?.takeIf { it in 0..0xFFFF } ?: cantEdit("track ${edit.trackNumber}")
            val value = ByteArray(8)
            if (old != null && old.size >= 6) for (i in 4..5) value[i] = old[i]
            value[2] = (number ushr 8).toByte()
            value[3] = number.toByte()
            item("trkn", NUMBERS, value)
        }
        items.put(new) { it.type == "trkn" }
    }

    if (edit.cover != CoverEdit.Keep) {
        // One item has all pictures. They don't say what they show, so the first is the cover.
        val pictures = items.firstOrNull { it.type == "covr" }?.let { boxes(it.content) } ?: ArrayList()
        pictures.putCover((edit.cover as? CoverEdit.Replace)?.let { data(JPEG, it.jpeg) }) { if (it.type == "data") 0 else null }
        val at = items.indexOfFirst { it.type == "covr" }
        when {
            pictures.isEmpty() -> if (at >= 0) items.removeAt(at)
            at >= 0 -> items[at] = box("covr", pictures.join())
            else -> items += box("covr", pictures.join())
        }
    }
    return items
}
