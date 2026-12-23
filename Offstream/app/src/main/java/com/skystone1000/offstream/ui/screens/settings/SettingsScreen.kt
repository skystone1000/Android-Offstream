package com.skystone1000.offstream.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.JoinInner
import androidx.compose.material.icons.rounded.PictureInPicture
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.model.counted
import com.skystone1000.offstream.data.model.folderName
import com.skystone1000.offstream.media.FolderSummary
import com.skystone1000.offstream.media.isExcluded
import com.skystone1000.offstream.settings.BackgroundVideoMode
import com.skystone1000.offstream.settings.CROSSFADE_CHOICES
import com.skystone1000.offstream.settings.Settings
import com.skystone1000.offstream.ui.components.BackBar
import com.skystone1000.offstream.ui.components.ChoiceRow
import com.skystone1000.offstream.ui.components.LocalShellClearance
import com.skystone1000.offstream.ui.components.SettingDivider
import com.skystone1000.offstream.ui.components.SettingRow
import com.skystone1000.offstream.ui.components.SettingsSection
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.layout.sideRoom
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Spacing

/** What the Settings screen knows about the library. */
data class LibrarySummary(val songs: Int, val videos: Int, val folders: List<FolderSummary>, val scanning: Boolean)

private val SHORT_AUDIO = listOf(0 to "Off", 30 to "Shorter than 30 seconds", 60 to "Shorter than 1 minute")

private val LEAVING_VIDEO = listOf(
    BackgroundVideoMode.PictureInPicture to "Picture-in-picture",
    BackgroundVideoMode.PlayAudio to "Keep playing the sound",
    BackgroundVideoMode.Pause to "Pause",
)

private val MAX_WIDTH = 640.dp

/**
 * 19 Settings: the library, playback, videos, the user's data, and about the app.
 *
 * @param onOpenEqualizer null when the phone has no equalizer.
 */
@Composable
fun SettingsScreen(
    settings: Settings,
    library: LibrarySummary,
    versionName: String,
    pipSupported: Boolean,
    onUpdate: ((Settings) -> Settings) -> Unit,
    onRescan: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenEqualizer: (() -> Unit)?,
    onBackUp: () -> Unit,
    onRestore: () -> Unit,
    onImportPlaylists: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(OffstreamColors.Background).sideInsets()) {
        BackBar(onBack)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = MAX_WIDTH).padding(horizontal = Spacing.screen)) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            LibrarySection(settings, library, onUpdate, onRescan, onOpenFolders)
            SettingsSection("Playback") {
                if (onOpenEqualizer != null) {
                    SettingRow(Icons.Rounded.Equalizer, "Equalizer", "Opens your phone's equalizer", onClick = onOpenEqualizer)
                    SettingDivider()
                }
                SettingRow(
                    Icons.AutoMirrored.Rounded.VolumeUp, "Level the volume", "Plays loud songs quieter. Uses the ReplayGain tags in your files.",
                    checked = settings.levelVolume, onCheckedChange = { on -> onUpdate { it.copy(levelVolume = on) } },
                )
                SettingDivider()
                SettingRow(Icons.Rounded.JoinInner, "Crossfade", "Fades each song into the next. Songs of the same album play on without a fade.")
                Column(Modifier.selectableGroup()) {
                    CROSSFADE_CHOICES.forEach { seconds ->
                        val label = if (seconds == 0) "Off" else "$seconds seconds"
                        ChoiceRow(label, settings.crossfadeSec == seconds, { onUpdate { it.copy(crossfadeSec = seconds) } })
                    }
                }
            }
            VideoSection(settings, pipSupported, onUpdate)
            SettingsSection("Your data") {
                SettingRow(Icons.Rounded.Backup, "Back up", "Playlists, likes, play counts and settings in one file", onClick = onBackUp)
                SettingDivider()
                SettingRow(Icons.Rounded.SettingsBackupRestore, "Restore", "Adds a backup to what you have now", onClick = onRestore)
                SettingDivider()
                SettingRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Import playlists", "From .m3u and .m3u8 files", onClick = onImportPlaylists)
            }
            SettingsSection("About") {
                SettingRow(Icons.Rounded.Album, "Offstream", "Version $versionName")
                SettingDivider()
                SettingRow(Icons.Rounded.PrivacyTip, "Privacy policy", "Opens in your browser", onClick = onOpenPrivacyPolicy)
            }
            Spacer(Modifier.height(LocalShellClearance.current))
        }
    }
}

