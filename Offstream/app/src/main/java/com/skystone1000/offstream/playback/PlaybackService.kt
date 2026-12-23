package com.skystone1000.offstream.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.os.bundleOf
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.skystone1000.offstream.AppContainer
import com.skystone1000.offstream.MainActivity
import com.skystone1000.offstream.appContainer
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.media.changes
import com.skystone1000.offstream.media.readyRepository
import com.skystone1000.offstream.player.toPlayer
import com.skystone1000.offstream.player.toRepeatMode
import com.skystone1000.offstream.userdata.StoredItem
import com.skystone1000.offstream.userdata.StoredSession
import com.skystone1000.offstream.userdata.recordCollection
import com.skystone1000.offstream.userdata.recordPlay
import com.skystone1000.offstream.userdata.saveVideoPosition
import com.skystone1000.offstream.widget.NowPlaying
import com.skystone1000.offstream.widget.WidgetButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns the app's one player, for songs and videos, and keeps it playing with the app in the background. The UI
 * reaches it through a MediaController (PlayerViewModel); the notification, the lock screen and headset buttons
 * reach it through the session. Cars also read the library from it ([BrowseTree]).
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {
    private lateinit var container: AppContainer
    private lateinit var player: ExoPlayer
    private lateinit var session: MediaLibrarySession

    private var consecutiveErrors = 0
    private var ticker: Job? = null
    private var sleepTimer: Job? = null
    private var sleepOption: SleepOption = SleepOption.Off
    private var sleepEndsAtMs: Long? = null

    /** Tells cars when the library changed. Runs once somebody has opened it. */
    private var libraryUpdates: Job? = null

    /** The only thing that decides the player's volume. */
    private var volume = VolumeControl()

    /** The item whose playing time is being counted. */
    private val playTime = PlayTimeTracker(SystemClock::elapsedRealtime)
    private var counted: StoredItem? = null
    private var isReadingAgain = false
    private var countedDurationMs = 0L

    /** The queue as stored items, rebuilt only when the queue changes. */
    private var storedQueue: List<StoredItem> = emptyList()

    /** The play order of a shuffled queue that is being brought back, until that queue is in the player. */
    private var savedOrder: List<Int>? = null

    override fun onCreate() {
        super.onCreate()
        container = checkNotNull(appContainer)
        val audioSession = getSystemService(AudioManager::class.java).generateAudioSessionId()
        player = ExoPlayer.Builder(this, renderers())
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .apply {
                if (audioSession != AudioManager.ERROR) audioSessionId = audioSession
                setShuffleOrder(QueueShuffleOrder({ currentMediaItemIndex }))
                // Only the video screen turns the picture on, so a video that nobody watches costs no decoding.
                trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).build()
                addListener(listener)
            }
        container.session.onNewPlayer()
        session = MediaLibrarySession.Builder(this, player, callback)
            .setBitmapLoader(CacheBitmapLoader(ArtworkBitmapLoader(container.artwork, lifecycleScope)))
            .setSessionActivity(
                PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
            )
            .setSessionExtras(sessionExtras())
            .build()
        sendAudioSession(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
        followWidget()
        followEdits()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        saveSession()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        countPlay()
        savePosition()
        saveSession()
        sendAudioSession(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        player.removeListener(listener)
        container.nowPlaying.value = null
        session.release()
        player.release()
        super.onDestroy()
    }

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (isReadingAgain) return // Still the same play of the same song.
            countPlay()
            // Here and not in the UI, which does nothing while the app is in the background.
            updateVolume { onItem(isVideo = mediaItem?.toStoredItem()?.isVideo == true) }
            counted = mediaItem?.toStoredItem()
            countedDurationMs = 0
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                playTime.onPlaying()
                startTicker()
            } else {
                playTime.onPaused()
                ticker?.cancel()
                savePosition()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                consecutiveErrors = 0
            }
            if (playbackState == Player.STATE_ENDED) countPlay()
        }

        override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
            // While it plays, the ticker saves the place. After a seek in a paused item, nothing else would.
            if (reason == Player.DISCONTINUITY_REASON_SEEK && old.windowUid == new.windowUid && !player.isPlaying) {
                savePosition()
                saveSession()
            }
            // The queue moves on from a video: remember where it was left.
            val left = old.mediaItem?.toStoredItem() ?: return
            if (left.isVideo && old.windowUid != new.windowUid) {
                val duration = if (left.id == counted?.id) countedDurationMs else 0
                val position = positionWhenLeft(old.positionMs, finished = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION)
                container.userData.update { saveVideoPosition(left.id, position, duration) }
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            if (shuffleModeEnabled) {
                (player.shuffleOrder as? QueueShuffleOrder)?.let { player.setShuffleOrder(it.startingAt(player.currentMediaItemIndex)) }
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
                storedQueue = List(player.mediaItemCount) { player.getMediaItemAt(it).toStoredItem() }
                applySavedOrder()
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) setSleepTimer(SleepOption.Off)
        }

        override fun onPlayerError(error: PlaybackException) {
            session.broadcastCustomCommand(
                OffstreamCommands.ERROR, bundleOf(OffstreamCommands.ERROR_TITLE to player.mediaMetadata.title?.toString().orEmpty()),
            )
            consecutiveErrors++
            when (ErrorPolicy.onError(consecutiveErrors, player.hasNextMediaItem())) {
                ErrorAction.SkipToNext -> {
                    player.seekToNextMediaItem()
                    player.prepare()
                }
                ErrorAction.Stop -> {
                    consecutiveErrors = 0
                    player.stop()
                }
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
            // Not with STATE_READY: an item the queue moves on to by itself is ready before it is current.
            if (player.duration > 0) countedDurationMs = player.duration
            if (events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_PLAYLIST_METADATA_CHANGED,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED, Player.EVENT_REPEAT_MODE_CHANGED,
                ) || events.contains(Player.EVENT_IS_PLAYING_CHANGED) && !player.isPlaying
            ) saveSession()
            container.nowPlaying.value = player.currentMediaItem?.let { NowPlaying(it.toStoredItem(), !Util.shouldShowPlayButton(player)) }
        }
    }

    private val callback = object : MediaLibrarySession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val access = controllerAccess(session.mayBrowse(controller), controller.controllerVersion == MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION)
            if (access == ControllerAccess.None) return MediaSession.ConnectionResult.reject()
            val full = access == ControllerAccess.Full
            val default = super.onConnect(session, controller)
            val commands = if (full) {
                MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
            } else {
                // By default everyone may read a library service. Leave out exactly that.
                SessionCommands.Builder().apply {
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.commands.filter(default.availableSessionCommands::contains).forEach(::add)
                }
            }
            if (controller.isOffstream) OffstreamCommands.ALL.forEach(commands::add)
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                .setAvailableSessionCommands(commands.build())
                .setAvailablePlayerCommands(if (full) MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS else default.availablePlayerCommands)
                .build()
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            followLibrary()
            return Futures.immediateFuture(LibraryResult.ofItem(BrowseNode(BrowseTree.ROOT, "Offstream", browsable = true).toMediaItem(packageName), params))
        }

        /** The four tabs are always there, so a car can wait for their songs before the library is ready. */
        override fun onSubscribe(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            followLibrary()
            if (parentId != BrowseTree.ROOT && parentId !in BrowseTree.TABS) return super.onSubscribe(session, browser, parentId, params)
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetItem(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = fromLibrary { tree -> tree.node(mediaId)?.let { LibraryResult.ofItem(it.toMediaItem(packageName), null) } }

        override fun onGetChildren(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = fromLibrary { tree -> tree.children(parentId)?.toPage(page, pageSize, params) }

        override fun onSearch(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            lifecycleScope.launch {
                val found = container.readyRepository()?.let { withContext(Dispatchers.Default) { BrowseTree(it).search(query).size } } ?: 0
                session.notifySearchResultChanged(browser, query, found, params)
            }
            return Futures.immediateFuture(LibraryResult.ofVoid(params))
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, page: Int, pageSize: Int, params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = fromLibrary { tree -> tree.search(query).toPage(page, pageSize, params) }

        /** Offstream's own queue comes with uris. A car only names a song, a list or what was asked for by voice. */
        override fun onSetMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val wanted = mediaItems.singleOrNull()?.takeIf { it.localConfiguration == null && mediaSession.mayBrowse(controller) }
                ?: return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
            return answer {
                val query = wanted.requestMetadata.searchQuery
                val tree = checkNotNull(container.readyRepository()) { "The library isn't available" }.let(::BrowseTree)
                val request = withContext(Dispatchers.Default) { if (query != null) tree.requestFor(query) else tree.request(wanted.mediaId) }
                checkNotNull(request) { "Nothing to play" }
                val items = withContext(Dispatchers.Default) { request.tracks.map(Track::toMediaItem) }
                player.playlistMetadata = request.context.toMetadata()
                request.context.id?.let { id -> container.userData.update { recordCollection(id) } }
                MediaSession.MediaItemsWithStartPosition(items, request.index, startPositionMs)
            }
        }

        override fun onCustomCommand(
            session: MediaSession, controller: MediaSession.ControllerInfo, customCommand: SessionCommand, args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand) {
                OffstreamCommands.SLEEP -> setSleepTimer(sleepOption(args.getInt(OffstreamCommands.SLEEP_MINUTES)))
                OffstreamCommands.MUTE -> updateVolume { copy(muted = args.getBoolean(OffstreamCommands.MUTED)) }
                OffstreamCommands.SHUFFLE_ORDER -> {
                    savedOrder = args.getIntArray(OffstreamCommands.ORDER)?.asList()
                    applySavedOrder()
                }
                else -> return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        /** A headset's play button, Android's resume card or the widget, after the app was closed. */
        override fun onPlaybackResumption(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, isForPlayback: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            return answer {
                val stored = container.savedSession() ?: throw UnsupportedOperationException("Nothing to resume")
                val library = container.readyRepository()
                val (queue, items) = withContext(Dispatchers.Default) {
                    val queue = stored.toRestorable { library == null || library.track(it) != null }
                        ?.startingOverIfFinished { library?.track(it)?.durationMs ?: 0 }
                    queue to queue?.items?.toMediaItems { library?.track(it) }
                }
                if (queue == null || items == null) throw UnsupportedOperationException("Nothing to resume")
                // Every item would fail and be skipped, and the place in the queue would be lost.
                if (isForPlayback && !container.canPlay(queue.items[queue.index].id)) throw UnsupportedOperationException("No access to media")
                if (!isForPlayback) { // Android only wants to know what could be resumed, for its card.
                    val item = items[queue.index].forDisplay(packageName)
                    return@answer MediaSession.MediaItemsWithStartPosition(listOf(item), 0, queue.positionMs)
                }
                player.shuffleModeEnabled = stored.shuffle
                player.repeatMode = stored.repeat.toPlayer()
                player.playlistMetadata = stored.context.toMetadata()
                savedOrder = queue.shuffleOrder.takeIf { stored.shuffle }
                MediaSession.MediaItemsWithStartPosition(items, queue.index, queue.positionMs)
            }
        }
    }

    /** First the file of an edited song changes, and a moment later its tags in the library. */
    private fun followEdits() {
        lifecycleScope.launch { container.editing.rewritten.collect(::readAgain) }
        lifecycleScope.launch {
            container.editing.retagged.collect { tracks ->
                val edited = tracks.associateBy { it.id }
                // The uri stays the same, so the player only takes over the new names and plays on.
                for (i in 0 until player.mediaItemCount) edited[player.getMediaItemAt(i).mediaId]?.let { player.replaceMediaItem(i, it.toMediaItem()) }
                val context = player.playlistMetadata.toPlayContext()
                val id = container.editing.moves.value[context.id] ?: return@collect
                val title = container.library.index.value?.let { it.collection(id)?.title ?: it.artist(id)?.name }
                player.playlistMetadata = context.copy(id = id, title = title ?: context.title).toMetadata()
            }
        }
    }

    /** What the player has loaded of this song is from the old file, where everything was in another place. */
    private fun readAgain(id: String) {
        val now = player.currentMediaItemIndex
        if (player.currentMediaItem?.mediaId == id) {
            isReadingAgain = true
            // As a new item next to the old one, because the player keeps what it has of an item that is only replaced.
            player.addMediaItem(now + 1, checkNotNull(player.currentMediaItem))
            player.seekTo(now + 1, player.currentPosition)
            player.removeMediaItem(now)
            isReadingAgain = false
        } else if (upcoming().take(LOADED_AHEAD).any { player.getMediaItemAt(it).mediaId == id }) {
            // It may be loaded already, for a change without a gap. A jump drops that, and this one is too short to hear.
            player.seekTo((player.currentPosition - SHORT_JUMP_MS).coerceAtLeast(0))
        }
    }

    /** The places in the queue after the current one, in the order in which they will play. */
    private fun upcoming(): Sequence<Int> = generateSequence(player.currentMediaItemIndex) { index ->
        player.currentTimeline.getNextWindowIndex(index, player.repeatMode, player.shuffleModeEnabled).takeIf { it != C.INDEX_UNSET }
    }.drop(1)

    /** What decodes and plays. Only the end is Offstream's own: it fades songs into each other and levels their volume. */
    private fun renderers() = object : DefaultRenderersFactory(this) {
        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink? {
            val out = super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams) ?: return null
            // Read on the player's thread, whenever it needs them.
            val settings = container.settings.settings
            return CrossfadeSink(out, seconds = { settings.value?.crossfadeSec ?: 0 }, level = { settings.value?.levelVolume == true })
        }
    }

    /** Not by its name alone, because an app says its name itself. */
    private val MediaSession.ControllerInfo.isOffstream get() = packageName == this@PlaybackService.packageName && uid == Process.myUid()

    private fun MediaSession.mayBrowse(controller: MediaSession.ControllerInfo): Boolean {
        val isCar = isAutoCompanionController(controller) || isAutomotiveController(controller)
        return mayBrowse(
            isOwnApp = controller.isOffstream, isTrusted = controller.isTrusted, isCar = isCar,
            // Before Android 13, Media3 can't verify the name of a car that starts a song, only of one that reads the lists.
            isNameVerified = isCar && (controller.isPackageNameVerified ||
                nameBelongsTo(controller.packageName, packageManager.getPackagesForUid(controller.uid)?.asList())),
        )
    }

    /** The widget's buttons come through [AppContainer], because Android won't start a paused service from them. */
    private fun followWidget() = lifecycleScope.launch {
        container.widgetButtons.collect { button ->
            when (button) {
                WidgetButton.Pause -> player.pause()
                WidgetButton.Previous -> player.seekToPrevious()
                WidgetButton.Next -> player.seekToNext()
            }
        }
    }

    /** Runs [work], and gives its result or what went wrong to Media3. */
    private fun <T : Any> answer(work: suspend () -> T): ListenableFuture<T> {
        val future = SettableFuture.create<T>()
        lifecycleScope.launch {
            try {
                future.set(work())
            } catch (e: CancellationException) {
                future.cancel(false)
                throw e
            } catch (e: Exception) {
                future.setException(e)
            }
        }
        return future
    }

    /** What [read] finds in the library. Null means that what was asked for doesn't exist (any more). */
    private fun <T : Any> fromLibrary(read: (BrowseTree) -> LibraryResult<T>?): ListenableFuture<LibraryResult<T>> = answer {
        when (val repository = container.readyRepository()) {
            null -> LibraryResult.ofError(SessionError.ERROR_SESSION_SETUP_REQUIRED)
            else -> withContext(Dispatchers.Default) { read(BrowseTree(repository)) } ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
        }
    }

    private fun List<BrowseNode>.toPage(page: Int, size: Int, params: LibraryParams?) =
        LibraryResult.ofItemList(page(page, size).map { it.toMediaItem(packageName) }, params)

    private fun followLibrary() {
        if (libraryUpdates != null) return
        libraryUpdates = lifecycleScope.launch {
            container.repository.changes().collect { repository ->
                val sizes = withContext(Dispatchers.Default) { BrowseTree(repository).let { tree -> BrowseTree.TABS.associateWith { tree.children(it).orEmpty().size } } }
                sizes.forEach { (tab, size) -> session.notifyChildrenChanged(tab, size, null) }
            }
        }
    }

    /** The app's command and the queue it belongs to arrive in either order, so this runs after both. */
    private fun applySavedOrder() {
        val saved = savedOrder ?: return
        if (player.mediaItemCount == 0) return
        savedOrder = null
        (player.shuffleOrder as? QueueShuffleOrder)?.withPlayOrder(saved)?.let(player::setShuffleOrder)
    }

    private fun updateVolume(change: VolumeControl.() -> VolumeControl) {
        volume = volume.change()
        player.volume = volume.volume
    }

    /** Counts the play of [counted] if enough of it was heard. Videos don't count, so they don't affect top artists. */
    private fun countPlay() {
        val played = playTime.takePlayedMs()
        val item = counted ?: return
        if (!item.isVideo && countsAsPlay(played, countedDurationMs)) container.userData.update { recordPlay(item.id) }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = lifecycleScope.launch {
            var seconds = 0
            while (isActive) {
                delay(TICK_SECONDS * 1_000L)
                seconds += TICK_SECONDS
                savePosition()
                if (seconds % SAVE_SESSION_SECONDS == 0) saveSession()
            }
        }
    }

    /** Remembers how far a video got, whether it is on screen, in picture-in-picture or only heard. */
    private fun savePosition() {
        val item = player.currentMediaItem?.toStoredItem()?.takeIf { it.isVideo } ?: return
        val position = player.currentPosition
        val duration = player.duration.coerceAtLeast(0)
        container.userData.update { saveVideoPosition(item.id, position, duration) }
    }

    private fun saveSession() {
        val context = player.playlistMetadata.toPlayContext()
        val shuffle = player.shuffleModeEnabled
        container.session.save(
            StoredSession(
                items = storedQueue, index = player.currentMediaItemIndex, positionMs = player.currentPosition.coerceAtLeast(0),
                contextLabel = context.label, contextTitle = context.title, contextId = context.id,
                shuffle = shuffle, repeat = player.repeatMode.toRepeatMode(),
                shuffleOrder = if (shuffle) (player.shuffleOrder as? QueueShuffleOrder)?.playOrder.orEmpty() else emptyList(),
                mediaVersion = container.library.files.value?.version.orEmpty(),
            ),
        )
    }

    private fun setSleepTimer(option: SleepOption) {
        sleepTimer?.cancel()
        sleepOption = option
        sleepEndsAtMs = sleepEndsAt(System.currentTimeMillis(), option)
        player.pauseAtEndOfMediaItems = option == SleepOption.EndOfTrack
        sleepTimer = (option as? SleepOption.Minutes)?.let {
            lifecycleScope.launch {
                delay(it.value * 60_000L)
                player.pause()
                setSleepTimer(SleepOption.Off)
            }
        }
        session.setSessionExtras(sessionExtras())
    }

    private fun sessionExtras() = Bundle().apply {
        putInt(OffstreamCommands.AUDIO_SESSION_ID, player.audioSessionId)
        putInt(OffstreamCommands.SLEEP_MINUTES, sleepOption.toMinutes())
        sleepEndsAtMs?.let { putLong(OffstreamCommands.SLEEP_ENDS_AT, it) }
    }

    /** Lets the system's equalizer find the player. */
    private fun sendAudioSession(action: String) = sendBroadcast(
        Intent(action)
            .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
            .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC),
    )

    private companion object {
        const val TICK_SECONDS = 5
        const val SHORT_JUMP_MS = 20L

        /** How many songs the player may have loaded after the current one. It loads less than a minute of sound. */
        const val LOADED_AHEAD = 5
        const val SAVE_SESSION_SECONDS = 30
    }
}
