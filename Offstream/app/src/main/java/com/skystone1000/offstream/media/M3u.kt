package com.skystone1000.offstream.media

import com.skystone1000.offstream.userdata.PhoneFiles
import com.skystone1000.offstream.userdata.StoredFile
import com.skystone1000.offstream.userdata.plainPath
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import kotlin.math.abs

/** An `.m3u` or `.m3u8` file. [folder] is relative to the storage, with a slash at its end. Null when nobody knows it. */
data class PlaylistFile(val uri: String, val name: String, val folder: String?)

/** One line of a playlist file: where the song is, and what the file says about it. */
data class M3uEntry(val path: String, val title: String? = null, val artist: String? = null, val durationMs: Long = 0)

private const val INFO = "#EXTINF:"

/** Reads an `.m3u` or `.m3u8` file. Today they are UTF-8. What isn't comes from an old Windows program: UTF-16, which says so at its start, or Windows' own encoding. */
fun parseM3u(bytes: ByteArray): List<M3uEntry> {
    val text = decoded(bytes)
    var info: M3uEntry? = null
    return buildList {
        for (line in text.removePrefix("\uFEFF").lineSequence().map { it.trim() }) when {
            line.startsWith(INFO) -> info = infoOf(line.removePrefix(INFO))
            line.isEmpty() || line.startsWith("#") -> Unit
            else -> {
                add(info?.copy(path = line) ?: M3uEntry(line))
                info = null
            }
        }
    }
}

private fun decoded(bytes: ByteArray): String = when {
    bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> String(bytes, Charsets.UTF_16LE)
    bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> String(bytes, Charsets.UTF_16BE)
    else -> try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        String(bytes, Charset.forName("windows-1252"))
    }
}

/** "215,Artist - Title", maybe with more facts behind the length, which is -1 when nobody knows it. */
private fun infoOf(text: String): M3uEntry {
    val seconds = text.substringBefore(',').trim().substringBefore(' ').toDoubleOrNull()?.takeIf { it > 0 && it < 1e9 } ?: 0.0
    val name = text.substringAfter(',', "").trim()
    val artist = name.substringBefore(" - ", "").trim()
    return M3uEntry("", (if (artist.isEmpty()) name else name.substringAfter(" - ").trim()).ifEmpty { null }, artist.ifEmpty { null }, (seconds * 1000).toLong())
}

/** The text of an `.m3u8` file. */
fun writeM3u(name: String, entries: List<M3uEntry>): String = buildString {
    fun line(text: String) { append(text.replace(Regex("[\r\n]+"), " ")).append('\n') }
    line("#EXTM3U")
    line("#PLAYLIST:$name")
    for (entry in entries) {
        val seconds = if (entry.durationMs > 0) (entry.durationMs + 500) / 1000 else -1
        line("$INFO$seconds,${listOfNotNull(entry.artist?.ifEmpty { null }, entry.title).joinToString(" - ")}")
        line(if (entry.path.startsWith("#")) "./${entry.path}" else entry.path)
    }
}

/** How much a playlist file, which counts in seconds, may be wrong about a length. */
private const val SAME_SONG_MS = 5_000L

/**
 * The song or video that a playlist file means with [path]. A relative path starts at [playlistFolder], if that is known. Paths of another
 * device can't fit entirely, so otherwise it is the file whose name and folders fit furthest from the end. What the playlist says about the song ([details])
 * decides between several, and against one of which only the name fits. In doubt null: a wrong song would be worse than none.
 */
fun PhoneFiles.findPath(path: String, playlistFolder: String?, details: M3uEntry? = null): String? {
    val scheme = path.substringBefore("://", "")
    if (scheme.isNotEmpty() && !scheme.equals("file", ignoreCase = true)) return null
    val plain = (if (scheme.isEmpty()) path else path.substringAfter("://")).replace('\\', '/')
    val decoded = plain.percentDecoded()
    // A name can have a percent sign, so what is written there goes first. Except in an address, which always is encoded.
    return (if (scheme.isEmpty()) findPlain(plain, playlistFolder, details) else null)
        ?: if (decoded != plain || scheme.isNotEmpty()) findPlain(decoded, playlistFolder, details) else null
}

private fun PhoneFiles.findPlain(path: String, playlistFolder: String?, details: M3uEntry?): String? {
    val isAbsolute = path.startsWith("/") || path.getOrNull(1) == ':'
    if (!isAbsolute && playlistFolder != null) bestOf(byPath[plainPath(playlistFolder + path)].orEmpty(), details)?.let { return it }
    val end = generateSequence(plainPath(path)) { end -> end.substringAfter('/', "").ifEmpty { null } }.firstOrNull { it in byPathEnd } ?: return null
    bestOf(byPath[end].orEmpty(), details)?.let { return it } // Not a copy that is deeper inside another folder.
    val onlyTheNameFits = '/' !in end
    return bestOf(byPathEnd.getValue(end), details)?.takeUnless { onlyTheNameFits && details != null && isAnotherSong(files.getValue(it), details) }
}

private fun isAnotherSong(file: StoredFile, details: M3uEntry) =
    details.title != null && !file.title.equals(details.title, ignoreCase = true) &&
        file.durationMs > 0 && details.durationMs > 0 && abs(file.durationMs - details.durationMs) > SAME_SONG_MS

private fun PhoneFiles.bestOf(ids: List<String>, details: M3uEntry?): String? {
    if (ids.size < 2) return ids.firstOrNull()
    val first = files.getValue(ids[0]).copy(folder = "")
    if (ids.all { files.getValue(it).copy(folder = "") == first }) return ids[0]
    if (details == null) return null
    return ids.singleOrNull { files.getValue(it).title.equals(details.title, ignoreCase = true) }
        ?: ids.singleOrNull { details.durationMs > 0 && abs(files.getValue(it).durationMs - details.durationMs) <= SAME_SONG_MS }
}

/** "%20" is a space. Anything that isn't two hexadecimal digits stays as it is. */
private fun String.percentDecoded(): String {
    if ('%' !in this) return this
    return Regex("(%[0-9a-fA-F]{2})+").replace(this) { match ->
        match.value.split('%').drop(1).map { it.toInt(16).toByte() }.toByteArray().decodeToString()
    }
}
