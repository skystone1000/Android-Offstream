package com.skystone1000.offstream.media

import android.content.Context
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.inspector.MetadataRetriever
import com.skystone1000.offstream.appContainer
import com.skystone1000.offstream.data.Lyrics
import com.skystone1000.offstream.data.decodeText
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.parseLyrics
import java.io.IOException
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

/** Reads one song's lyrics when they're needed: opening every file during a scan would take minutes. */
class LyricsLoader(private val context: Context) {
    private class Found(val lyrics: Lyrics?)

    private val recent = LruCache<String, Found>(20)

    /** What [load] would give, as far as it's known without reading a file. */
    fun cached(track: Track): SongLyrics = recent.get(key(track)).let { SongLyrics(it?.lyrics, loading = it == null) }

    /** Reads the files again from now on, because they may have been edited. */
    fun clear() = recent.evictAll()

    /** From the `.lrc` file next to [track], else from its tags. Null for videos and files from other apps. */
    suspend fun load(track: Track): Lyrics? {
        if (track.isVideo || isExternalId(track.id)) return null
        recent.get(key(track))?.let { return it.lyrics }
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
        if (!failed) recent.put(key(track), Found(lyrics))
        return lyrics
    }

    private fun key(track: Track) = "${track.uri} ${track.lyricsUri}"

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

/** [lyrics] is null while they load, and when there are none. */
data class SongLyrics(val lyrics: Lyrics?, val loading: Boolean)

/** The lyrics of [track], and never those of the song before it. */
@Composable
fun rememberLyrics(track: Track?): SongLyrics {
    val loader = LocalContext.current.appContainer?.lyrics
    if (track == null || loader == null) return SongLyrics(null, loading = false)
    return key(track.uri, track.lyricsUri) { produceState(loader.cached(track)) { value = SongLyrics(loader.load(track), loading = false) }.value }
}

@OptIn(UnstableApi::class)
internal fun Metadata?.entries(): List<Metadata.Entry> = if (this == null) emptyList() else List(length()) { get(it) }
