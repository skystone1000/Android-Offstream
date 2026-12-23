package com.example.musify

import android.app.Application
import android.os.Build
import android.provider.MediaStore
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.musify.data.DemoMedia
import com.example.musify.data.LocalMusicRepository
import com.example.musify.media.ArtworkLoader
import com.example.musify.media.LocalMediaLibrary
import com.example.musify.media.LyricsLoader
import com.example.musify.media.MediaAccess
import com.example.musify.media.MediaStoreScanner
import com.example.musify.media.grantedMedia
import com.example.musify.media.mediaAccess
import com.example.musify.media.readyRepository
import com.example.musify.media.scanOr
import com.example.musify.media.tags.SongEditing
import com.example.musify.playback.SessionRepository
import com.example.musify.playback.afterNewIds
import com.example.musify.settings.DeviceState
import com.example.musify.settings.SettingsRepository
import com.example.musify.userdata.JsonSerializer
import com.example.musify.userdata.StoredPlace
import com.example.musify.userdata.StoredQueue
import com.example.musify.userdata.StoredSession
import com.example.musify.userdata.UserDataRepository
import com.example.musify.userdata.UserDataSerializer
import com.example.musify.widget.NowPlaying
import com.example.musify.widget.PlayerWidget
import com.example.musify.widget.WidgetButton
import com.example.musify.widget.goingOn
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The app's long-lived objects, made once per process and shared by the UI and the playback service. */
class AppContainer(private val app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settings = SettingsRepository(
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        ) { app.preferencesDataStoreFile("settings") },
        scope,
    )

    val session = SessionRepository(
        app.jsonStore("queue.json", JsonSerializer(StoredQueue.serializer(), StoredQueue())),
        app.jsonStore("place.json", JsonSerializer(StoredPlace.serializer(), StoredPlace())),
        scope,
    )

    val device = DeviceState(
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        ) { app.preferencesDataStoreFile("device") },
        scope,
    )

    private val scanner = MediaStoreScanner(app.contentResolver)

    val library = LocalMediaLibrary(
        scanner, app.contentResolver, app.packageName, ::mediaVersion, app::grantedMedia, settings.settings.filterNotNull(), scope,
    )

    val userData = UserDataRepository(app.jsonStore("userdata.json", UserDataSerializer), scope, library.files, canReadSubtitle = { uri ->
        app.contentResolver.persistedUriPermissions.any { it.isReadPermission && it.uri.toString() == uri }
    }, isNewInstall = { app.packageManager.getPackageInfo(app.packageName, 0).run { firstInstallTime == lastUpdateTime } })

    val artwork = ArtworkLoader(app)
    val lyrics = LyricsLoader(app)
    // Its copies of songs are not in the cache, which Android may empty at any time.
    val editing = SongEditing(app.contentResolver, File(app.filesDir, "edits"), library, userData, scope)

    val backups = Backups(app.contentResolver, userData, settings, library.files, scope)
    val playlistFiles = PlaylistFiles(app.contentResolver, scanner, userData, library.files, scope, isShown = { library.index.value?.track(it) != null || library.index.value == null })

    /** Set by the playback service, for the widget. Null while the service has nothing to play or isn't running. */
    val nowPlaying = MutableStateFlow<NowPlaying?>(null)

    /** What the widget asks of the playback service. */
    val widgetButtons = MutableSharedFlow<WidgetButton>(extraBufferCapacity = 4)

    init {
        scope.launch { library.index.collect { lyrics.clear() } } // After each scan.
        // Also right at the start: Android may have ended the app before it could say so.
        scope.launch { combine(nowPlaying, library.index, ::Pair).collectLatest { PlayerWidget.update(app, this@AppContainer) } }
    }

    private fun mediaVersion(): String? = MediaStore.getVersion(app)

    /** The last queue as it was saved, but without songs whose id is another song's by now. */
    suspend fun savedSession(): StoredSession? {
        val stored = session.load() ?: return null
        val version = withContext(Dispatchers.IO) { scanOr(null) { mediaVersion() } }
        if (stored.mediaVersion.isEmpty() || version == null || stored.mediaVersion == version) return stored
        val library = readyRepository()
        return stored.afterNewIds { id -> library?.track(id) }
    }

    /** The last queue where play would go on with it, without the files that are gone as far as the library knows. */
    suspend fun lastSession(): StoredSession? {
        val stored = savedSession() ?: return null
        val index = library.index.value?.takeIf { canReadMedia() }
        return stored.goingOn(exists = { index == null || index.track(it) != null }, durationMs = { index?.track(it)?.durationMs ?: 0 })
    }

    /** Whether Android lets Musify read any media right now. */
    fun canReadMedia(): Boolean = mediaAccess(Build.VERSION.SDK_INT, app.grantedMedia()) != MediaAccess.None

    fun canPlay(trackId: String): Boolean = canReadMedia() || DemoMedia.isDemo(trackId)

    /**
     * The library combined with what the user did with it, made off the main thread. Null until both have been read.
     * They arrive one after the other, so the ids are matched to the very scan they are shown with.
     */
    val repository: StateFlow<LocalMusicRepository?> = combine(
        library.index.filterNotNull(),
        // These change every few seconds during a video, and nothing in the repository depends on them.
        userData.data.filterNotNull().map { it.copy(videoPositions = emptyMap()) }.distinctUntilChanged(),
    ) { index, user -> LocalMusicRepository(index, userData.on(index.phone, user)).apply { prepare() } }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)
}

private fun <T> Application.jsonStore(name: String, serializer: JsonSerializer<T>): DataStore<T> =
    DataStoreFactory.create(serializer, ReplaceFileCorruptionHandler { serializer.defaultValue }) { dataStoreFile(name) }
