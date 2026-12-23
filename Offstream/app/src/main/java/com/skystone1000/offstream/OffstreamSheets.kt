package com.skystone1000.offstream

import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import com.skystone1000.offstream.data.LIKED_ID
import com.skystone1000.offstream.data.Lyrics
import com.skystone1000.offstream.data.MusicRepository
import com.skystone1000.offstream.data.model.Artist
import com.skystone1000.offstream.data.model.CollectionType
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.Video
import com.skystone1000.offstream.data.model.counted
import com.skystone1000.offstream.data.shareText
import com.skystone1000.offstream.media.PlaylistFile
import com.skystone1000.offstream.media.isExternalId
import com.skystone1000.offstream.media.tags.SongEditing
import com.skystone1000.offstream.navigation.Navigator
import com.skystone1000.offstream.navigation.Route
import com.skystone1000.offstream.playback.sleepOption
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.player.PlayerViewModel
import com.skystone1000.offstream.ui.components.AddToPlaylistSheet
import com.skystone1000.offstream.ui.components.CollectionOptionsSheet
import com.skystone1000.offstream.ui.components.ConfirmDialog
import com.skystone1000.offstream.ui.components.ImportPlaylistsSheet
import com.skystone1000.offstream.ui.components.ItemActions
import com.skystone1000.offstream.ui.components.PlayerSheet
import com.skystone1000.offstream.ui.components.PlaylistNameDialog
import com.skystone1000.offstream.ui.components.ShareLyricsSheet
import com.skystone1000.offstream.ui.components.TrackOptionsSheet
import com.skystone1000.offstream.ui.components.contentsOf
import com.skystone1000.offstream.ui.components.missingSongs
import com.skystone1000.offstream.ui.components.subtitleOf
import com.skystone1000.offstream.ui.pip.LocalPipHost
import com.skystone1000.offstream.userdata.UserDataRepository
import com.skystone1000.offstream.userdata.addToPlaylist
import com.skystone1000.offstream.userdata.createPlaylist
import com.skystone1000.offstream.userdata.deletePlaylist
import com.skystone1000.offstream.userdata.removeFromPlaylist
import com.skystone1000.offstream.userdata.renamePlaylist
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The sheet or dialog that is open over the current screen. */
sealed interface AppSheet {
    /** [playlistId] is set when the track was picked inside a playlist of the user, so it can be removed from it. */
    data class TrackOptions(val track: Track, val playlistId: String? = null) : AppSheet
    data class CollectionOptions(val collection: MediaCollection) : AppSheet
    data class ArtistOptions(val artist: Artist) : AppSheet
    data object Player : AppSheet

    /** Opens on the line sung at [positionMs]. */
    data class ShareLyrics(val track: Track, val lyrics: Lyrics, val positionMs: Long) : AppSheet
    data class AddToPlaylist(val tracks: List<Track>) : AppSheet

    /** Makes a playlist and adds [tracks] to it. Without tracks, it opens the new playlist. */
    data class NewPlaylist(val tracks: List<Track> = emptyList(), val name: String = "") : AppSheet
    data class RenamePlaylist(val playlist: MediaCollection) : AppSheet
    data class DeletePlaylist(val playlist: MediaCollection) : AppSheet
    data object ImportPlaylists : AppSheet

    /** Of a playlist or of Liked. */
    data class RemoveMissing(val playlist: MediaCollection) : AppSheet

    /** The edit forms go by id, so that they can be saved and opened again (see [AppSheetSaver]). */
    data class EditSong(val trackId: String) : AppSheet
    data class EditAlbum(val albumId: String) : AppSheet
}

/** Only the edit forms are worth it: with them, what was typed would be lost. Any other sheet is opened again with a tap. */
val AppSheetSaver = Saver<AppSheet?, List<String>>(
    save = {
        when (it) {
            is AppSheet.EditSong -> listOf("song", it.trackId)
            is AppSheet.EditAlbum -> listOf("album", it.albumId)
            else -> emptyList()
        }
    },
    restore = { saved ->
        when (saved.firstOrNull()) {
            "song" -> AppSheet.EditSong(saved[1])
            "album" -> AppSheet.EditAlbum(saved[1])
            else -> null
        }
    },
)

internal const val COULD_NOT_SAVE = "Couldn’t save. Is the phone’s storage full?"

