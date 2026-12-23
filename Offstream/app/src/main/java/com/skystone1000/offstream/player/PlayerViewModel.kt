package com.skystone1000.offstream.player

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.skystone1000.offstream.OffstreamApplication
import com.skystone1000.offstream.data.LocalMusicRepository
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.Video
import com.skystone1000.offstream.data.model.asTrack
import com.skystone1000.offstream.data.model.folderName
import com.skystone1000.offstream.playback.BrowseTree
import com.skystone1000.offstream.playback.OffstreamCommands
import com.skystone1000.offstream.playback.PlayContext
import com.skystone1000.offstream.playback.PlaybackService
import com.skystone1000.offstream.playback.PlayerSnapshot
import com.skystone1000.offstream.playback.SleepOption
import com.skystone1000.offstream.playback.VideoQueueAction
import com.skystone1000.offstream.playback.context
import com.skystone1000.offstream.playback.resolveQueue
import com.skystone1000.offstream.playback.sleepOption
import com.skystone1000.offstream.playback.startingOverIfFinished
import com.skystone1000.offstream.playback.toMediaItem
import com.skystone1000.offstream.playback.toMediaItems
import com.skystone1000.offstream.playback.toMetadata
import com.skystone1000.offstream.playback.toMinutes
import com.skystone1000.offstream.playback.toPlayContext
import com.skystone1000.offstream.playback.toRestorable
import com.skystone1000.offstream.playback.toState
import com.skystone1000.offstream.playback.toStoredItem
import com.skystone1000.offstream.playback.trackKey
import com.skystone1000.offstream.playback.videoQueueAction
import com.skystone1000.offstream.userdata.StoredSubtitle
import com.skystone1000.offstream.userdata.UserData
import com.skystone1000.offstream.userdata.addSubtitle
import com.skystone1000.offstream.userdata.forget
import com.skystone1000.offstream.userdata.recordCollection
import com.skystone1000.offstream.userdata.removeSubtitle
import com.skystone1000.offstream.userdata.toggleLike
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
enum class RepeatMode { Off, All, One }

fun RepeatMode.toPlayer(): Int = when (this) {
    RepeatMode.Off -> Player.REPEAT_MODE_OFF
    RepeatMode.All -> Player.REPEAT_MODE_ALL
    RepeatMode.One -> Player.REPEAT_MODE_ONE
}

fun Int.toRepeatMode(): RepeatMode = RepeatMode.entries.first { it.toPlayer() == this }

/** A queue item with its place in the player's queue, because the same song can be queued twice. */
@Immutable
data class QueuedTrack(val mediaIndex: Int, val track: Track)

@Immutable
data class PlayerState(
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
    /** What plays after the current item, in play order. */
    val upNext: List<QueuedTrack> = emptyList(),
    val isPlaying: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.Off,
    val speed: Float = 1f,
    /** Where playback started from, e.g. "Late Night Drive". */
    val contextTitle: String = "",
    val contextLabel: String = "",
    /** The id of the album, playlist, folder or artist it started from. */
    val contextId: String? = null,
    val likedTrackIds: Set<String> = emptySet(),
    /** A message to show once, then clear with [PlayerViewModel.consumeError]. */
    val lastError: String? = null,
    /** Wall-clock time, or SLEEP_AT_END_OF_TRACK. Null when the timer is off. */
    val sleepEndsAtMs: Long? = null,
    val sleepOption: SleepOption = SleepOption.Off,
    val audioSessionId: Int = AudioEffect.ERROR_BAD_VALUE,
) {
    val current: Track? get() = queue.getOrNull(index)
    fun isLiked(track: Track?) = track != null && track.id in likedTrackIds
}

/**
 * The UI's view of the player that lives in [PlaybackService]: commands go to it through a MediaController, and
 * what it reports back becomes [state].
 */
