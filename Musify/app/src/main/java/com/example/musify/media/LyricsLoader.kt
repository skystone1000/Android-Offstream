package com.example.musify.media

import android.content.Context
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.inspector.MetadataRetriever
import com.example.musify.data.Lyrics
import com.example.musify.data.decodeText
import com.example.musify.data.model.Track
import com.example.musify.data.parseLyrics
import java.io.IOException
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

/** Reads one song's lyrics when they're needed: opening every file during a scan would take minutes. */
class LyricsLoader(private val context: Context) {
    private class Found(val lyrics: Lyrics?)

    private val recent = LruCache<String, Found>(20)

    /** From the `.lrc` file next to [track], else from its tags. Null for videos and files from other apps. */
    suspend fun load(track: Track): Lyrics? {
        if (track.isVideo || isExternalId(track.id)) return null
        val key = "${track.uri} ${track.lyricsUri}"
        recent.get(key)?.let { return it.lyrics }
        var failed = false
        suspend fun attempt(read: () -> String?): Lyrics? = try {
            runInterruptible(Dispatchers.IO) { read()?.let(::parseLyrics) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) { // The file is gone or damaged: the next source may still work.
            Log.d("LyricsLoader", "No lyrics from ${track.title}: $e")
            failed = true
            null
        }
        val lyrics = track.lyricsUri?.let { attempt { readFile(it) } } ?: attempt { lyricsIn(readTags(track.uri)) }
        if (!failed) recent.put(key, Found(lyrics))
        return lyrics
    }

    private fun readFile(uri: String): String? {
        val input = context.contentResolver.openInputStream(Uri.parse(uri)) ?: throw IOException("Can't open $uri")
        val bytes = input.use { stream ->
            val buffer = ByteArray(MAX_FILE_BYTES + 1)
            var size = 0
            while (size < buffer.size) {
                val count = stream.read(buffer, size, buffer.size - size)
                if (count < 0) break
                size += count
            }
            buffer.copyOf(size)
        }
        return if (bytes.size > MAX_FILE_BYTES) null else decodeText(bytes) // Not lyrics, whatever its name says.
    }

    @OptIn(UnstableApi::class)
    private fun readTags(uri: String): List<Metadata.Entry> = MetadataRetriever.Builder(context, MediaItem.fromUri(uri)).build().use { retriever ->
        val groups = try {
            retriever.retrieveTrackGroups().get()
        } catch (e: ExecutionException) {
            throw e.cause as? Exception ?: e
        }
        List(groups.length) { groups[it].getFormat(0).metadata }.flatMap { it.entries() }
    }

    private companion object {
        const val MAX_FILE_BYTES = 512 * 1024
    }
}

@OptIn(UnstableApi::class)
internal fun Metadata?.entries(): List<Metadata.Entry> = if (this == null) emptyList() else List(length()) { get(it) }
