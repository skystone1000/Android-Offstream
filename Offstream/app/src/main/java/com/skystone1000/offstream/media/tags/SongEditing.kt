package com.skystone1000.offstream.media.tags

import android.content.ContentResolver
import android.os.Build
import androidx.annotation.RequiresApi
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.media.LocalMediaLibrary
import com.skystone1000.offstream.media.MediaIndex
import com.skystone1000.offstream.userdata.UserDataRepository
import com.skystone1000.offstream.userdata.moved
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Edits songs of the library with [TagEditor], and then brings everything up to date that shows or keeps them. It goes on when the
 * screens are closed, as long as Android keeps the app itself. Writing to a song needs Android's permission first, which only the UI can ask for.
 */
class SongEditing(
    resolver: ContentResolver,
    workDir: File,
    private val library: LocalMediaLibrary,
    private val userData: UserDataRepository,
    private val scope: CoroutineScope,
) {
    private val files = MediaSongFiles(resolver, workDir)
    private val editor = TagEditor(files, workDir)

    private val _rewritten = MutableSharedFlow<String>()

    /** The id of each song right after its file has changed. What the player has read of it no longer fits. */
    val rewritten: SharedFlow<String> = _rewritten.asSharedFlow()

    private val _retagged = MutableSharedFlow<List<Track>>()

    /** The edited songs, once the library knows their new tags. */
    val retagged: SharedFlow<List<Track>> = _retagged.asSharedFlow()

    private val _moves = MutableStateFlow(emptyMap<String, String>())

    /** The new ids of albums and artists that are gone because their name was changed. Android makes the ids from the names. */
    val moves: StateFlow<Map<String, String>> = _moves.asStateFlow()

    private val _messages = Channel<String>(capacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** How it went. They wait until somebody shows them. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    private val _damaged = MutableStateFlow(emptyList<EditedSong>())

    /** Songs that an interrupted edit may have damaged, until [restore] or [notNow]. */
    val damaged: StateFlow<List<EditedSong>> = _damaged.asStateFlow()

    /** Asks again after the next edit, because a damaged song can't be edited, and at the next start. */
    fun notNow() { _damaged.value = emptyList() }

    init {
        // Not before the library is there, because without access to the songs nothing can be said about them.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) scope.launch {
            library.index.filterNotNull().first()
            _damaged.value = editor.interrupted()
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    fun save(tracks: List<Track>, edit: TagEdit) {
        scope.launch {
            _messages.send("Saving…")
            val old = tracks.map { library.index.value?.track(it.id) ?: it }
            val ids = old.associate { it.uri to it.id }
            val seen = withContext(Dispatchers.IO) { files.generations(old.map { it.uri }) }
            val result = editor.edit(old.map { EditedSong(it.uri, it.title) }, edit) { uri -> scope.launch { _rewritten.emit(ids.getValue(uri)) } }
            if (result.changed.isNotEmpty()) {
                files.awaitScan(seen.filterKeys { it in result.changed })
                follow(old.filter { it.uri in result.changed })
            }
            _messages.send(result.message())
            _damaged.value = editor.interrupted()
        }
    }

    /** Puts the copies back that were made before the edit. */
    @RequiresApi(Build.VERSION_CODES.R)
    fun restore() {
        scope.launch {
            val songs = editor.interrupted()
            val seen = withContext(Dispatchers.IO) { files.generations(songs.map { it.uri }) }
            val worked = editor.restore()
            val tracks = songs.mapNotNull { song -> library.index.value?.tracks?.firstOrNull { it.uri == song.uri } }
            tracks.forEach { _rewritten.emit(it.id) }
            files.awaitScan(seen)
            follow(tracks)
            _messages.send(if (worked) "Restored" else "The song couldn’t be restored")
            _damaged.value = editor.interrupted()
        }
    }

    private suspend fun follow(old: List<Track>) {
        library.rescan()
        val index = withTimeoutOrNull(SCAN_TIMEOUT_MS) {
            // A changed file has a new artwork uri, so this is a scan from after the edit.
            library.index.filterNotNull().first { index -> old.all { index.track(it.id)?.artworkUri != it.artworkUri } }
        } ?: library.index.value ?: return
        val moved = movedIds(old, index)
        // Never back to an old name's id that is in use again, or two of them could point at each other.
        _moves.update { (it + moved) - moved.values.toSet() }
        if (moved.isNotEmpty()) userData.update { moved.entries.fold(this) { data, (from, to) -> data.moved(from, to) } }
        _retagged.emit(old.mapNotNull { index.track(it.id) })
    }

    private companion object {
        const val SCAN_TIMEOUT_MS = 5_000L
    }
}

/** The albums and artists of the edited songs that have no songs left in [index], and where the songs are now. */
internal fun movedIds(old: List<Track>, index: MediaIndex): Map<String, String> = buildMap {
    for (before in old) {
        val after = index.track(before.id) ?: continue
        if (index.collection(before.collectionId) == null) put(before.collectionId, after.collectionId)
        before.artistIds.zip(after.artistIds).forEach { (from, to) -> if (index.artist(from) == null) put(from, to) }
    }
}

fun EditResult.message(): String {
    val songs = changed.size + refused.size + failed.size
    return when {
        notEnoughSpace -> "Not enough storage"
        changed.size == songs -> "Saved"
        songs > 1 -> "${songs - changed.size} of $songs songs couldn’t be changed"
        refused.isNotEmpty() -> "This file’s tags can’t be changed safely"
        else -> "The song couldn’t be changed"
    }
}
