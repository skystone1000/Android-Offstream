package com.skystone1000.offstream.media.tags

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer

private const val UNICODE = "Ünïcode ♪ 日本語"
private val JPEG = byteArrayOf(-1, -40, -1, -32) + ByteArray(3_000) { it.toByte() }
private val EVERYTHING = TagEdit("$UNICODE 1", "$UNICODE 2", "$UNICODE 3", trackNumber = "7", year = "2021", genre = "Jazz", cover = CoverEdit.Replace(JPEG))

/** The readers here are the test's own, so that a mistake in the writer can't hide behind the same mistake in reading. */
class TagWritingTest {
    @get:Rule val folder = TemporaryFolder()
    private val target get() = File(folder.root, "new")

    private fun sound(name: String) = checkNotNull(javaClass.getResourceAsStream("/$name")).readBytes()

    private fun edited(old: ByteArray, edit: TagEdit): ByteArray {
        val source = folder.newFile().apply { writeBytes(old) }
        writeTags(source, target, edit)
        assertEquals("the sound", audioHash(source), audioHash(target))
        return target.readBytes()
    }

    private fun assertRefused(old: ByteArray, edit: TagEdit = EVERYTHING) {
        val source = folder.newFile().apply { writeBytes(old) }
        assertThrows(CantEditException::class.java) { writeTags(source, target, edit) }
        assertFalse(target.exists())
    }

    // MP3

    private fun id3(version: Int, vararg frames: Pair<String, ByteArray>, flags: Int = 0, padding: Int = 500): ByteArray {
        val body = frames.fold(ByteArray(0)) { all, (id, data) -> all + id.toByteArray() + size(data.size, version == 4) + ByteArray(2) + data } + ByteArray(padding)
        return "ID3".toByteArray() + byteArrayOf(version.toByte(), 0, flags.toByte()) + size(body.size, true) + body
    }

    private fun size(n: Int, by7: Boolean) = if (by7) byteArrayOf((n shr 21 and 127).toByte(), (n shr 14 and 127).toByte(), (n shr 7 and 127).toByte(), (n and 127).toByte()) else ByteBuffer.allocate(4).putInt(n).array()

    private fun sizeAt(b: ByteArray, at: Int, by7: Boolean) = (0..3).fold(0) { n, i -> (n shl if (by7) 7 else 8) or (b[at + i].toInt() and 255) }

    private fun frames(file: ByteArray): List<Pair<String, ByteArray>> {
        assertEquals("ID3", String(file, 0, 3))
        val end = 10 + sizeAt(file, 6, true)
        val all = ArrayList<Pair<String, ByteArray>>()
        var at = 10
        while (at + 10 <= end && file[at] != 0.toByte()) {
            val n = sizeAt(file, at + 4, file[3] == 4.toByte())
            all += String(file, at, 4) to file.copyOfRange(at + 10, at + 10 + n)
            at += 10 + n
        }
        assertTrue("the sound follows right after the tags", file[end] == (-1).toByte())
        return all
    }

    private fun latin(text: String) = byteArrayOf(0) + text.toByteArray(Charsets.ISO_8859_1)
    private fun picture(type: Int, data: ByteArray) = byteArrayOf(0) + "image/png".toByteArray() + byteArrayOf(0, type.toByte(), 0) + data
    private fun text(frame: ByteArray): String = when (frame[0].toInt()) {
        0 -> String(frame, 1, frame.size - 1, Charsets.ISO_8859_1)
        1 -> String(frame, 1, frame.size - 1, Charsets.UTF_16)
        3 -> String(frame, 1, frame.size - 1, Charsets.UTF_8)
        else -> error("encoding ${frame[0]}")
    }.trimEnd('\u0000')

    private fun text(file: ByteArray, id: String) = frames(file).singleOrNull { it.first == id }?.let { text(it.second) }

