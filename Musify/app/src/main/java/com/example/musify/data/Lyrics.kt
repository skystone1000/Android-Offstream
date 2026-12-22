package com.example.musify.data

import androidx.compose.runtime.Immutable
import com.example.musify.data.model.LyricLine
import com.example.musify.media.UNKNOWN_ARTIST
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

/** A song's lyrics. Without times ([synced] is false) every line's time is 0, and empty lines separate the verses. */
@Immutable
data class Lyrics(val lines: List<LyricLine>, val synced: Boolean)

private val LineTime = Regex("^\\s*\\[(\\d{1,4}):(\\d{1,2})(?:[.:](\\d{1,3}))?]")
private val WordTime = Regex("<\\d{1,4}:\\d{1,2}(?:[.:]\\d{1,3})?>")
private val Header = Regex("^\\s*\\[(ti|ar|al|au|by|re|ve|la|id|length|offset|tool|#)\\s*:(.*)]\\s*$", RegexOption.IGNORE_CASE)
private const val MAX_OFFSET_MS = 3_600_000L

/** Reads LRC lyrics ("[01:23.45]A line") or plain ones, whatever state they're in. Null when there is nothing to show. */
fun parseLyrics(text: String): Lyrics? {
    var offsetMs = 0L
    val timed = mutableListOf<LyricLine>()
    val plain = mutableListOf<String>()
    for (line in text.lineSequence()) {
        val header = Header.matchEntire(line)
        if (header != null) {
            if (header.groupValues[1].equals("offset", ignoreCase = true)) offsetMs = header.groupValues[2].trim().toLongOrNull() ?: 0
            continue
        }
        val times = mutableListOf<Long>()
        var rest = line
        while (true) {
            val match = LineTime.find(rest) ?: break
            val (minutes, seconds, fraction) = match.destructured
            times += minutes.toLong() * 60_000 + seconds.toLong() * 1_000 + fraction.padEnd(3, '0').toLong()
            rest = rest.substring(match.range.last + 1)
        }
        if (times.isEmpty()) plain += line.trim()
        else rest.replace(WordTime, "").trim().let { words -> times.mapTo(timed) { LyricLine(it, words) } }
    }
    if (timed.any { it.text.isNotEmpty() }) {
        val shift = offsetMs.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS) // A positive offset shows the lines earlier.
        return Lyrics(timed.map { it.copy(timeMs = (it.timeMs - shift).coerceAtLeast(0)) }.sortedBy { it.timeMs }, synced = true)
    }
    val lines = plain.dropWhile { it.isEmpty() }.dropLastWhile { it.isEmpty() }
    return if (lines.isEmpty()) null else Lyrics(lines.map { LyricLine(0, it) }, synced = false)
}

/** The line being sung at [positionMs], or -1 before the first one. */
fun currentLineIndex(lines: List<LyricLine>, positionMs: Long): Int = lines.indexOfLast { it.timeMs <= positionMs }

/** Text of unknown encoding: what its byte order mark says, else UTF-8, else the Windows-1252 that old tools wrote. */
fun decodeText(bytes: ByteArray): String {
    fun startsWith(vararg mark: Int) = bytes.size >= mark.size && mark.indices.all { bytes[it] == mark[it].toByte() }
    fun after(count: Int, charset: Charset) = String(bytes, count, bytes.size - count, charset)
    return when {
        startsWith(0xEF, 0xBB, 0xBF) -> after(3, Charsets.UTF_8)
        startsWith(0xFF, 0xFE) -> after(2, Charsets.UTF_16LE)
        startsWith(0xFE, 0xFF) -> after(2, Charsets.UTF_16BE)
        else -> try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString() // Unlike String(), this refuses invalid bytes.
        } catch (e: CharacterCodingException) {
            String(bytes, Charset.forName("windows-1252"))
        }
    }
}

/** What "Share" on the lyrics sends. */
fun shareText(lines: List<String>, title: String, artist: String): String {
    val by = if (artist.isBlank() || artist == UNKNOWN_ARTIST) "" else " by $artist"
    return lines.joinToString("\n") + "\n\n“$title”$by"
}

private const val MAX_SHARED_LINES = 5

/**
 * The lines picked for sharing after a tap on [line]. They're always neighbours, at most 5: a line next to them
 * joins, the first or last one leaves, and any other line starts over.
 */
fun toggleLine(picked: IntRange?, line: Int): IntRange? = when {
    picked == null -> line..line
    picked.first == picked.last && line == picked.first -> null
    line == picked.last -> picked.first..<line
    line == picked.first -> line + 1..picked.last
    picked.count() == MAX_SHARED_LINES -> line..line
    line == picked.last + 1 -> picked.first..line
    line == picked.first - 1 -> line..picked.last
    else -> line..line
}
