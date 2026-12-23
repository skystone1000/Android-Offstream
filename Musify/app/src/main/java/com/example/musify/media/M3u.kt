package com.example.musify.media

import com.example.musify.userdata.PhoneFiles
import com.example.musify.userdata.plainPath
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

/** An `.m3u` or `.m3u8` file. [folder] is relative to the storage, with a slash at its end. Null when nobody knows it. */
data class PlaylistFile(val uri: String, val name: String, val folder: String?)

/** One line of a playlist file: where the song is, and what the file says about it. */
data class M3uEntry(val path: String, val title: String? = null, val artist: String? = null, val durationMs: Long = 0)

private const val INFO = "#EXTINF:"

/** Reads an `.m3u` or `.m3u8` file. Neither says how it is encoded: today it is UTF-8, and what isn't comes from an old Windows program. */
fun parseM3u(bytes: ByteArray): List<M3uEntry> {
    val text = try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        String(bytes, Charset.forName("windows-1252"))
    }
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

/**
 * The song or video that a playlist file means with [path]. A relative path starts at [playlistFolder], if that is known. Paths of another
 * device can't fit entirely, so otherwise it is the file whose name and folders fit furthest from the end. If several do,
 * [title] may tell which one; if not, null: a wrong song would be worse than none.
 */
fun PhoneFiles.findPath(path: String, playlistFolder: String?, title: String? = null): String? {
    val scheme = path.substringBefore("://", "")
    if (scheme.isNotEmpty() && !scheme.equals("file", ignoreCase = true)) return null
    val plain = (if (scheme.isEmpty()) path else path.substringAfter("://")).replace('\\', '/')
    val decoded = plain.percentDecoded()
    // A name can have a percent sign, so what is written there goes first. Except in an address, which always is encoded.
    return (if (scheme.isEmpty()) findPlain(plain, playlistFolder, title) else null)
        ?: if (decoded != plain || scheme.isNotEmpty()) findPlain(decoded, playlistFolder, title) else null
}

private fun PhoneFiles.findPlain(path: String, playlistFolder: String?, title: String?): String? {
    val isAbsolute = path.startsWith("/") || path.getOrNull(1) == ':'
    if (!isAbsolute && playlistFolder != null) {
        val whole = plainPath(playlistFolder + path)
        val there = byPathEnd[whole].orEmpty().filter { id -> files.getValue(id).let { plainPath(it.folder + it.name) } == whole }
        bestOf(there, title)?.let { return it }
    }
    val longestEnd = generateSequence(plainPath(path)) { end -> end.substringAfter('/', "").ifEmpty { null } }.firstNotNullOfOrNull { byPathEnd[it] }
    return bestOf(longestEnd.orEmpty(), title)
}

private fun PhoneFiles.bestOf(ids: List<String>, title: String?): String? {
    if (ids.isEmpty()) return null
    val files = ids.map(files::getValue)
    if (files.all { it.copy(folder = "") == files[0].copy(folder = "") }) return ids[0]
    return ids.filter { title != null && this.files.getValue(it).title.equals(title, ignoreCase = true) }.singleOrNull()
}

/** "%20" is a space. Anything that isn't two hexadecimal digits stays as it is. */
private fun String.percentDecoded(): String {
    if ('%' !in this) return this
    return Regex("(%[0-9a-fA-F]{2})+").replace(this) { match ->
        match.value.split('%').drop(1).map { it.toInt(16).toByte() }.toByteArray().decodeToString()
    }
}
