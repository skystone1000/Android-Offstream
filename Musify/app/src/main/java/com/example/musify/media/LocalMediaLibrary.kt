package com.example.musify.media

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import com.example.musify.data.DemoMedia
import com.example.musify.settings.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One folder with media in it. [path] ends with a slash; empty is the storage root. */
data class FolderSummary(val path: String, val songs: Int, val videos: Int)

/**
 * The device's songs and videos, plus the bundled demo pair, kept up to date while the app runs: it scans again
 * when MediaStore changes, and filters again when the settings do. A new lyrics or subtitle file alone doesn't start a
 * scan (following every file would mean one for each new photo); the next scan finds it.
 */
@OptIn(FlowPreview::class)
class LocalMediaLibrary(
    private val scanner: MediaStoreScanner,
    private val resolver: ContentResolver,
    private val packageName: String,
    settings: Flow<Settings>,
    private val scope: CoroutineScope,
) {
    private class Rows(val audio: List<AudioRow>, val video: List<VideoRow>, val sidecars: List<SidecarRow> = emptyList())

    private val rows = MutableStateFlow<Rows?>(null)
    private val requests = Channel<Unit>(Channel.CONFLATED)
    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var observing = false

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    /** Null until the first scan is done, so screens can tell "still loading" from "nothing here". */
    val index: StateFlow<MediaIndex?> = combine(
        rows.filterNotNull(),
        settings.map { it.minTrackDurationSec to it.excludedFolders }.distinctUntilChanged(),
    ) { rows, (minSeconds, excluded) ->
        MediaIndex.build(
            rows.audio, rows.video,
            audioBaseUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI.toString(),
            videoBaseUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI.toString(),
            minTrackDurationMs = minSeconds * 1000L,
            excludedFolders = excluded,
            sidecars = Sidecars(rows.sidecars),
        )
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, null)

    /** Every folder with media in it, hidden ones included. */
    val allFolders: StateFlow<List<FolderSummary>> = rows.filterNotNull()
        .map { r ->
            val songs = r.audio.groupingBy { it.folder }.eachCount()
            val videos = r.video.groupingBy { it.folder }.eachCount()
            (songs.keys + videos.keys).sortedWith(String.CASE_INSENSITIVE_ORDER).map { FolderSummary(it, songs[it] ?: 0, videos[it] ?: 0) }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        // One scan at a time; requests made during a scan add up to a single extra one.
        scope.launch { requests.receiveAsFlow().collect { scan() } }
        // Copying an album sends a burst of changes: wait until it's quiet.
        scope.launch { changes.debounce(1_000).collect { rescan() } }
    }

    /** Scans, and from now on follows changes. Call again when the user grants more access. */
    fun start() {
        if (!observing) {
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) { changes.tryEmit(Unit) }
            }
            try {
                resolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
                resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
                observing = true
            } catch (e: SecurityException) {
                // Old Android versions may refuse this without the media permission. The next start tries again.
                Log.w(TAG, "Can't follow changes yet", e)
            }
        }
        rescan()
    }

    fun rescan() { requests.trySend(Unit) }

    private suspend fun scan() {
        _scanning.value = true
        try {
            val demo = Rows(listOf(DemoMedia.audio(packageName)), listOf(DemoMedia.video(packageName)))
            rows.value = scanOr(rows.value ?: demo) {
                coroutineScope {
                    val audio = async { scanner.audio() }
                    val video = async { scanner.videos() }
                    // On its own, so trouble with these files never costs the songs.
                    val sidecars = async { scanOr(rows.value?.sidecars.orEmpty()) { scanner.sidecars() } }
                    Rows(demo.audio + audio.await(), demo.video + video.await(), sidecars.await())
                }
            }
        } finally {
            _scanning.value = false
        }
    }
}

private const val TAG = "LocalMediaLibrary"

/** What [scan] finds, or [previous] when it fails: MediaStore can throw while a memory card is being taken out. */
internal suspend fun <T> scanOr(previous: T, scan: suspend () -> T): T = try {
    scan()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w(TAG, "The scan failed", e)
    previous
}
