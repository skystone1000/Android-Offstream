package com.skystone1000.offstream.media

import androidx.annotation.OptIn
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.metadata.id3.InternalFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import com.skystone1000.offstream.data.decodeText
import com.skystone1000.offstream.data.parseLyrics

private val LyricsNames = setOf("USLT", "LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS")

/** The lyrics inside a song's tags; of several, the ones with times. */
@OptIn(UnstableApi::class)
fun lyricsIn(tags: List<Metadata.Entry>): String? {
    val found = tags.mapNotNull { tag ->
        when {
            tag is BinaryFrame && tag.id == "USLT" -> usltText(tag.data) // Media3 doesn't decode this frame of MP3 files.
            tag is TextInformationFrame && tag.id == "USLT" -> tag.values.firstOrNull()
            else -> tag.named()?.takeIf { (name, _) -> name in LyricsNames }?.second
        }
    }.filter { it.isNotBlank() }
    return found.firstOrNull { parseLyrics(it)?.synced == true } ?: found.firstOrNull()
}

/** A `USLT` frame: 1 byte encoding, 3 bytes language, a description that ends in NUL, then the lyrics. */
private fun usltText(data: ByteArray): String? {
    val encoding = data.firstOrNull()?.toInt() ?: return null
    if (encoding !in 0..3) return null
    val wide = encoding == 1 || encoding == 2
    val unit = if (wide) 2 else 1 // bytes per NUL
    val end = (4..data.size - unit step unit).firstOrNull { data[it] == 0.toByte() && (!wide || data[it + 1] == 0.toByte()) } ?: return null
    val text = data.copyOfRange(end + unit, data.size)
    val hasMark = text.size >= 2 && (text[0].toInt() and 0xFF) + (text[1].toInt() and 0xFF) == 0xFF + 0xFE
    return when {
        encoding == 1 && !hasMark -> String(text, Charsets.UTF_16LE)
        encoding == 2 -> String(text, Charsets.UTF_16BE)
        else -> decodeText(text) // Many files say Latin-1 and hold UTF-8, so the bytes decide.
    }.trimEnd('\u0000')
}

/**
 * How many dB louder (or, below 0, quieter) the song should play to match others, by its ReplayGain tags: the
 * track's own value, else the album's.
 */
@OptIn(UnstableApi::class)
fun replayGainDb(tags: List<Metadata.Entry>): Float? {
    val named = tags.mapNotNull { it.named() }
    fun values(name: String) = named.filter { it.first == name }.map { it.second }
    fun gain(scope: String) = values("REPLAYGAIN_${scope}_GAIN").firstNotNullOfOrNull(::decibels)
        // Opus files count in 1/256 dB, and aim for a loudness 5 dB below ReplayGain's.
        ?: values("R128_${scope}_GAIN").firstNotNullOfOrNull { it.trim().toIntOrNull()?.let { q8 -> q8 / 256f + 5f } }
    return gain("TRACK") ?: gain("ALBUM")
}

/** "-7.30 dB" → -7.3. */
private fun decibels(value: String): Float? = value.lowercase().substringBefore("db").trim().replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() }

/** A free-form tag as its name in capitals and its value: MP3 `TXXX`, FLAC and Opus comments, M4A `----`. */
@OptIn(UnstableApi::class)
private fun Metadata.Entry.named(): Pair<String, String>? = when (this) {
    is TextInformationFrame -> if (id == "TXXX") description?.let { name -> values.firstOrNull()?.let { name.uppercase() to it } } else null
    is VorbisComment -> key.uppercase() to value
    is InternalFrame -> description.uppercase() to text
    else -> null
}