    private val extras = arrayOf(
        "USLT" to latin("eng\u0000Words of the song"), "TXXX" to latin("replaygain_track_gain\u0000-6.10 dB"), "COMM" to latin("eng\u0000Mine"),
        "APIC" to picture(4, ByteArray(700) { 9 }), "XYZ1" to byteArrayOf(1, 2, 3),
    )
    private val mp3 = sound("tone.mp3")

    private fun fullMp3(version: Int) = id3(version, "TIT2" to latin("Old"), "TPE1" to latin("Old"), "TRCK" to latin("3/12"),
        (if (version == 4) "TDRC" else "TYER") to latin("1999"), "APIC" to picture(3, ByteArray(400) { 5 }), *extras) + mp3

    @Test fun mp3_everyTag_isWritten() {
        for (version in 3..4) {
            val file = edited(fullMp3(version), EVERYTHING)
            assertEquals("the version stays", version, file[3].toInt())
            assertEquals(listOf("$UNICODE 1", "$UNICODE 2", "$UNICODE 3", "7/12", "Jazz"), listOf("TIT2", "TPE1", "TALB", "TRCK", "TCON").map { text(file, it) })
            assertEquals("2.4 has a new name for it, but Android reads the old one", listOf("2021", if (version == 4) "2021" else null), listOf("TYER", "TDRC").map { text(file, it) })
            assertEquals("UTF-8 is new in 2.4", if (version == 4) 3 else 1, frames(file).first { it.first == "TIT2" }.second[0].toInt())
        }
    }

    @Test fun mp3_theRest_survives() {
        for (version in 3..4) {
            val rest = frames(edited(fullMp3(version), EVERYTHING)).filter { (id, data) -> id in listOf("USLT", "TXXX", "COMM", "XYZ1") || (id == "APIC" && data[11].toInt() == 4) }
            assertEquals(extras.map { it.first }, rest.map { it.first })
            extras.zip(rest) { old, new -> assertArrayEquals(old.first, old.second, new.second) }
        }
    }

    @Test fun mp3_anEmptyEdit_changesNothing() {
        val old = frames(fullMp3(3))
        val new = frames(edited(fullMp3(3), TagEdit()))
        assertEquals(old.map { it.first to it.second.toList() }, new.map { it.first to it.second.toList() })
        assertArrayEquals(mp3, edited(mp3, TagEdit()))
    }

    @Test fun mp3_anEmptyText_removesTheTag() {
        val file = edited(fullMp3(4), TagEdit(artist = "", trackNumber = "", year = ""))
        assertEquals(listOf("TIT2", "APIC") + extras.map { it.first }, frames(file).map { it.first })
        assertArrayEquals("nothing left: no tag at all", mp3, edited(id3(3, "TIT2" to latin("Old")) + mp3, TagEdit(title = "")))
    }

    private fun covers(file: ByteArray) = frames(file).filter { it.first == "APIC" }.map { (_, data) ->
        val type = data.drop(1).indexOf(0) + 2
        data[type].toInt() to data.copyOfRange(type + 2, data.size)
    }

    @Test fun mp3_cover_isReplacedAndRemoved() {
        val new = covers(edited(fullMp3(3), TagEdit(cover = CoverEdit.Replace(JPEG))))
        assertEquals(listOf(3, 4), new.map { it.first })
        assertArrayEquals(JPEG, new[0].second)
        assertEquals("the back cover stays", listOf(4), covers(edited(fullMp3(3), TagEdit(cover = CoverEdit.Remove))).map { it.first })
        // Android shows the first picture, whatever it says it is. So that is the one to replace, and the new one comes first.
        val other = edited(id3(3, "APIC" to picture(0, ByteArray(9)), "APIC" to picture(4, ByteArray(9))) + mp3, TagEdit(cover = CoverEdit.Replace(JPEG)))
        assertEquals(listOf(3, 4), covers(other).map { it.first })
        val back = edited(id3(3, "APIC" to picture(4, ByteArray(9)), "APIC" to picture(3, ByteArray(9))) + mp3, TagEdit(cover = CoverEdit.Replace(JPEG)))
        assertEquals(listOf(3, 4), covers(back).map { it.first })
    }

