package com.skystone1000.offstream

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
import com.skystone1000.offstream.data.DemoMedia
import com.skystone1000.offstream.data.LIKED_ID
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.counted
import com.skystone1000.offstream.media.ExternalMedia
import com.skystone1000.offstream.media.M3uEntry
import com.skystone1000.offstream.media.MediaStoreScanner
import com.skystone1000.offstream.media.PlaylistFile
import com.skystone1000.offstream.media.findPath
import com.skystone1000.offstream.media.parseM3u
import com.skystone1000.offstream.media.scanOr
import com.skystone1000.offstream.media.withDetails
import com.skystone1000.offstream.media.writeM3u
import com.skystone1000.offstream.userdata.PhoneFiles
import com.skystone1000.offstream.userdata.UserDataRepository
import com.skystone1000.offstream.userdata.addToPlaylist
import com.skystone1000.offstream.userdata.createPlaylist
import com.skystone1000.offstream.userdata.isVideoId
import com.skystone1000.offstream.userdata.readAtMost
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
    /** Whether the settings show a song or video that is on the phone. */
    private val isShown: (id: String) -> Boolean,
) {
    private val texts = Channel<String>(Channel.UNLIMITED)
    val messages: Flow<String> = texts.receiveAsFlow()

    /** The playlist files that Android knows of. */
    suspend fun onPhone(): List<PlaylistFile> = scanOr(emptyList()) { scanner.playlistFiles() }

    /** A file that the user picked somewhere else. Only its name tells what it is: Android has no reliable type for it. */
    fun import(uri: Uri) {
        scope.launch {
            val name = ExternalMedia(uri.toString(), null, null).withDetails(resolver).displayName.orEmpty()
            if (isPlaylistFile(name)) import(PlaylistFile(uri.toString(), name, folder = null))
            else texts.send("Offstream can’t read this file. Choose an .m3u or .m3u8 file.")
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
        val phone = phone.value ?: return "Offstream can’t see the music on this phone yet"
        val (ids, notFound) = withContext(Dispatchers.Default) {
            val found = parseM3u(bytes).map { phone.findPath(it.path, file.folder, it) }
            found.filterNotNull().distinct() to found.count { it == null }
        }
        if (ids.isEmpty()) return importedText(name, 0, 0, notFound, readsAudio = phone.readsAudio)
        val added = user.updateAndGet {
            val (withPlaylist, id) = createPlaylist(name, System.currentTimeMillis())
            withPlaylist.addToPlaylist(id, ids)
        }
        return if (added == null) COULD_NOT_SAVE else importedText(name, ids.size, ids.count(::isVideoId), notFound, ids.count { !isShown(it) }, phone.readsAudio)
    }

    /** Writes a playlist of the user, or Liked, with where each song is right now. */
    fun export(file: Uri, playlistId: String) {
        scope.launch { texts.send(withContext(Dispatchers.IO) { write(file, playlistId) } ?: COULD_NOT_SAVE) }
    }

    /** Null when it couldn't be saved. */
    private suspend fun write(file: Uri, playlistId: String): String? {
        val user = user.current()
        val playlist = user?.playlists?.firstOrNull { it.id == playlistId }
        val ids = if (playlistId == LIKED_ID) user?.likedTrackIds else playlist?.trackIds
        val paths = scanOr(null) { scanner.paths() }
        if (user == null || ids == null || paths == null) {
            resolver.write(file, null)
            return null
        }
        val there = ids.filter { it in paths }
        val entries = there.map { id -> user.files[id].let { M3uEntry(paths.getValue(id), it?.title, it?.artist, it?.durationMs ?: 0) } }
        if (!resolver.write(file, writeM3u(playlist?.name ?: "Liked", entries).encodeToByteArray())) return null
        val demo = ids.count(DemoMedia::isDemo)
        return exportedText(there.size, there.count(::isVideoId), ids.size - there.size - demo, demo > 0)
    }
}

private fun songsAndVideos(count: Int, videos: Int) =
    listOfNotNull((count - videos).counted("song").takeIf { videos < count || count == 0 }, videos.counted("video").takeIf { videos > 0 }).joinToString(" and ")

/** [hidden]: how many of [count] the settings don't show. */
internal fun importedText(name: String, count: Int, videos: Int, notFound: Int, hidden: Int = 0, readsAudio: Boolean = true): String {
    if (count == 0) return when {
        notFound == 0 -> "There are no songs in “$name”"
        !readsAudio -> "Offstream can’t look for the songs in “$name”, because it has no access to your music"
        else -> "None of the songs in “$name” are on this phone"
    }
    val more = listOfNotNull(
        "$notFound ${if (notFound == 1) "wasn’t" else "weren’t"} found${if (readsAudio) "" else ", because Offstream has no access to your music"}.".takeIf { notFound > 0 },
        "Your settings hide ${if (hidden < count) "$hidden of them" else if (count == 1) "it" else "them"}.".takeIf { hidden > 0 },
    )
    return "Added “$name” with ${songsAndVideos(count, videos)}" + if (more.isEmpty()) "" else more.joinToString(" ", prefix = ". ")
}

internal fun exportedText(count: Int, videos: Int, leftOut: Int, hasDemo: Boolean = false): String =
    "Saved ${songsAndVideos(count, videos)}" + (if (hasDemo) ", without Offstream’s demo" else "") + when (leftOut) { 0 -> ""; 1 -> ". 1 isn’t on this phone."; else -> ". $leftOut aren’t on this phone." }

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
