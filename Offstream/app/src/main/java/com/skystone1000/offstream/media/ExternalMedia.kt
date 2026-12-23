package com.skystone1000.offstream.media

import android.app.SearchManager
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.paletteColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val EXTERNAL_PREFIX = "ext:"
private val VideoExtensions = setOf("mp4", "m4v", "mkv", "webm", "3gp", "3g2", "avi", "mov", "ts", "mpg", "mpeg", "flv")

/** A song or video another app asked Offstream to open. It isn't in the library, and Offstream may only read it for now. */
data class ExternalMedia(val uri: String, val mimeType: String?, val displayName: String?)

/** One request to open [media]. A class of its own, so that opening the same file again counts as something new. */
class OpenRequest(val media: ExternalMedia)

private val MediaStoreUri = Regex("content://media/(?!internal/)[^/]+/(audio|video)/media/(\\d+)")
private val MediaDocumentUri = Regex("content://com\\.android\\.providers\\.media\\.documents/document/(audio|video)(?:%3A|:)(\\d+)")

/** The library's id for a file that MediaStore knows, or null. File managers often pass on MediaStore's own uris. */
fun libraryIdOf(uri: String): String? {
    val (kind, id) = (MediaStoreUri.matchEntire(uri) ?: MediaDocumentUri.matchEntire(uri))?.destructured ?: return null
    return if (kind == "audio") "t$id" else "v$id"
}

/** Items opened from another app are left out of history, likes, playlists and the saved queue: they can't be opened later. */
fun isExternalId(id: String): Boolean = id.startsWith(EXTERNAL_PREFIX)

fun ExternalMedia.toTrack(): Track {
    val name = displayName?.takeIf { it.isNotBlank() }
    val extension = (name ?: uri).substringAfterLast('.', "").lowercase()
    val isVideo = if (mimeType != null) mimeType.startsWith("video/") else extension in VideoExtensions
    val id = EXTERNAL_PREFIX + uri.hashCode()
    return Track(
        id = id,
        title = name?.run { substringBeforeLast('.').ifEmpty { this } } ?: if (isVideo) "Video file" else "Audio file",
        artistIds = emptyList(), artistNames = "", collectionId = "",
        color = paletteColor(id), durationMs = 0, uri = uri, isVideo = isVideo, artworkUri = uri, mimeType = mimeType,
    )
}

/** What a "open with" intent asks for, or null when it's any other intent. */
fun Intent.externalMedia(): ExternalMedia? {
    // Reopening the app from the recents screen delivers the old intent again.
    if (action != Intent.ACTION_VIEW || flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    return data?.let { ExternalMedia(it.toString(), type, null) }
}

/** What an assistant was asked to play. Empty for "play some music", null when it's any other intent. */
fun Intent.searchToPlay(): String? {
    if (action != MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH || flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    return getStringExtra(SearchManager.QUERY).orEmpty()
}

/** Asks the app that owns the file for its name and type. */
suspend fun ExternalMedia.withDetails(resolver: ContentResolver): ExternalMedia = withContext(Dispatchers.IO) {
    val parsed = Uri.parse(uri)
    try {
        val name = if (parsed.scheme == ContentResolver.SCHEME_FILE) parsed.lastPathSegment else {
            resolver.query(parsed, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        }
        copy(mimeType = mimeType?.takeIf { it.startsWith("audio/") || it.startsWith("video/") } ?: resolver.getType(parsed), displayName = name)
    } catch (e: RuntimeException) {
        Log.d("ExternalMedia", "No name for $uri: ${e.message}") // Another app's provider can throw anything.
        this@withDetails
    }
}