    private fun id3v1(title: String, comment: ByteArray, genre: Int) = "TAG".toByteArray() + title.toByteArray().copyOf(30) +
        "Old artist".toByteArray().copyOf(30) + "Old album".toByteArray().copyOf(30) + "1999".toByteArray() + comment.copyOf(30) + byteArrayOf(genre.toByte())

    @Test fun mp3_withoutTags_getsThem() {
        val file = edited(mp3, EVERYTHING)
        assertEquals(3, file[3].toInt())
        assertEquals("$UNICODE 1", text(file, "TIT2"))
        assertArrayEquals(JPEG, covers(file).single().second)
    }

    /** Players stop reading the old block at the end as soon as there are new tags, so what it says has to move there. */
    @Test fun mp3_theOldBlockAtTheEnd() {
        val comment = "Mine".toByteArray().copyOf(28) + byteArrayOf(0, 5)
        val file = edited(mp3 + id3v1("Old title", comment, genre = 17), TagEdit(title = "Zoë 日", trackNumber = "123"))
        assertEquals(listOf("Zoë 日", "Old artist", "Old album", "123", "1999", "(17)"), listOf("TIT2", "TPE1", "TALB", "TRCK", "TYER", "TCON").map { text(file, it) })
        val end = file.copyOfRange(file.size - 128, file.size)
        assertEquals("TAGZoë ?", String(end, 0, 8, Charsets.ISO_8859_1))
        assertEquals("Old artist", String(end, 33, 10))
        assertEquals("Mine", String(end, 97, 4))
        assertEquals(listOf(0, 123, 17), listOf(125, 126, 127).map { end[it].toInt() })
        assertEquals(mp3.size, file.size - 128 - 10 - sizeAt(file, 6, true))
    }

    /** Nobody says in which alphabet the old block is. A player guesses, and it needs the same bytes for the same guess. */
    @Test fun mp3_theOldBlock_keepsItsBytes() {
        val cyrillic = byteArrayOf(0xCA.toByte(), 0xE8.toByte(), 0xED.toByte(), 0xEE.toByte())
        val block = id3v1("Old title", ByteArray(30), genre = 17).also { cyrillic.copyOf(30).copyInto(it, 33) }
        val file = edited(mp3 + block, TagEdit(title = "New"))
        assertArrayEquals(byteArrayOf(0) + cyrillic, frames(file).single { it.first == "TPE1" }.second)
        assertEquals("New", text(file, "TIT2"))
    }

    @Test fun mp3_whatCantBeKept_isRefused() {
        assertRefused(id3(2) + mp3)
        assertRefused(id3(3, "TIT2" to latin("Old"), flags = 0x80) + mp3)
        assertRefused(id3(3, "TIT2" to latin("Old"), flags = 0x40) + mp3)
        assertRefused(id3(3, "TIT2" to latin("Old")) + "fLaC".toByteArray() + ByteArray(500))
        assertRefused(id3(3, "TIT2" to latin("Old"), "bad!" to latin("Old")) + mp3)
        assertRefused(id3(3, "TIT2" to latin("Old")).copyOf(300))
        // Some programs write 2.4 with the sizes of 2.3. Read by the rules, the next frame would start in the middle of this one.
        val wrong = id3(3, "USLT" to latin("x".repeat(300)), "TIT2" to latin("Old")).also { it[3] = 4 }
        assertRefused(wrong + mp3)
    }

    // FLAC

    private val flac = sound("tone.flac")

    private class Block(val type: Int, val data: ByteArray)

    private fun blocks(file: ByteArray): Pair<List<Block>, ByteArray> {
        assertEquals("fLaC", String(file, 0, 4))
        val all = ArrayList<Block>()
        var at = 4
        while (true) {
            val n = sizeAt(file, at, false) and 0xFFFFFF
            all += Block(file[at].toInt() and 127, file.copyOfRange(at + 4, at + 4 + n))
            val isLast = file[at] < 0
            at += 4 + n
            if (isLast) return all to file.copyOfRange(at, file.size)
        }
    }

