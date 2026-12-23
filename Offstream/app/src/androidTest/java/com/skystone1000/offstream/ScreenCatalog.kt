package com.skystone1000.offstream

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import com.skystone1000.offstream.data.PreviewData
import com.skystone1000.offstream.data.model.asTrack
import com.skystone1000.offstream.media.FolderSummary
import com.skystone1000.offstream.media.MediaAccess
import com.skystone1000.offstream.media.OnboardingAction
import com.skystone1000.offstream.media.PlaylistFile
import com.skystone1000.offstream.media.SubtitleFile
import com.skystone1000.offstream.navigation.BrowseKind
import com.skystone1000.offstream.navigation.Tab
import com.skystone1000.offstream.playback.SleepOption
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.player.QueuedTrack
import com.skystone1000.offstream.settings.Settings
import com.skystone1000.offstream.ui.components.AddToPlaylistSheet
import com.skystone1000.offstream.ui.components.ButtonVariant
import com.skystone1000.offstream.ui.components.CollectionOptionsSheet
import com.skystone1000.offstream.ui.components.ConfirmDialog
import com.skystone1000.offstream.ui.components.EditTagsSheet
import com.skystone1000.offstream.ui.components.FormCover
import com.skystone1000.offstream.ui.components.ImportPlaylistsSheet
import com.skystone1000.offstream.ui.components.ItemActions
import com.skystone1000.offstream.ui.components.MiniPlayer
import com.skystone1000.offstream.ui.components.Missing
import com.skystone1000.offstream.ui.components.PlayerSheet
import com.skystone1000.offstream.ui.components.PlaylistNameDialog
import com.skystone1000.offstream.ui.components.ShareLyricsSheet
import com.skystone1000.offstream.ui.components.ShellLayout
import com.skystone1000.offstream.ui.components.ShellPage
import com.skystone1000.offstream.ui.components.SpeedSheet
import com.skystone1000.offstream.ui.components.TagField
import com.skystone1000.offstream.ui.components.TrackOptionsSheet
import com.skystone1000.offstream.ui.screens.artist.ArtistScreen
import com.skystone1000.offstream.ui.screens.browse.BrowseScreen
import com.skystone1000.offstream.ui.screens.collection.CollectionScreen
import com.skystone1000.offstream.ui.screens.home.HomeScreen
import com.skystone1000.offstream.ui.screens.library.LibraryScreen
import com.skystone1000.offstream.ui.screens.onboarding.OnboardingScreen
import com.skystone1000.offstream.ui.screens.player.LyricsScreen
import com.skystone1000.offstream.ui.screens.player.NowPlayingScreen
import com.skystone1000.offstream.ui.screens.player.PlayerActions
import com.skystone1000.offstream.ui.screens.player.QueueScreen
import com.skystone1000.offstream.ui.screens.search.SearchResultsScreen
import com.skystone1000.offstream.ui.screens.search.SearchScreen
import com.skystone1000.offstream.ui.screens.settings.FoldersScreen
import com.skystone1000.offstream.ui.screens.settings.LibrarySummary
import com.skystone1000.offstream.ui.screens.settings.SettingsScreen
import com.skystone1000.offstream.ui.screens.video.SubtitleActions
import com.skystone1000.offstream.ui.screens.video.TracksSheet
import com.skystone1000.offstream.ui.screens.video.VideoPlayerScreen
import com.skystone1000.offstream.ui.screens.videos.VideosScreen
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.userdata.RestoreSummary
import java.lang.reflect.Proxy

/** Fits the emulator, so that a dp is as large as Google's checks think it is. */
val PHONE = DpSize(390.dp, 840.dp)
val SIDEWAYS = DpSize(844.dp, 390.dp)
val UNFOLDED = DpSize(673.dp, 841.dp)
val TABLET = DpSize(1280.dp, 800.dp)
val SPLIT = DpSize(411.dp, 400.dp)

/** A window of [size], whatever the phone it is drawn on. */
@Composable
fun InWindow(size: DpSize, fontScale: Float = 1f, content: @Composable () -> Unit) {
    DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size) then DeviceConfigurationOverride.FontScale(fontScale)) {
        DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(bars())) { OffstreamTheme(content) }
    }
}

