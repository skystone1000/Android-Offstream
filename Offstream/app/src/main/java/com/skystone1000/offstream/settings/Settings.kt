package com.skystone1000.offstream.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.skystone1000.offstream.userdata.dataOr
import com.skystone1000.offstream.userdata.tryUpdate
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable

/** What happens when the user leaves a video that is playing. */
@Serializable
enum class BackgroundVideoMode { Pause, PlayAudio, PictureInPicture }

/** The choices for [Settings.crossfadeSec]. */
val CROSSFADE_CHOICES = listOf(0, 3, 6, 12)

/** What the user can choose. It goes into backups and to a new phone, so it has nothing that is only true on this one: see [DeviceState]. */
@Serializable
data class Settings(
    val backgroundVideo: BackgroundVideoMode = BackgroundVideoMode.PictureInPicture,
    val resumeVideos: Boolean = true,
    /** Songs shorter than this are hidden. 0 shows everything. */
    val minTrackDurationSec: Int = 30,
    val excludedFolders: Set<String> = emptySet(),
    /** Plays loud songs quieter, by their ReplayGain tags. */
    val levelVolume: Boolean = false,
    /** How long one song fades into the next. 0 is off. */
    val crossfadeSec: Int = 0,
)

private val BackgroundVideo = stringPreferencesKey("background_video")
private val ResumeVideos = booleanPreferencesKey("resume_videos")
private val MinTrackDuration = intPreferencesKey("min_track_duration_sec")
private val ExcludedFolders = stringSetPreferencesKey("excluded_folders")
private val LevelVolume = booleanPreferencesKey("level_volume")
private val CrossfadeSec = intPreferencesKey("crossfade_sec")

fun Preferences.toSettings(): Settings {
    val defaults = Settings()
    return Settings(
        backgroundVideo = BackgroundVideoMode.entries.firstOrNull { it.name == this[BackgroundVideo] } ?: defaults.backgroundVideo,
        resumeVideos = this[ResumeVideos] ?: defaults.resumeVideos,
        minTrackDurationSec = this[MinTrackDuration] ?: defaults.minTrackDurationSec,
        excludedFolders = this[ExcludedFolders] ?: defaults.excludedFolders,
        levelVolume = this[LevelVolume] ?: defaults.levelVolume,
        crossfadeSec = this[CrossfadeSec]?.takeIf { it in CROSSFADE_CHOICES } ?: defaults.crossfadeSec,
    )
}

fun MutablePreferences.write(settings: Settings) {
    this[BackgroundVideo] = settings.backgroundVideo.name
    this[ResumeVideos] = settings.resumeVideos
    this[MinTrackDuration] = settings.minTrackDurationSec
    this[ExcludedFolders] = settings.excludedFolders
    this[LevelVolume] = settings.levelVolume
    this[CrossfadeSec] = settings.crossfadeSec
}

/** The settings, kept in a Preferences DataStore. [settings] is null until they have been read once. */
class SettingsRepository(private val store: DataStore<Preferences>, scope: CoroutineScope) {
    val settings: StateFlow<Settings?> = store.dataOr(emptyPreferences()).map { it.toSettings() }.stateIn(scope, SharingStarted.Eagerly, null)

    /** What is stored, or null when it can't be read. Unlike [settings], this never stands in with the defaults. */
    suspend fun current(): Settings? = try {
        store.data.first().toSettings()
    } catch (_: IOException) {
        null
    }

    /** False when it couldn't be saved. */
    suspend fun update(transform: (Settings) -> Settings): Boolean =
        store.tryUpdate { old -> old.toMutablePreferences().apply { write(transform(old.toSettings())) } }
}