@Composable
private fun LibrarySection(
    settings: Settings, library: LibrarySummary, onUpdate: ((Settings) -> Settings) -> Unit, onRescan: () -> Unit, onOpenFolders: () -> Unit,
) = SettingsSection("Library") {
    SettingRow(
        Icons.Rounded.Refresh, "Rescan", "${library.songs.counted("song")} · ${library.videos.counted("video")}",
        enabled = !library.scanning, onClick = onRescan,
        trailing = {
            if (library.scanning) {
                CircularProgressIndicator(Modifier.size(20.dp), color = OffstreamColors.Accent, strokeWidth = 2.dp)
            } else {
                Text("Scan now", style = MaterialTheme.typography.titleSmall, color = OffstreamColors.Accent)
            }
        },
    )
    SettingDivider()
    SettingRow(Icons.Rounded.Schedule, "Hide short audio", "Leave out ringtones and voice notes")
    Column(Modifier.selectableGroup()) {
        SHORT_AUDIO.forEach { (seconds, label) ->
            ChoiceRow(label, settings.minTrackDurationSec == seconds, { onUpdate { it.copy(minTrackDurationSec = seconds) } })
        }
    }
    SettingDivider()
    val hidden = library.folders.count { isExcluded(it.path, settings.excludedFolders) }
    SettingRow(
        Icons.Outlined.Folder, "Folders",
        if (hidden == 0) "All ${library.folders.size} shown" else "$hidden of ${library.folders.size} hidden",
        onClick = onOpenFolders,
    )
}

@Composable
private fun VideoSection(settings: Settings, pipSupported: Boolean, onUpdate: ((Settings) -> Settings) -> Unit) = SettingsSection("Videos") {
    SettingRow(Icons.Rounded.PictureInPicture, "When you leave a playing video", if (pipSupported) "Going home or to another app" else "Picture-in-picture isn't supported on this device")
    // Without picture-in-picture that mode keeps the sound going, so that is the choice to show.
    val mode = settings.backgroundVideo.takeIf { pipSupported || it != BackgroundVideoMode.PictureInPicture } ?: BackgroundVideoMode.PlayAudio
    Column(Modifier.selectableGroup()) {
        LEAVING_VIDEO.filter { pipSupported || it.first != BackgroundVideoMode.PictureInPicture }.forEach { (choice, label) ->
            ChoiceRow(label, mode == choice, { onUpdate { it.copy(backgroundVideo = choice) } })
        }
    }
    SettingDivider()
    SettingRow(
        Icons.Rounded.History, "Resume videos", "Go on where you left off",
        checked = settings.resumeVideos, onCheckedChange = { on -> onUpdate { it.copy(resumeVideos = on) } },
    )
}

/** 19b Folders: turn a folder off to hide what's in it. */
@Composable
fun FoldersScreen(settings: Settings, folders: List<FolderSummary>, onUpdate: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(OffstreamColors.Background).sideInsets()) {
        BackBar(onBack, title = "Folders")
        BoxWithConstraints { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = sideRoom(maxWidth, MAX_WIDTH) + Spacing.screen)) {
            item {
                Text(
                    "Turn a folder off to hide its songs and videos.", style = MaterialTheme.typography.bodyMedium,
                    color = OffstreamColors.TextMuted, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
            }
            items(folders, key = { it.path }) { folder ->
                // A folder inside a hidden one is hidden with it, so its own switch can't do anything.
                val hiddenByParent = isExcluded(folder.path, settings.excludedFolders - folder.path)
                val contents = listOfNotNull(
                    folder.songs.counted("song").takeIf { folder.songs > 0 },
                    folder.videos.counted("video").takeIf { folder.videos > 0 },
                ).joinToString()
                val path = folder.path.trimEnd('/')
                SettingRow(
                    Icons.Outlined.Folder, folderName(folder.path),
                    if ('/' in path) "$path · $contents" else contents,
                    enabled = !hiddenByParent,
                    checked = !hiddenByParent && folder.path !in settings.excludedFolders,
                    onCheckedChange = { shown ->
                        onUpdate { it.copy(excludedFolders = if (shown) it.excludedFolders - folder.path else it.excludedFolders + folder.path) }
                    },
                )
            }
            item { Spacer(Modifier.height(LocalShellClearance.current)) }
        } }
    }
}

private val PreviewFolders = listOf(FolderSummary("Demo/", 1, 1), FolderSummary("Music/Road/", 18, 0), FolderSummary("Recordings/", 40, 0))

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SettingsPreview() = OffstreamTheme {
    SettingsScreen(Settings(), LibrarySummary(248, 36, PreviewFolders, false), "2.0.0", true, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun FoldersPreview() = OffstreamTheme { FoldersScreen(Settings(excludedFolders = setOf("Recordings/")), PreviewFolders, {}, {}) }