/** The system bars of a phone without a notch, whatever the one it runs on has. */
@Composable
private fun bars(): WindowInsetsCompat {
    val px = with(LocalDensity.current) { 24.dp.roundToPx() } // The forced size changes the density.
    return WindowInsetsCompat.Builder()
        .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, px, 0, 0))
        .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, px))
        .build()
}

/** Every page and sheet with invented content, for the tests that go through all of them. A new page or sheet needs a line here, and a picture ([ScreenPicturesTest]). */
object ScreenCatalog {
    val repository = PreviewData.repository
    val song = repository.allTracks.first()

    private val FOLDERS = listOf(FolderSummary("Music/Road", 12, 0), FolderSummary("Movies/Family", 0, 4))
    private val ALL_ACTIONS = ItemActions({}, {}, {}, {}, true, {}, {}, {}, {}, {}, {}, {}, {}, onEdit = {})

    /** The sheet only asks it something when a track is chosen. */
    private val NO_PLAYER = Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, _, _ -> null } as Player
    private val TRACKS = Tracks(listOf("en", "es").flatMap { language ->
        listOf(MimeTypes.AUDIO_AAC, MimeTypes.APPLICATION_SUBRIP).map { type ->
            val format = Format.Builder().setSampleMimeType(type).setLanguage(language).build()
            Tracks.Group(TrackGroup(format), false, intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(language == "en"))
        }
    })

    @Composable
    fun NowPlaying() = NowPlayingScreen(
        PlayerState(queue = listOf(song), index = 0, isPlaying = true, durationMs = 227_000, contextLabel = "Playing from album", contextTitle = "Demo album"),
        { 86_000 }, PreviewData.lyrics, PlayerActions(), {}, {}, {}, {}, {},
    )

    @Composable
    fun Video(isPlaying: Boolean = false) {
        val video = repository.videos.first()
        VideoPlayerScreen(
            null, PlayerState(queue = listOf(video.asTrack()), index = 0, isPlaying = isPlaying, durationMs = video.durationMs), { 0 }, video, repository.videos.drop(1), Settings(),
            PlayerActions(), {}, {}, {}, {}, {}, {}, {}, {}, {}, { _, _ -> },
        )
    }

    @Composable
    fun EditSong(errors: Map<TagField, String> = emptyMap(), onSave: () -> Unit = {}) {
        val fields = remember { TagField.entries.associateWith { TextFieldState(if (it.isNumber) "2021" else "Glass Highway") } }
        EditTagsSheet(null, 0, FormCover(null, OffstreamColors.Ember), fields, errors, canSave = errors.isEmpty(), {}, {}, onSave, {})
    }

    /** Every page, in the shell when it has bars around it. */
    val pages: Map<String, @Composable () -> Unit> = buildMap {
        val nothing = PlayerState()
        fun shell(name: String, page: @Composable () -> Unit) = put(name) {
            ShellLayout(
                Tab.Home, {}, showBars = true,
                miniPlayer = { MiniPlayer(song, true, { 0.4f }, {}, {}, it) },
            ) { ShellPage(content = page) }
        }
        shell("home") { HomeScreen(repository, emptyMap(), false, {}, {}, {}, {}, {}, {}, {}, {}, {}, hour = 20) }
        shell("search") { SearchScreen({}, {}, {}, {}) }
        shell("results") { SearchResultsScreen(repository, nothing, "demo", {}, { _, _ -> }, {}, {}, {}, {}, {}) }
        shell("videos") { VideosScreen(repository.videos, emptyMap(), MediaAccess.PartialVideo, {}, {}, {}, {}) }
        shell("library") { LibraryScreen(repository, "p1", true, {}, {}, {}, {}, {}) }
        shell("album") { CollectionScreen(repository.albums.first(), repository, nothing, {}, { _, _, _ -> }, {}, {}, {}) }
        shell("playlist") { CollectionScreen(repository.playlists.last(), repository, nothing, {}, { _, _, _ -> }, {}, {}, {}, onMoveTrack = { _, _ -> }) }
        shell("playlist with missing songs") {
            CollectionScreen(repository.playlists.last().copy(missing = 3), repository, nothing, {}, { _, _, _ -> }, {}, {}, {}, onMoveTrack = { _, _ -> })
        }
        shell("artist") { ArtistScreen(repository.artists.first(), repository, nothing, {}, { _, _, _ -> }, {}, {}, {}) }
        BrowseKind.entries.forEach { kind -> shell("browse $kind") { BrowseScreen(kind, repository, nothing, {}, { _, _ -> }, {}, {}, {}) } }
        shell("settings") { SettingsScreen(Settings(), LibrarySummary(12, 4, FOLDERS, false), "1.0", true, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
        shell("folders") { FoldersScreen(Settings(), FOLDERS, {}, {}) }
        put("onboarding") { OnboardingScreen(OnboardingAction.Request, {}, {}) }
        put("now playing") { NowPlaying() }
        put("queue") {
            val queue = repository.allTracks.take(6)
            QueueScreen(
                PlayerState(queue = queue, index = 0, upNext = queue.drop(1).mapIndexed { i, t -> QueuedTrack(i + 1, t) }, contextTitle = "Demo album"),
                PlayerActions(), {}, {}, {}, { _, _ -> }, {}, {},
            )
        }
        put("lyrics") { LyricsScreen(PlayerState(queue = listOf(song), index = 0, durationMs = 227_000), { 0 }, PreviewData.lyrics, PlayerActions(), loading = false, onClose = {}) }
        put("video") { Video() }
    }

    val sheets: Map<String, @Composable () -> Unit> = mapOf(
        "track options" to { TrackOptionsSheet(song, ALL_ACTIONS) {} },
        "collection options" to { CollectionOptionsSheet("Demo playlist", "Playlist · 3 songs", OffstreamColors.Cobalt, null, ALL_ACTIONS, {}) },
        "options of a playlist with missing songs" to {
            val actions = ItemActions(onAddToPlaylist = {}, onRename = {}, onExport = {}, onRemoveMissing = {}, missing = Missing(3, 0), onDeletePlaylist = {})
            CollectionOptionsSheet("Demo playlist", "Playlist · 3 songs", OffstreamColors.Cobalt, null, actions, {})
        },
        "add to playlist" to { AddToPlaylistSheet(repository.playlists, listOf("t2"), { "3 songs" }, {}, {}, {}) },
        "player options" to { PlayerSheet(song, SleepOption.Off, null, 1f, {}, {}, {}, ALL_ACTIONS, {}) },
        "speed" to { SpeedSheet(1f, {}, {}) },
        "audio and subtitles" to { TracksSheet(NO_PLAYER, TRACKS, SubtitleActions(listOf(SubtitleFile("a", MimeTypes.APPLICATION_SUBRIP, "en", "Road.en.srt", picked = true)), {}, {})) {} },
        "share lyrics" to { ShareLyricsSheet(PreviewData.lyrics, 0, {}, {}) },
        "new playlist" to { PlaylistNameDialog("New playlist", "Create", "Road", {}, {}) },
        "delete playlist" to { ConfirmDialog("Delete “Road”?", "The playlist is deleted. Its songs and videos stay on your phone.", "Delete", {}, {}) },
        "remove missing songs" to {
            ConfirmDialog("Remove 3 missing songs?", "They leave “Road” for good. If the files come back later, you have to add them again.", "Remove", {}, {})
        },
        "restore a backup" to {
            ConfirmDialog("Restore this backup?", restoreText("23 December 2026", RestoreSummary(4, 120, 3)), "Restore", {}, {}, ButtonVariant.Primary)
        },
        "import playlists" to {
            ImportPlaylistsSheet(listOf(PlaylistFile("a", "Road trip.m3u8", "Music/Playlists/"), PlaylistFile("b", "Sunday morning.m3u", "")), {}, {}, {})
        },
        "import playlists without any" to { ImportPlaylistsSheet(emptyList(), {}, {}, {}) },
        "edit song" to { EditSong() },
        "edit song with errors" to { EditSong(mapOf(TagField.Title to "A song needs a title", TagField.Year to "Use 1000 to 2999")) },
        "edit album" to {
            val fields = remember { listOf(TagField.Album, TagField.Year, TagField.Genre).associateWith { TextFieldState("Demo") } }
            EditTagsSheet(12, 2, FormCover(null, OffstreamColors.Ember), fields, emptyMap(), canSave = true, {}, {}, {}, {})
        },
        "restore an edit" to { ConfirmDialog("Restore “Glass Highway”?", "Editing this song was interrupted, so its file may be damaged. Offstream kept a copy from before the edit.", "Restore", {}, {}, ButtonVariant.Primary, "Not now") },
    )
}