    private fun flac(blocks: List<Block>, sound: ByteArray) = "fLaC".toByteArray() +
        blocks.foldIndexed(ByteArray(0)) { i, all, b -> all + size((if (i == blocks.lastIndex) 0x80 shl 24 else 0) or (b.type shl 24) or b.data.size, false) + b.data } + sound

    private fun little(n: Int) = size(Integer.reverseBytes(n), false)
    private fun comments(vararg lines: String) = Block(4, lines.fold(little(4) + "Mine".toByteArray() + little(lines.size)) { all, l -> all + little(l.toByteArray().size) + l.toByteArray() })
    private fun comments(block: Block): List<String> {
        fun n(at: Int) = Integer.reverseBytes(sizeAt(block.data, at, false))
        assertEquals("Mine", String(block.data, 4, n(0)))
        var at = 8 + n(0)
        return List(n(4 + n(0))) {
            val end = at + 4 + n(at)
            String(block.data, at + 4, end - at - 4).also { at = end }
        }.also { assertEquals(block.data.size, at) }
    }

    private fun flacPicture(type: Int, data: ByteArray) = Block(6, size(type, false) + size(9, false) + "image/png".toByteArray() + size(2, false) + "Hi".toByteArray() + ByteArray(16) + size(data.size, false) + data)
    private val seekTable = Block(3, ByteArray(36) { it.toByte() })
    private val unknown = Block(2, "ABCDsomething".toByteArray())

    private fun fullFlac() = blocks(flac).let { (old, sound) ->
        flac(listOf(old[0], seekTable, comments("Title=Old", "ARTIST=One", "artist=Two", "TRACKNUMBER=3/12", "DATE=1999-05-01", "LYRICS=Words", "REPLAYGAIN_TRACK_GAIN=-6.10 dB", "MYTAG=a=b"),
            flacPicture(3, ByteArray(400) { 5 }), unknown, flacPicture(4, ByteArray(700) { 9 }), Block(1, ByteArray(100))), sound)
    }

    @Test fun flac_everyTag_isWritten_andTheRestSurvives() {
        val (new, sound) = blocks(edited(fullFlac(), EVERYTHING))
        assertArrayEquals(blocks(flac).second, sound)
        assertEquals(
            setOf("TITLE=$UNICODE 1", "ARTIST=$UNICODE 2", "ALBUM=$UNICODE 3", "TRACKNUMBER=7/12", "DATE=2021", "YEAR=2021", "GENRE=Jazz", "LYRICS=Words", "REPLAYGAIN_TRACK_GAIN=-6.10 dB", "MYTAG=a=b"),
            comments(new.single { it.type == 4 }).toSet(),
        )
        assertEquals(10, comments(new.single { it.type == 4 }).size)
        assertArrayEquals(blocks(flac).first[0].data, new[0].data)
        assertArrayEquals(seekTable.data, new[1].data)
        assertArrayEquals(unknown.data, new.single { it.type == 2 }.data)
        assertEquals("the sound still starts at a frame", (-1).toByte(), sound[0])
        val (front, back) = new.filter { it.type == 6 }
        assertEquals(listOf(3, 4), listOf(front, back).map { sizeAt(it.data, 0, false) })
        assertArrayEquals(JPEG, front.data.copyOfRange(front.data.size - JPEG.size, front.data.size))
        assertEquals(JPEG.size, sizeAt(front.data, front.data.size - JPEG.size - 4, false))
        assertArrayEquals(flacPicture(4, ByteArray(700) { 9 }).data, back.data)
    }

    @Test fun flac_removing_andAnEmptyEdit() {
        val (new, _) = blocks(edited(fullFlac(), TagEdit(artist = "", trackNumber = "", cover = CoverEdit.Remove)))
        assertEquals(listOf("Title=Old", "DATE=1999-05-01", "LYRICS=Words", "REPLAYGAIN_TRACK_GAIN=-6.10 dB", "MYTAG=a=b"), comments(new.single { it.type == 4 }))
        assertEquals(1, new.count { it.type == 6 })
        assertArrayEquals(fullFlac(), edited(fullFlac(), TagEdit()))
    }