@OptIn(UnstableApi::class)
class PlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as OffstreamApplication).container
    private val library = container.library
    private val userData = container.userData

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)

    /** Apart from [state], because it changes twice a second and few parts of the UI show it. */
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _player = MutableStateFlow<Player?>(null)

    /** The controller, once connected. The video surface attaches to it. */
    val player: StateFlow<Player?> = _player.asStateFlow()

    private var controller: MediaController? = null

    /** What the user asked for, done one after the other once the controller is connected and the last queue is back. */
    private val commands = Channel<suspend (MediaController) -> Unit>(Channel.UNLIMITED)
    private val connecting: ListenableFuture<MediaController>
    private var ticker: Job? = null
    private var mediaItems: List<MediaItem> = emptyList()
    private var queue: List<Track> = emptyList()
    private var upNextIndices: List<Int> = emptyList()

    /** The types and [trackKey]s that the user had chosen before the video was loaded again. */
    private var tracksToChoose: List<Pair<Int, String?>> = emptyList()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) readQueue()
            if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED)) {
                upNextIndices = player.upNextIndices()
            }
            sync()
        }

        override fun onTracksChanged(tracks: Tracks) { controller?.let { chooseTracks(it, tracks) } }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onCustomCommand(controller: MediaController, command: SessionCommand, args: Bundle): ListenableFuture<SessionResult> {
            if (command == OffstreamCommands.ERROR) {
                val title = args.getString(OffstreamCommands.ERROR_TITLE).orEmpty()
                _state.update { it.copy(lastError = if (title.isEmpty()) "Couldn’t play this file" else "Couldn’t play “$title”") }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onExtrasChanged(controller: MediaController, extras: Bundle) = readExtras(extras)
    }

    init {
        connecting = MediaController.Builder(application, SessionToken(application, ComponentName(application, PlaybackService::class.java)))
            .setListener(controllerListener)
            .buildAsync()
        connecting.addListener({ if (!connecting.isCancelled) onConnectionResult() }, ContextCompat.getMainExecutor(application))
        viewModelScope.launch {
            userData.data.filterNotNull().collect { data -> _state.update { it.copy(likedTrackIds = data.likedTrackIds.toSet()) } }
        }
        // A new scan can bring back, rename or remove what is queued.
        viewModelScope.launch {
            library.index.collect {
                resolveQueue()
                sync()
            }
        }
    }

    private fun onConnectionResult() {
        try {
            onConnected(connecting.get())
        } catch (e: ExecutionException) {
            Log.e("PlayerViewModel", "No connection to the playback service", e)
            viewModelScope.launch { for (ignored in commands) _state.update { it.copy(lastError = "Playback isn’t available. Try starting Offstream again.") } }
        }
    }

    private fun onConnected(connected: MediaController) {
        controller = connected
        connected.addListener(playerListener)
        readExtras(connected.sessionExtras)
        readQueue()
        upNextIndices = connected.upNextIndices()
        sync()
        viewModelScope.launch {
            restoreLastSession(connected)
            _player.value = connected
            for (command in commands) command(connected)
        }
    }

    /** Brings back the queue of last time, paused. It isn't prepared, so no notification appears until play. */
    private suspend fun restoreLastSession(controller: MediaController) {
        val stored = container.savedSession() ?: return
        val library = container.repository.filterNotNull().first()
        if (controller.mediaItemCount > 0) return
        val queue = withContext(Dispatchers.Default) {
            stored.toRestorable { library.track(it) != null }?.startingOverIfFinished { library.track(it)?.durationMs ?: 0 }
        } ?: return
        val items = withContext(Dispatchers.Default) { queue.items.toMediaItems(library::track) }
        controller.shuffleModeEnabled = stored.shuffle
        controller.repeatMode = stored.repeat.toPlayer()
        controller.playlistMetadata = stored.context.toMetadata()
        if (stored.shuffle) {
            controller.sendCustomCommand(OffstreamCommands.SHUFFLE_ORDER, bundleOf(OffstreamCommands.ORDER to queue.shuffleOrder.toIntArray()))
        }
        controller.pause() // A play button that found nothing to play leaves the player set to play.
        controller.setMediaItems(items, queue.index, queue.positionMs)
    }

    private fun withPlayer(command: suspend (MediaController) -> Unit) { commands.trySend(command) }

    private fun MediaController.start() {
        if (playbackState == Player.STATE_IDLE) prepare()
        play()
    }

    /**
     * Replaces the queue with [tracks] and plays from [startIndex]. [contextLabel], [contextTitle] and [contextId]
     * say where it came from ("Playing from playlist", its name, its id). Shuffle stays as it is unless [shuffle]
     * says otherwise; turning it on from the first track starts anywhere. [startPositionMs] gives the place in the
     * track it starts from.
     */
    fun play(
        tracks: List<Track>, startIndex: Int = 0, contextLabel: String = "", contextTitle: String = "",
        shuffle: Boolean? = null, contextId: String? = null, startPositionMs: (Track) -> Long = { 0 },
    ) {
        if (tracks.isEmpty()) return
        val start = if (shuffle == true && startIndex == 0) tracks.indices.random() else startIndex.coerceIn(tracks.indices)
        withPlayer { it.playQueue(tracks, start, PlayContext(contextLabel, contextTitle, contextId), shuffle, startPositionMs(tracks[start])) }
        if (contextId != null) userData.update { recordCollection(contextId) }
    }

    private suspend fun MediaController.playQueue(
        tracks: List<Track>, start: Int, context: PlayContext, shuffle: Boolean? = null, startPositionMs: Long = 0,
    ) {
        val items = tracks.toMediaItems()
        val shuffled = shuffle ?: shuffleModeEnabled
        // Off and on again, so the service makes a new random order for the new queue.
        shuffleModeEnabled = false
        setMediaItems(items, start, startPositionMs)
        shuffleModeEnabled = shuffled
        playlistMetadata = context.toMetadata()
        prepare()
        play()
    }

    /** Off the main thread, because "all songs" can be ten thousand. */
    private suspend fun List<Track>.toMediaItems() = withContext(Dispatchers.Default) { map(Track::toMediaItem) }

    /** Plays [video] now without losing the queue: it goes in right after the current item (see [videoQueueAction]). */
    fun playVideo(video: Video, startPositionMs: Long = 0) =
        playVideo(video.asTrack(), PlayContext("Playing from videos", folderName(video.folder), "f:${video.folder}"), startPositionMs)

    /** Plays a file another app opened: a video like any other, a song as a queue of its own. */
    fun playExternal(track: Track, startPositionMs: Long = 0) {
        val context = PlayContext("Playing from another app", track.title)
        if (track.isVideo) playVideo(track, context, startPositionMs) else play(listOf(track), 0, context.label, context.title)
    }

    private fun playVideo(video: Track, context: PlayContext, startPositionMs: Long) = withPlayer { player ->
        val item = video.toMediaItem()
        // Asks the player itself: what [state] knows can be a moment behind, and a wrong answer would replace the queue.
        val queueIds = List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId }
        val action = videoQueueAction(queueIds, player.currentMediaItemIndex, player.upNextIndices(), video.id)
        when (action) {
            VideoQueueAction.StartNew -> {
                player.setMediaItems(listOf(item), 0, startPositionMs)
                player.playlistMetadata = context.toMetadata()
            }
            VideoQueueAction.OpenCurrent -> if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            VideoQueueAction.InsertNext, is VideoQueueAction.MoveNext -> {
                if (action is VideoQueueAction.MoveNext) player.removeMediaItem(action.fromIndex)
                val next = player.currentMediaItemIndex + 1
                player.addMediaItem(next, item)
                player.seekTo(next, startPositionMs)
            }
        }
        player.start()
    }

    /** Adds a subtitle file to a video and shows it. */
    fun addSubtitle(videoId: String, subtitle: StoredSubtitle) =
        changeSubtitles(videoId, show = true, onFailure = { if (subtitle.uri !in userData.data.value.subtitleFiles()) stopReading(subtitle.uri) }) {
            addSubtitle(videoId, subtitle)
        }

    /** Takes a subtitle file away from a video again. The file itself stays. */
    fun removeSubtitle(videoId: String, uri: String) = changeSubtitles(videoId, show = false) { removeSubtitle(videoId, uri) }

    private fun changeSubtitles(videoId: String, show: Boolean, onFailure: () -> Unit = {}, change: UserData.() -> UserData) {
        container.scope.launch {
            val saved = changeUserData(change)
            if (saved == null) {
                onFailure()
                _state.update { it.copy(lastError = "The subtitles couldn't be saved") }
                return@launch
            }
            library.index.value?.let { LocalMusicRepository(it, saved) }?.track(videoId)?.let { reloadCurrent(it, show) }
        }
    }

    /** Changes the user's data, and gives back the permission to read subtitle files that no video has any more. */
    private suspend fun changeUserData(change: UserData.() -> UserData): UserData? {
        val (before, after) = userData.updateAndGet { change().let { it to (this to it) } } ?: return null
        (before.subtitleFiles() - after.subtitleFiles()).forEach(::stopReading)
        return after
    }

    private fun UserData?.subtitleFiles(): Set<String> = this?.subtitles.orEmpty().values.flatten().map { it.uri }.toSet()

    private fun stopReading(uri: String) = try {
        getApplication<Application>().contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (e: SecurityException) {
        Log.d("PlayerViewModel", "No permission left for $uri")
        Unit
    }

    /**
     * Loads the video that is playing again, with other subtitle files, and goes on at the same place. As a new item
     * next to the old one: the player ignores the new files when an item is replaced by one with the same uri.
     */
    private fun reloadCurrent(track: Track, showSubtitles: Boolean) = withPlayer { player ->
        if (player.currentMediaItem?.mediaId != track.id) return@withPlayer
        // The player ties a choice to the numbered track (see [trackKey]), and would forget it.
        val chosen = player.currentTracks.groups.filter { it.mediaTrackGroup in player.trackSelectionParameters.overrides }
        tracksToChoose = chosen.filter { it.type == C.TRACK_TYPE_AUDIO || !showSubtitles }
            .flatMap { group -> List(group.length) { it }.filter(group::isTrackSelected).map { group.type to trackKey(group.getTrackFormat(it).id) } }
        val old = player.currentMediaItemIndex
        player.addMediaItem(old + 1, track.toMediaItem())
        player.seekTo(old + 1, player.currentPosition)
        player.removeMediaItem(old)
        if (showSubtitles) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
        }
    }

    /** Chooses the same tracks again after [reloadCurrent]. */
    private fun chooseTracks(player: Player, tracks: Tracks) {
        if (tracks.isEmpty || tracksToChoose.isEmpty()) return
        val overrides = tracks.groups.flatMap { group ->
            List(group.length) { it }.filter { group.type to trackKey(group.getTrackFormat(it).id) in tracksToChoose }
                .map { TrackSelectionOverride(group.mediaTrackGroup, it) }
        }
        tracksToChoose = emptyList()
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().apply { overrides.forEach(::setOverrideForType) }.build()
    }

    /** Plays what an assistant was asked for, the way a car does. */
    fun playFromSearch(query: String) {
        viewModelScope.launch {
            val library = container.repository.filterNotNull().first()
            val found = withContext(Dispatchers.Default) { BrowseTree(library).requestFor(query) }
            if (found != null) play(found.tracks, found.index, found.context.label, found.context.title, contextId = found.context.id)
            else _state.update { it.copy(lastError = if (query.isBlank()) "There are no songs to play" else "Nothing found for “$query”") }
        }
    }

    /** Puts [tracks] right after the current item. */
    fun playNext(tracks: List<Track>) = enqueue(tracks) { it.currentMediaItemIndex + 1 }

    fun addToQueue(tracks: List<Track>) = enqueue(tracks) { it.mediaItemCount }

    private fun enqueue(tracks: List<Track>, position: (Player) -> Int) = withPlayer {
        if (it.mediaItemCount == 0) {
            it.playQueue(tracks, 0, PlayContext("Playing from", "Your queue"))
        } else {
            val items = tracks.toMediaItems()
            it.addMediaItems(position(it), items)
        }
    }

    fun removeFromQueue(mediaIndex: Int) = withPlayer { if (mediaIndex in 0 until it.mediaItemCount) it.removeMediaItem(mediaIndex) }

    /** Only while not shuffled: a shuffled queue plays in its own order, so moving an item would do nothing. */
    fun moveInQueue(from: Int, to: Int) = withPlayer { if (!it.shuffleModeEnabled) it.moveMediaItem(from, to) }

    fun skipToIndex(mediaIndex: Int) = withPlayer {
        it.seekToDefaultPosition(mediaIndex)
        it.start()
    }

    fun togglePlay() = withPlayer {
        when {
            it.mediaItemCount == 0 -> Unit
            it.playWhenReady && it.playbackState != Player.STATE_ENDED && it.playbackState != Player.STATE_IDLE -> it.pause()
            else -> {
                if (it.playbackState == Player.STATE_ENDED) it.seekToDefaultPosition(it.currentTimeline.getFirstWindowIndex(it.shuffleModeEnabled))
                it.start()
            }
        }
    }

    fun pause() = withPlayer { it.pause() }

    fun next() = withPlayer { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }

    /** Back to the start of the track after 3 s, as players do; else the previous track. */
    fun previous() = withPlayer { it.seekToPrevious() }

    fun seekTo(positionMs: Long) = withPlayer { it.seekTo(positionMs.coerceAtLeast(0)) }

    fun toggleShuffle() = withPlayer { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = withPlayer {
        val modes = RepeatMode.entries
        it.repeatMode = modes[(it.repeatMode.toRepeatMode().ordinal + 1) % modes.size].toPlayer()
    }

    fun setSpeed(speed: Float) = withPlayer { it.setPlaybackSpeed(speed) }

    fun setSleepTimer(option: SleepOption) = withPlayer {
        it.sendCustomCommand(OffstreamCommands.SLEEP, bundleOf(OffstreamCommands.SLEEP_MINUTES to option.toMinutes()))
    }

    fun toggleLike(track: Track) = userData.update { toggleLike(track.id) }

    /** Drops everything but the current item (the "Clear queue" action). */
    fun clearUpNext() = withPlayer {
        val index = it.currentMediaItemIndex
        if (index + 1 < it.mediaItemCount) it.removeMediaItems(index + 1, it.mediaItemCount)
        if (index > 0) it.removeMediaItems(0, index)
    }

    /** Takes a deleted file out of the queue, the playlists and everything else. */
    fun forget(trackId: String) {
        withPlayer { player ->
            for (i in player.mediaItemCount - 1 downTo 0) if (player.getMediaItemAt(i).mediaId == trackId) player.removeMediaItem(i)
        }
        container.scope.launch { changeUserData { forget(trackId) } } // Also when the app is closed right now.
    }

    fun consumeError() = _state.update { it.copy(lastError = null) }

    private fun readQueue() {
        val player = controller ?: return
        val items = List(player.mediaItemCount) { player.getMediaItemAt(it) }
        if (items == mediaItems) return // The timeline also changes when a duration becomes known.
        mediaItems = items
        resolveQueue()
    }

    private fun resolveQueue() {
        val index = library.index.value
        queue = resolveQueue(mediaItems.map { it.toStoredItem() }) { index?.track(it) }
    }

    /** The service does it, because it also ends mute when a song starts. */
    fun setMuted(muted: Boolean) = withPlayer { it.sendCustomCommand(OffstreamCommands.MUTE, bundleOf(OffstreamCommands.MUTED to muted)) }

    private fun readExtras(extras: Bundle) = _state.update {
        it.copy(
            sleepEndsAtMs = if (extras.containsKey(OffstreamCommands.SLEEP_ENDS_AT)) extras.getLong(OffstreamCommands.SLEEP_ENDS_AT) else null,
            sleepOption = sleepOption(extras.getInt(OffstreamCommands.SLEEP_MINUTES)),
            audioSessionId = extras.getInt(OffstreamCommands.AUDIO_SESSION_ID, AudioEffect.ERROR_BAD_VALUE),
        )
    }

    private fun sync() {
        val player = controller ?: return
        val context = player.playlistMetadata.toPlayContext()
        val snapshot = PlayerSnapshot(
            queue = queue,
            currentIndex = player.currentMediaItemIndex,
            upNextIndices = upNextIndices,
            isPlaying = !Util.shouldShowPlayButton(player), // Still true while buffering, so the button doesn't flicker.
            durationMs = player.duration.coerceAtLeast(0),
            shuffle = player.shuffleModeEnabled,
            repeat = player.repeatMode.toRepeatMode(),
            speed = player.playbackParameters.speed,
        )
        _state.update {
            snapshot.toState(it).copy(contextLabel = context.label, contextTitle = context.title, contextId = context.id)
        }
        _positionMs.value = player.currentPosition.coerceAtLeast(0)
        if (player.isPlaying) startTicker() else stopTicker()
    }

    /** The queue after the current item, in play order (follows shuffle). */
    private fun Player.upNextIndices(): List<Int> {
        val timeline = currentTimeline
        if (timeline.isEmpty) return emptyList()
        return generateSequence(currentMediaItemIndex) { i ->
            timeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, shuffleModeEnabled).takeIf { it != C.INDEX_UNSET }
        }.drop(1).take(timeline.windowCount).toList()
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = viewModelScope.launch {
            while (isActive) {
                controller?.let { _positionMs.value = it.currentPosition.coerceAtLeast(0) }
                delay(500)
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    override fun onCleared() {
        stopTicker()
        controller?.removeListener(playerListener)
        MediaController.releaseFuture(connecting)
    }
}
