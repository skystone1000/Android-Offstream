package com.example.musify

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import com.example.musify.data.LIKED_ID
import com.example.musify.data.model.MediaCollection
import com.example.musify.data.model.counted
import com.example.musify.media.ExternalMedia
import com.example.musify.media.M3uEntry
import com.example.musify.media.MediaStoreScanner
import com.example.musify.media.PlaylistFile
import com.example.musify.media.findPath
import com.example.musify.media.parseM3u
import com.example.musify.media.withDetails
import com.example.musify.media.writeM3u
import com.example.musify.userdata.PhoneFiles
import com.example.musify.userdata.UserDataRepository
import com.example.musify.userdata.addToPlaylist
import com.example.musify.userdata.createPlaylist
import com.example.musify.userdata.isVideoId
import com.example.musify.userdata.readAtMost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Far more than 10,000 songs need. */
private const val MAX_BYTES = 5 shl 20

/** Makes playlists of `.m3u` and `.m3u8` files, and such files of playlists. It goes on when the app's screen is closed. */
class PlaylistFiles(
    private val resolver: ContentResolver, private val scanner: MediaStoreScanner, private val user: UserDataRepository,
    private val phone: StateFlow<PhoneFiles?>, private val scope: CoroutineScope,
) {
    private val texts = Channel<String>(Channel.UNLIMITED)
    val messages: Flow<String> = texts.receiveAsFlow()

    /** The playlist files that Android knows of. */
    suspend fun onPhone(): List<PlaylistFile> = scanner.playlistFiles()

    /** A file that the user picked somewhere else. Only its name tells what it is: Android has no reliable type for it. */
    fun import(uri: Uri) {
        scope.launch {
            val name = ExternalMedia(uri.toString(), null, null).withDetails(resolver).displayName.orEmpty()
            if (isPlaylistFile(name)) import(PlaylistFile(uri.toString(), name, folder = null))
            else texts.send("Musify can’t read this file. Choose an .m3u or .m3u8 file.")
        }
    }

    fun import(file: PlaylistFile) {
        scope.launch {
            val read = withContext(Dispatchers.IO) { resolver.read(file.uri.toUri()) { Read(it.readAtMost(MAX_BYTES)) } }
            val bytes = read?.bytes
            texts.send(
                when {
                    read == null -> CANNOT_OPEN
                    bytes == null -> "This file is too large for a playlist"
                    else -> import(file, bytes)
                },
            )
        }
    }

    private class Read(val bytes: ByteArray?)

    private suspend fun import(file: PlaylistFile, bytes: ByteArray): String {
        val name = playlistNameOf(file.name)
        val phone = phone.value ?: return "Musify can’t see the music on this phone yet"
        val (ids, notFound) = withContext(Dispatchers.Default) {
            val found = parseM3u(bytes).map { phone.findPath(it.path, file.folder, it.title) }
            found.filterNotNull().distinct() to found.count { it == null }
        }
        if (ids.isEmpty()) return importedText(name, 0, 0, notFound)
        val added = user.updateAndGet {
            val (withPlaylist, id) = createPlaylist(name, System.currentTimeMillis())
            withPlaylist.addToPlaylist(id, ids)
        }
        return if (added == null) COULD_NOT_SAVE else importedText(name, ids.size, ids.count(::isVideoId), notFound)
    }

    /** Writes a playlist of the user, or Liked, with where each song is right now. */
    fun export(file: Uri, playlistId: String) {
        scope.launch { texts.send(withContext(Dispatchers.IO) { write(file, playlistId) } ?: COULD_NOT_SAVE) }
    }

    /** Null when it couldn't be saved. */
    private suspend fun write(file: Uri, playlistId: String): String? {
        val user = user.current() ?: return null
        val playlist = user.playlists.firstOrNull { it.id == playlistId }
        val ids = if (playlistId == LIKED_ID) user.likedTrackIds else playlist?.trackIds ?: return null
        val paths = scanner.paths()
        val there = ids.filter { it in paths }
        val entries = there.map { id -> user.files[id].let { M3uEntry(paths.getValue(id), it?.title, it?.artist, it?.durationMs ?: 0) } }
        val isSaved = resolver.write(file, writeM3u(playlist?.name ?: "Liked", entries).encodeToByteArray())
        return if (isSaved) exportedText(there.size, there.count(::isVideoId), ids.size - there.size) else null
    }
}

private fun songsAndVideos(count: Int, videos: Int) =
    listOfNotNull((count - videos).counted("song").takeIf { videos < count }, videos.counted("video").takeIf { videos > 0 }).joinToString(" and ")

internal fun importedText(name: String, count: Int, videos: Int, notFound: Int): String = when {
    count == 0 && notFound == 0 -> "There are no songs in “$name”"
    count == 0 -> "None of the songs in “$name” are on this phone"
    else -> "Added “$name” with ${songsAndVideos(count, videos)}" + when (notFound) { 0 -> ""; 1 -> ". 1 wasn’t found."; else -> ". $notFound weren’t found." }
}

internal fun exportedText(count: Int, videos: Int, leftOut: Int): String =
    "Saved ${songsAndVideos(count, videos)}" + when (leftOut) { 0 -> ""; 1 -> ". 1 isn’t on this phone."; else -> ". $leftOut aren’t on this phone." }

internal fun isPlaylistFile(name: String) = name.substringAfterLast('.', "").lowercase() in setOf("m3u", "m3u8")

internal fun playlistNameOf(fileName: String) = fileName.substringBeforeLast('.').trim().ifEmpty { "Playlist" }

/** A name that every storage accepts. */
internal fun fileNameOf(playlistName: String) = playlistName.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().take(80).ifEmpty { "Playlist" } + ".m3u8"

class PlaylistFileActions(val import: () -> Unit, val export: (MediaCollection) -> Unit)

/** Opens Android's file picker to import a playlist file or to save one. It belongs above the pages, like [rememberBackupActions]. */
@Composable
fun rememberPlaylistFileActions(files: PlaylistFiles, onMessage: (String) -> Unit): PlaylistFileActions {
    // Saved, because Android may end the activity behind its picker.
    var playlistId by rememberSaveable { mutableStateOf<String?>(null) }
    val launch = rememberPickerLaunch(onMessage)
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) files.import(it) }
    // With a playlist's own type, Android would add .m3u behind the .m3u8.
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        playlistId?.let { if (uri != null) files.export(uri, it) }
        playlistId = null
    }
    return PlaylistFileActions(
        import = { launch { opener.launch(arrayOf("*/*")) } },
        export = { playlist ->
            playlistId = playlist.id
            launch { saver.launch(fileNameOf(playlist.title)) }
        },
    )
}