    @Test fun flac_withoutTags_getsThem_alsoWhenTheLastBlockWasTheOnlyOne() {
        val (old, sound) = blocks(flac)
        val (new, after) = blocks(edited(flac(old.take(1), sound), TagEdit(title = UNICODE, cover = CoverEdit.Replace(JPEG))))
        assertEquals(listOf(0, 4, 6), new.map { it.type })
        assertTrue(String(new[1].data).endsWith("TITLE=$UNICODE"))
        assertArrayEquals(sound, after)
    }

    @Test fun flac_emptySpaceAfterTheLines_isNoDamage() {
        val (old, sound) = blocks(flac)
        val file = edited(flac(old.take(1) + Block(4, comments("TITLE=Old", "ARTIST=One").data + ByteArray(20)), sound), TagEdit(title = "New"))
        assertEquals(listOf("ARTIST=One", "TITLE=New"), comments(blocks(file).first[1]).sorted())
    }

    @Test fun flac_damaged_isRefused() {
        assertRefused(fullFlac().copyOf(300))
        // More lines than it says there are: they would be lost.
        val two = comments("TITLE=Old", "ARTIST=One").data
        for (count in listOf(1, 0, -1)) {
            val (all, after) = blocks(flac)
            assertRefused(flac(all.take(1) + Block(4, two.copyOf(8) + little(count) + two.copyOfRange(12, two.size)), after))
        }
        val (old, sound) = blocks(flac)
        assertRefused(flac(old.drop(1), sound))
        assertRefused(flac(old, ByteArray(400)))
        val broken = comments("TITLE=Old").data.also { it[8] = 99 }
        assertRefused(flac(listOf(old[0], Block(4, broken)), sound))
    }

    // MP4

    private val indexFirst = sound("tone-index-first.m4a")
    private val indexLast = sound("tone-index-last.m4a")

    private fun box(type: String, data: ByteArray) = size(data.size + 8, false) + type.toByteArray(Charsets.ISO_8859_1) + data

    /** The payloads of all boxes at [path], such as "moov/trak". */
    private fun boxes(data: ByteArray, path: String): List<ByteArray> {
        val name = path.substringBefore('/')
        val found = ArrayList<ByteArray>()
        var at = 0
        while (at < data.size) {
            val n = sizeAt(data, at, false)
            assertTrue("$path at $at: $n", n >= 8 && at + n <= data.size)
            if (String(data, at + 4, 4, Charsets.ISO_8859_1) == name) found += data.copyOfRange(at + 8, at + n)
            at += n
        }
        val inner = if (name == "meta") found.map { it.copyOfRange(4, it.size) } else found
        return if ('/' in path) inner.flatMap { boxes(it, path.substringAfter('/')) } else found
    }

    private fun tag(file: ByteArray, name: String) = boxes(file, "moov/udta/meta/ilst/$name/data").map { it.copyOfRange(8, it.size) }
    private fun mp4Text(file: ByteArray, name: String) = tag(file, name).singleOrNull()?.let { String(it) }

    private fun offsets(file: ByteArray): List<Long> {
        val table = "moov/trak/mdia/minf/stbl"
        boxes(file, "$table/stco").firstOrNull()?.let { t -> return List(sizeAt(t, 4, false)) { sizeAt(t, 8 + 4 * it, false).toLong() } }
        val t = ByteBuffer.wrap(boxes(file, "$table/co64").single())
        return List(t.getInt(4)) { t.getLong(8 + 8 * it) }
    }

    private fun assertSoundIsFound(old: ByteArray, new: ByteArray) {
        val pairs = offsets(old).zip(offsets(new))
        assertTrue(pairs.isNotEmpty() && offsets(old).size == offsets(new).size)
        for ((from, to) in pairs) assertArrayEquals(old.copyOfRange(from.toInt(), from.toInt() + 200), new.copyOfRange(to.toInt(), to.toInt() + 200))
    }