/** Draws [sheet] and wires what the user picks in it to the player, the user's data and the navigator. */
@Composable
fun OffstreamSheets(
    sheet: AppSheet?,
    onSheet: (AppSheet?) -> Unit,
    repository: MusicRepository,
    player: PlayerState,
    playerViewModel: PlayerViewModel,
    userData: UserDataRepository,
    navigator: Navigator,
    deviceActions: DeviceActions,
    editing: SongEditing,
    playlistFiles: PlaylistFiles,
    playlistFileActions: PlaylistFileActions,
    resumePosition: (Video) -> Long,
    onMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val dismiss = { onSheet(null) }
    val latest by rememberUpdatedState(repository)
    fun open(route: Route) {
        while (navigator.top.isFullScreen) navigator.pop()
        navigator.push(route)
    }
    fun actions(tracks: List<Track>) = ItemActions(
        onPlayNext = { playerViewModel.playNext(tracks); onMessage("Playing next") },
        onAddToQueue = { playerViewModel.addToQueue(tracks); onMessage("Added to queue") },
        onAddToPlaylist = { onSheet(AppSheet.AddToPlaylist(tracks)) }.takeIf { tracks.any { !isExternalId(it.id) } },
    )
    fun trackActions(track: Track) = actions(listOf(track)).copy(
        onToggleLike = { playerViewModel.toggleLike(track) }.takeIf { !isExternalId(track.id) },
        liked = player.isLiked(track),
        onGoToAlbum = track.collectionId.takeIf { !track.isVideo && repository.collection(it) != null }?.let { { open(Route.Collection(it)) } },
        onGoToArtist = track.artistIds.firstOrNull { repository.artist(it) != null }?.let { { open(Route.Artist(it)) } },
        onShare = deviceActions.share(track),
        onDelete = deviceActions.delete(track),
        onEdit = { onSheet(AppSheet.EditSong(track.id)) }.takeIf { canEdit(track) },
    )
    fun addTo(playlistId: String, name: String, tracks: List<Track>) = scope.launch {
        val added = userData.updateAndGet { addToPlaylist(playlistId, tracks.map { it.id }) }
        onMessage(
            when (added) {
                null -> COULD_NOT_SAVE
                0 -> "Already in $name"
                else -> "Added to $name"
            },
        )
    }

    when (sheet) {
        null -> Unit
        is AppSheet.TrackOptions -> TrackOptionsSheet(
            sheet.track,
            trackActions(sheet.track).copy(
                onPlayAudioOnly = repository.video(sheet.track.id)?.let { video ->
                    {
                        while (navigator.top.isFullScreen) navigator.pop()
                        playerViewModel.playVideo(video, resumePosition(video))
                    }
                },
                onRemoveFromPlaylist = sheet.playlistId?.let { id -> { userData.update { removeFromPlaylist(id, sheet.track.id) } } },
            ),
            dismiss,
        )
        is AppSheet.CollectionOptions -> {
            val c = sheet.collection
            val songs = repository.tracksOf(c)
            CollectionOptionsSheet(
                c.title, repository.subtitleOf(c), c.color, c.artworkUri,
                actions(songs).copy(
                    onRename = { onSheet(AppSheet.RenamePlaylist(c)) }.takeIf { c.isUserPlaylist },
                    onExport = { playlistFileActions.export(c) }.takeIf { (c.isUserPlaylist || c.id == LIKED_ID) && songs.any(::isOnPhone) },
                    onRemoveMissing = { onSheet(AppSheet.RemoveMissing(c)) }.takeIf { c.missing > 0 },
                    missing = c.missingSongs,
                    onDeletePlaylist = { onSheet(AppSheet.DeletePlaylist(c)) }.takeIf { c.isUserPlaylist },
                    // Changing only some of them would tear the album apart.
                    onEdit = { onSheet(AppSheet.EditAlbum(c.id)) }.takeIf { c.type == CollectionType.Album && songs.isNotEmpty() && (songs + repository.hiddenIn(c.id)).all(::canEdit) },
                ),
                dismiss,
            )
        }
        is AppSheet.ArtistOptions -> CollectionOptionsSheet(
            sheet.artist.name, "Artist · ${sheet.artist.trackCount.counted("song")}", sheet.artist.color, sheet.artist.artworkUri,
            actions(repository.tracksByArtist(sheet.artist.id)), dismiss, circle = true,
        )
        AppSheet.Player -> {
            val track = player.current
            if (track == null) LaunchedEffect(Unit) { dismiss() } else PlayerSheet(
                track, player.sleepOption, player.sleepEndsAtMs, player.speed,
                onSleep = playerViewModel::setSleepTimer, onSpeed = playerViewModel::setSpeed, onEqualizer = rememberEqualizer(player.audioSessionId),
                actions = trackActions(track), onDismiss = dismiss,
            )
        }
        is AppSheet.ShareLyrics -> ShareLyricsSheet(
            sheet.lyrics, sheet.positionMs,
            onShare = { deviceActions.shareText(shareText(it, sheet.track.title, sheet.track.artistNames)) },
            onDismiss = dismiss,
        )
        is AppSheet.AddToPlaylist -> AddToPlaylistSheet(
            repository.playlists.filter { it.isUserPlaylist }, sheet.tracks.map { it.id }, repository::contentsOf,
            onPick = { addTo(it.id, it.title, sheet.tracks) },
            onNew = { onSheet(AppSheet.NewPlaylist(sheet.tracks)) },
            onDismiss = dismiss,
        )
        is AppSheet.NewPlaylist -> PlaylistNameDialog("New playlist", "Create", sheet.name, onDismiss = dismiss, onConfirm = { name ->
            scope.launch {
                val id = userData.updateAndGet { createPlaylist(name, System.currentTimeMillis()) }
                if (id == null) {
                    onMessage(COULD_NOT_SAVE)
                } else if (sheet.tracks.isEmpty()) {
                    // The repository learns of the playlist a moment later, and the page can't open before that.
                    snapshotFlow { latest }.first { it.collection(id) != null }
                    open(Route.Collection(id))
                } else {
                    addTo(id, name.trim().ifEmpty { "the new playlist" }, sheet.tracks)
                }
            }
        })
        is AppSheet.RenamePlaylist -> PlaylistNameDialog("Rename playlist", "Rename", sheet.playlist.title, onDismiss = dismiss, onConfirm = { name ->
            userData.update { renamePlaylist(sheet.playlist.id, name) }
        })
        is AppSheet.DeletePlaylist -> ConfirmDialog(
            "Delete “${sheet.playlist.title}”?", "The playlist is deleted. Its songs and videos stay on your phone.", "Delete",
            onConfirm = {
                if (navigator.top == Route.Collection(sheet.playlist.id)) navigator.pop()
                userData.update { deletePlaylist(sheet.playlist.id) }
            },
            onDismiss = dismiss,
        )
        AppSheet.ImportPlaylists -> {
            val files by produceState<List<PlaylistFile>?>(null) { value = playlistFiles.onPhone() }
            ImportPlaylistsSheet(files, onPick = playlistFiles::import, onChooseOther = playlistFileActions.import, onDismiss = dismiss)
        }
        is AppSheet.RemoveMissing -> ConfirmDialog(
            "Remove ${sheet.playlist.missingSongs?.name}?",
            if (sheet.playlist.missing == 1) "It leaves “${sheet.playlist.title}” for good. If the file comes back later, you have to add it again."
            else "They leave “${sheet.playlist.title}” for good. If the files come back later, you have to add them again.",
            "Remove", onConfirm = { userData.removeMissing(sheet.playlist.id) }, onDismiss = dismiss,
        )
        is AppSheet.EditSong -> {
            val track = remember(sheet) { repository.track(sheet.trackId) }
            if (track == null) LaunchedEffect(sheet) { dismiss() } else EditTags(listOf(track), null, 0, editing, onMessage, dismiss)
        }
        is AppSheet.EditAlbum -> {
            val album = remember(sheet) { repository.collection(sheet.albumId) }
            if (album == null) LaunchedEffect(sheet) { dismiss() } else {
                val hidden = remember(album) { repository.hiddenIn(album.id) }
                EditTags(remember(album) { repository.tracksOf(album) + hidden }, album, hidden.size, editing, onMessage, dismiss)
            }
        }
    }
}

/** Opens the system's equalizer for the player, or null when the phone has none. */
@Composable
internal fun rememberEqualizer(audioSessionId: Int): (() -> Unit)? {
    val context = LocalContext.current
    val pip = LocalPipHost.current
    // The panel only accepts callers that ask for a result.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    val intent = remember(audioSessionId) {
        Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
            .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
            .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
    }
    val available = remember(intent) { audioSessionId > 0 && context.packageManager.queryIntentActivities(intent, 0).isNotEmpty() }
    return if (available) { { pip?.beforeOwnScreen(); launcher.launch(intent) } } else null
}