    /** Writes [file] again with other contents of its tag list, and if asked with 64-bit offsets. */
    private fun rebuilt(file: ByteArray, tags: ByteArray?, wide: Boolean = false): ByteArray {
        fun rewrite(data: ByteArray, move: Long): ByteArray {
            val out = ByteArrayOutputStream()
            var at = 0
            while (at < data.size) {
                val n = sizeAt(data, at, false)
                val type = String(data, at + 4, 4, Charsets.ISO_8859_1)
                val inner = data.copyOfRange(at + 8, at + n)
                when {
                    type in listOf("moov", "trak", "mdia", "minf", "stbl", "udta") && !(type == "udta" && tags == null) -> out.write(box(type, rewrite(inner, move)))
                    type == "udta" -> Unit
                    type == "meta" -> out.write(box(type, inner.copyOf(4) + rewrite(inner.copyOfRange(4, inner.size), move)))
                    type == "ilst" -> out.write(box(type, checkNotNull(tags)))
                    type == "stco" -> {
                        val old = List(sizeAt(inner, 4, false)) { sizeAt(inner, 8 + 4 * it, false) + move }
                        out.write(if (wide) box("co64", old.fold(inner.copyOf(8)) { all, o -> all + ByteBuffer.allocate(8).putLong(o).array() }) else box("stco", old.fold(inner.copyOf(8)) { all, o -> all + size(o.toInt(), false) }))
                    }
                    else -> out.write(data.copyOfRange(at, at + n))
                }
                at += n
            }
            return out.toByteArray()
        }
        val move = rewrite(file, 0).size.toLong() - file.size
        return rewrite(file, if (String(file, 32, 4) == "moov") move else 0).also { assertSoundIsFound(file, it) }
    }

    private fun data(kind: Int, payload: ByteArray) = box("data", size(kind, false) + ByteArray(4) + payload)
    private val freeform = box("----", box("mean", ByteArray(4) + "com.apple.iTunes".toByteArray()) + box("name", ByteArray(4) + "replaygain_track_gain".toByteArray()) + data(1, "-6.10 dB".toByteArray()))
    private val fullTags = box("©nam", data(1, "Old".toByteArray())) + box("©lyr", data(1, "Words".toByteArray())) + freeform +
        box("gnre", data(0, byteArrayOf(0, 18))) + box("trkn", data(0, byteArrayOf(0, 0, 0, 3, 0, 12, 0, 0))) +
        box("covr", data(14, ByteArray(400) { 5 }) + data(14, ByteArray(700) { 9 })) + box("XYZ1", data(0, byteArrayOf(1, 2, 3)))

    @Test fun mp4_everyTag_isWritten_andTheRestSurvives() {
        for (old in listOf(rebuilt(indexFirst, fullTags), rebuilt(indexLast, fullTags), rebuilt(indexFirst, fullTags, wide = true))) {
            val new = edited(old, EVERYTHING)
            assertSoundIsFound(old, new)
            assertEquals(listOf("$UNICODE 1", "$UNICODE 2", "$UNICODE 3", "2021", "Jazz", "Words"), listOf("©nam", "©ART", "©alb", "©day", "©gen", "©lyr").map { mp4Text(new, it) })
            assertArrayEquals(byteArrayOf(0, 0, 0, 7, 0, 12, 0, 0), tag(new, "trkn").single())
            assertTrue("one genre is enough", tag(new, "gnre").isEmpty())
            assertArrayEquals(freeform.copyOfRange(8, freeform.size), boxes(new, "moov/udta/meta/ilst/----").single())
            assertArrayEquals(byteArrayOf(1, 2, 3), tag(new, "XYZ1").single())
            val (front, second) = tag(new, "covr")
            assertArrayEquals(JPEG, front)
            assertArrayEquals(ByteArray(700) { 9 }, second)
            assertEquals("a JPEG", 13, sizeAt(boxes(new, "moov/udta/meta/ilst/covr/data")[0], 0, false))
        }
    }

    @Test fun mp4_removing_andAnEmptyEdit() {
        val old = rebuilt(indexFirst, fullTags)
        val new = edited(old, TagEdit(title = "", trackNumber = "", genre = "", cover = CoverEdit.Remove))
        assertSoundIsFound(old, new)
        assertEquals(listOf(emptyList<ByteArray>(), emptyList(), emptyList()), listOf("©nam", "trkn", "gnre").map { tag(new, it) })
        assertArrayEquals(ByteArray(700) { 9 }, tag(new, "covr").single())
        assertTrue("no empty box is left", boxes(edited(new, TagEdit(cover = CoverEdit.Remove)), "moov/udta/meta/ilst/covr").isEmpty())
        assertArrayEquals(old, edited(old, TagEdit()))
    }

    @Test fun mp4_withoutTags_getsThem() {
        for (file in listOf(indexFirst, indexLast)) {
            val old = rebuilt(file, null)
            assertTrue(boxes(old, "moov/udta").isEmpty())
            val new = edited(old, EVERYTHING)
            assertSoundIsFound(old, new)
            assertEquals("$UNICODE 1", mp4Text(new, "©nam"))
            assertArrayEquals(byteArrayOf(0, 0, 0, 7, 0, 0, 0, 0), tag(new, "trkn").single())
            assertEquals("mdir", String(boxes(new, "moov/udta/meta/hdlr").single(), 8, 4))
        }
    }

    @Test fun mp4_whatCantBeKept_isRefused() {
        assertRefused(sound("tone-in-parts.m4a"))
        assertRefused(indexFirst.copyOf(indexFirst.size / 2))
        assertRefused(indexLast.copyOf(indexLast.size / 2))
        assertRefused(indexFirst.copyOf(600))
        // Android hides a recorded place by writing zeros over it. Saving that would really delete it.
        assertRefused(rebuilt(indexLast, fullTags + size(30, false) + ByteArray(26)))
        assertRefused(rebuilt(indexLast, fullTags + byteArrayOf(0, 0, 0, 99) + "©cmt".toByteArray(Charsets.ISO_8859_1)))
    }

    // All of them

    @Test fun notMusic_isRefused() {
        assertRefused("This is only a text file that somebody called song.mp3".toByteArray())
        assertRefused(ByteArray(0))
        assertRefused(ByteArray(3))
        assertRefused("RIFF....WAVEfmt ".toByteArray() + ByteArray(400))
        assertRefused("OggS".toByteArray() + ByteArray(400))
    }

    @Test fun theFormat_isWhatIsInTheFile() {
        assertEquals(listOf(TagFormat.Mp3, TagFormat.Mp3, TagFormat.Flac, TagFormat.Mp4), listOf(mp3, fullMp3(3), flac, indexFirst).map { tagFormat(it.copyOf(12)) })
        assertNull("AAC without a container starts almost like an MP3", tagFormat(byteArrayOf(-1, -15) + ByteArray(10)))
        assertNull("so does MPEG layer 2", tagFormat(byteArrayOf(-1, -3) + ByteArray(10)))
    }

    /** The check that every edit has to pass must notice damage, also when only the index points to the wrong place. */
    @Test fun audioHash_noticesDamage() {
        fun hash(b: ByteArray) = audioHash(folder.newFile().apply { writeBytes(b) })
        for (file in listOf(fullMp3(3), fullFlac(), indexFirst)) {
            assertEquals(hash(file), hash(file))
            assertNotEquals(hash(file), hash(file.copyOf().also { it[it.size - 300]++ }))
        }
        val at = String(indexFirst, Charsets.ISO_8859_1).indexOf("stco") + 15
        assertNotEquals(hash(indexFirst), hash(indexFirst.copyOf().also { it[at]++ }))
        val length = String(indexFirst, Charsets.ISO_8859_1).indexOf("stsz") + 19
        assertNotEquals(hash(indexFirst), hash(indexFirst.copyOf().also { it[length]++ }))
    }
}
