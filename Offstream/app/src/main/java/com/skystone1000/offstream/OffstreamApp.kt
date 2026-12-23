package com.skystone1000.offstream

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.skystone1000.offstream.data.MusicRepository
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.Video
import com.skystone1000.offstream.data.model.asTrack
import com.skystone1000.offstream.media.LocalMediaLibrary
import com.skystone1000.offstream.media.MediaAccess
import com.skystone1000.offstream.media.OpenRequest
import com.skystone1000.offstream.media.canReadAudio
import com.skystone1000.offstream.media.libraryIdOf
import com.skystone1000.offstream.media.mediaAccess
import com.skystone1000.offstream.media.rememberGrantedMedia
import com.skystone1000.offstream.media.rememberLyrics
import com.skystone1000.offstream.media.rememberMediaRequest
import com.skystone1000.offstream.media.tags.SongEditing
import com.skystone1000.offstream.media.toTrack
import com.skystone1000.offstream.media.withDetails
import com.skystone1000.offstream.navigation.Navigator
import com.skystone1000.offstream.navigation.NavigatorSaver
import com.skystone1000.offstream.navigation.Route
import com.skystone1000.offstream.navigation.Tab
import com.skystone1000.offstream.navigation.playerRouteFor
import com.skystone1000.offstream.player.PlayerViewModel
import com.skystone1000.offstream.settings.Settings
import com.skystone1000.offstream.ui.components.MiniPlayer
import com.skystone1000.offstream.ui.components.OffstreamLogo
import com.skystone1000.offstream.ui.components.ShellLayout
import com.skystone1000.offstream.ui.components.ShellPage
import com.skystone1000.offstream.ui.pip.LocalPipHost
import com.skystone1000.offstream.ui.pip.rememberIsInPipMode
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
import com.skystone1000.offstream.ui.screens.video.VideoPlayerScreen
import com.skystone1000.offstream.ui.screens.video.rememberSubtitlePicker
import com.skystone1000.offstream.ui.screens.videos.VideosScreen
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.Radii
import com.skystone1000.offstream.userdata.UserData
import com.skystone1000.offstream.userdata.UserDataRepository
import com.skystone1000.offstream.userdata.movePlaylistItem
import com.skystone1000.offstream.userdata.startPosition
import com.skystone1000.offstream.userdata.toggleSaved
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The app: onboarding until Offstream may read the phone's media, then the library.
 *
 * @param opened a file another app wants to play. It plays without any permission, so it goes before onboarding.
 * @param onOpenedClosed the player with that file was closed.
 */
@Composable
fun OffstreamApp(container: AppContainer, opened: OpenRequest? = null, onOpenedClosed: () -> Unit = {}) {
    val settings = container.settings.settings.collectAsStateWithLifecycle().value ?: return Splash()
    val scope = rememberCoroutineScope()
    val granted by rememberGrantedMedia()
    val access = mediaAccess(Build.VERSION.SDK_INT, granted)
    val askedBefore = container.device.askedForMedia.collectAsStateWithLifecycle().value ?: return Splash()
    val request = rememberMediaRequest(askedBefore) { scope.launch { container.device.setAskedForMedia() } }

    // Scan at the start, and again whenever the user grants more.
    LaunchedEffect(granted, opened != null) { if (access != MediaAccess.None || opened != null) container.library.start() }

    // Picking other videos in Android's dialog or settings changes no permission, so nothing else would tell.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (access == MediaAccess.PartialVideo) container.library.rescan() }

    if (access == MediaAccess.None && opened == null) {
        OnboardingScreen(request.action, onAllow = request.ask, onOpenSettings = request.openSettings)
        return
    }
    val repository = container.repository.collectAsStateWithLifecycle().value ?: return Splash()
    val user = container.userData.data.collectAsStateWithLifecycle().value ?: return Splash()
    OffstreamShell(
        repository = repository,
        library = container.library,
        editing = container.editing,
        backups = container.backups,
        playlistFiles = container.playlistFiles,
        user = user,
        userData = container.userData,
        settings = settings,
        updateSettings = { change -> scope.launch { container.settings.update(change) } },
        access = access,
        canReadAudio = canReadAudio(Build.VERSION.SDK_INT, granted),
        onManageAccess = request::run,
        opened = opened,
        onOpenedClosed = onOpenedClosed,
    )
}

/** Shown for the moment it takes to read the settings and make the first scan. */
@Composable
private fun Splash() = Box(Modifier.fillMaxSize().background(OffstreamColors.Background), contentAlignment = Alignment.Center) {
    OffstreamLogo(size = 72.dp)
}

/**
 * The app shell: one Navigation 3 back stack per tab, with the mini player and bottom bar over every screen
 * except the full-screen player routes.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun OffstreamShell(
    repository: MusicRepository,
    library: LocalMediaLibrary,
    editing: SongEditing,
    backups: Backups,
    playlistFiles: PlaylistFiles,
    user: UserData,
    userData: UserDataRepository,
    settings: Settings,
    updateSettings: ((Settings) -> Settings) -> Unit,
    access: MediaAccess,
    canReadAudio: Boolean,
    onManageAccess: () -> Unit,
    opened: OpenRequest?,
    onOpenedClosed: () -> Unit,
    navigator: Navigator = rememberSaveable(saver = NavigatorSaver) { Navigator() },
    playerViewModel: PlayerViewModel = viewModel(),
) {
    val player by playerViewModel.state.collectAsStateWithLifecycle()
    val controller by playerViewModel.player.collectAsStateWithLifecycle()
    // Passed on as a function, so that only what shows the position is drawn again when it changes.
    val position = playerViewModel.positionMs.collectAsStateWithLifecycle()
    val positionMs = remember(position) { { position.value } }
    val inPip = rememberIsInPipMode()
    var sheet by rememberSaveable(stateSaver = AppSheetSaver) { mutableStateOf<AppSheet?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { text ->
        snackbar.currentSnackbarData?.dismiss()
        scope.launch { snackbar.showSnackbar(text) }
    }
    LaunchedEffect(editing) { editing.messages.collect(showMessage) }
    LaunchedEffect(backups) { backups.messages.collect(showMessage) }
    LaunchedEffect(playlistFiles) { playlistFiles.messages.collect(showMessage) }
    LaunchedEffect(player.lastError) {
        player.lastError?.let {
            playerViewModel.consumeError()
            showMessage(it)
        }
    }

    val actions = remember(playerViewModel) {
        PlayerActions(
            togglePlay = playerViewModel::togglePlay,
            next = playerViewModel::next,
            previous = playerViewModel::previous,
            seekTo = playerViewModel::seekTo,
            toggleShuffle = playerViewModel::toggleShuffle,
            cycleRepeat = playerViewModel::cycleRepeat,
            toggleLike = { playerViewModel.state.value.current?.let(playerViewModel::toggleLike) },
        )
    }
    fun play(tracks: List<Track>, start: Int, label: String, title: String, id: String? = null, shuffle: Boolean? = null) =
        playerViewModel.play(tracks, start, label, title, shuffle, id) { user.startPosition(it.id, settings.resumeVideos) }
    val openCollection: (String) -> Unit = { navigator.push(Route.Collection(it)) }
    val openArtist: (String) -> Unit = { navigator.push(Route.Artist(it)) }
    val trackOptions: (Track) -> Unit = { sheet = AppSheet.TrackOptions(it) }
    // The page of an album or artist that is gone. If it only has a new name, its new page opens instead.
    fun closeOr(new: Route?) { if (new != null) navigator.replace(new) else navigator.pop() }
    val openSettings = { navigator.push(Route.Settings) }
    val openVideos = { navigator.select(Tab.Videos) }
    val videoOptions: (Video) -> Unit = { sheet = AppSheet.TrackOptions(it.asTrack()) }
    val resumePosition: (Video) -> Long = { user.startPosition(it.id, settings.resumeVideos) }
    val playVideo: (Video) -> Unit = {
        playerViewModel.playVideo(it, resumePosition(it))
        navigator.push(Route.VideoPlayer)
    }

    val deviceActions = rememberDeviceActions(
        onDeleted = { id, title ->
            playerViewModel.forget(id)
            library.rescan()
            showMessage("Deleted “$title”")
        },
        onMessage = showMessage,
    )
    // Not in the video screen: it isn't there any more if Android had to end the activity behind the file picker.
    val pickSubtitle = rememberSubtitlePicker(controller, playerViewModel::addSubtitle, showMessage)

    val backupActions = rememberBackupActions(backups, showMessage)
    val playlistFileActions = rememberPlaylistFileActions(playlistFiles, showMessage)

    val resolver = LocalContext.current.contentResolver
    LaunchedEffect(opened) {
        if (opened == null) return@LaunchedEffect
        // A file that is in the library anyway plays as that song or video, with everything that goes with it.
        val track = libraryIdOf(opened.media.uri)?.let(repository::track) ?: opened.media.withDetails(resolver).toTrack()
        while (navigator.top.isFullScreen) navigator.pop()
        playerViewModel.playExternal(track, user.startPosition(track.id, settings.resumeVideos))
        navigator.push(if (track.isVideo) Route.VideoPlayer else Route.NowPlaying)
        snapshotFlow { navigator.top.isFullScreen }.first { !it }
        onOpenedClosed()
    }

    // The queue moves between songs and videos, and the open player screen goes along.
    LaunchedEffect(player.current?.id, navigator.top, inPip) {
        delay(PLAYER_SETTLE_MS) // Tapping a video opens its screen a moment before the player reports it.
        playerRouteFor(navigator.top, player.current, inPip)?.let(navigator::replace)
    }
    LaunchedEffect(inPip) { if (inPip) sheet = null }

    // The player only knows what a media item holds; the library also knows the song's lyrics file.
    val currentInLibrary = player.current?.let { repository.track(it.id) }

    // Mute is for the video being watched. It lasts while its queue is open, but not into a song.
    val watching = Route.VideoPlayer in navigator.backStack && player.current?.isVideo != false
    LaunchedEffect(watching) { if (!watching) playerViewModel.setMuted(false) }

    // At a tab's root, back returns to Home before leaving the app.
    BackHandler(enabled = navigator.backStack.size == 1 && navigator.tab != Tab.Home) { navigator.pop() }

    val backProgress = rememberBackProgress()
    SharedTransitionLayout(Modifier.fillMaxSize().background(OffstreamColors.Background)) {
        ShellLayout(
            selected = navigator.tab,
            onSelect = navigator::select,
            showBars = !navigator.top.isFullScreen,
            revealed = { if (navigator.top == Route.NowPlaying && navigator.backStack.getOrNull(navigator.backStack.size - 2)?.isFullScreen == false) backProgress() else null },
            miniPlayer = { modifier ->
                val current = player.current
                if (current != null) {
                    MiniPlayer(
                        track = current,
                        isPlaying = player.isPlaying,
                        progress = { if (player.durationMs > 0) (position.value.toFloat() / player.durationMs).coerceIn(0f, 1f) else 0f },
                        onClick = { navigator.push(if (current.isVideo) Route.VideoPlayer else Route.NowPlaying) },
                        onTogglePlay = playerViewModel::togglePlay,
                        // Only a song grows into its player. A video has another shape, and its player slides up.
                        modifier = if (current.isVideo) modifier else modifier.then(playerBounds(this)),
                        coverModifier = if (current.isVideo) Modifier else playerCover(this),
                    )
                }
            },
            snackbar = {
                SnackbarHost(snackbar) { Snackbar(it, shape = Radii.tile, containerColor = OffstreamColors.SurfaceInput, contentColor = OffstreamColors.Text) }
            },
        ) {
            NavDisplay(
                backStack = navigator.backStack,
                onBack = { navigator.pop() },
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val from = initialState.topKey()
                    val to = targetState.topKey()
                    when {
                        // It grows out of the mini player by itself (playerBounds), above the page. This fade only shows without one.
                        to == Route.NowPlaying.toString() && !from.isPlayerKey() -> fadeIn(tween(PLAYER_GROWS_MS)) togetherWith fadeOut(tween(PLAYER_GROWS_MS))
                        to.isPlayerKey() -> slideInVertically(tween(300)) { it } togetherWith fadeOut(tween(300))
                        else -> fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                    }
                },
                popTransitionSpec = {
                    val from = initialState.topKey()
                    val to = targetState.topKey()
                    when {
                        from == Route.NowPlaying.toString() && !to.isPlayerKey() -> fadeIn(tween(250)) togetherWith fadeOut(tween(250)) + ExitTransition.KeepUntilTransitionsFinished
                        from.isPlayerKey() -> fadeIn(tween(250)) togetherWith slideOutVertically(tween(250)) { it }
                        else -> fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                    }
                },
                entryProvider = entryProvider {
                    page<Route.Home> {
                        HomeScreen(
                            repository, videoPositions = user.videoPositions, canReadAudio = canReadAudio,
                            onOpenCollection = openCollection, onOpenArtist = openArtist, onOpenSettings = openSettings,
                            onOpenLibrary = { navigator.select(Tab.Library) },
                            onOpenVideos = openVideos,
                            onPlayVideo = playVideo, onVideoOptions = videoOptions, onRescan = library::rescan, onManageAccess = onManageAccess,
                        )
                    }
                    page<Route.Search> {
                        SearchScreen(
                            onOpenSearch = { navigator.push(Route.SearchResults()) },
                            onBrowse = { navigator.push(Route.Browse(it)) },
                            onOpenVideos = openVideos,
                            onOpenSettings = openSettings,
                        )
                    }
                    page<Route.Browse> { key ->
                        BrowseScreen(
                            key.kind, repository, player,
                            onBack = { navigator.pop() },
                            onPlayTracks = { tracks, i -> play(tracks, i, "Playing from your phone", "Songs") },
                            onOpenCollection = openCollection, onOpenArtist = openArtist, onTrackOptions = trackOptions,
                        )
                    }
                    page<Route.SearchResults> { key ->
                        SearchResultsScreen(
                            repository, player, key.initialQuery,
                            onBack = { navigator.pop() },
                            onPlayTracks = { tracks, i -> play(tracks, i, "Playing from search", "“${tracks[i].title}”") },
                            onOpenArtist = openArtist,
                            onOpenCollection = openCollection,
                            onPlayArtist = { a -> play(repository.tracksByArtist(a.id), 0, "Playing from artist", a.name, a.id) },
                            onPlayVideo = playVideo,
                            onTrackOptions = trackOptions,
                        )
                    }
                    page<Route.Videos> {
                        VideosScreen(repository.videos, user.videoPositions, access, playVideo, onManageAccess, videoOptions, openSettings)
                    }
                    page<Route.Library> {
                        LibraryScreen(
                            repository,
                            currentCollectionId = player.contextId,
                            isPlaying = player.isPlaying,
                            onOpenCollection = openCollection,
                            onOpenArtist = openArtist,
                            onOpenSettings = openSettings,
                            onSearch = { navigator.push(Route.SearchResults()) },
                            onCreatePlaylist = { sheet = AppSheet.NewPlaylist() },
                        )
                    }
                    page<Route.Collection> { key ->
                        val collection = repository.collection(key.id)
                        if (collection == null) {
                            LaunchedEffect(key) { closeOr(editing.moves.value[key.id]?.let(Route::Collection)) }
                        } else {
                            CollectionScreen(
                                collection, repository, player,
                                onBack = { navigator.pop() },
                                onPlay = { tracks, i, shuffle -> play(tracks, i, "Playing from ${collection.type.label.lowercase()}", collection.title, collection.id, shuffle) },
                                onTogglePlay = playerViewModel::togglePlay,
                                onToggleShuffle = playerViewModel::toggleShuffle,
                                onOpenArtist = openArtist,
                                saved = collection.id in user.savedIds,
                                onToggleSaved = { userData.update { toggleSaved(collection.id) } },
                                onOptions = { sheet = AppSheet.CollectionOptions(collection) },
                                onTrackOptions = { sheet = AppSheet.TrackOptions(it, collection.id.takeIf { collection.isUserPlaylist }) },
                                onMoveTrack = if (!collection.isUserPlaylist) null else {
                                    { track, target -> userData.update { movePlaylistItem(collection.id, track.id, target.id) } }
                                },
                            )
                        }
                    }
                    page<Route.Artist> { key ->
                        val artist = repository.artist(key.id)
                        if (artist == null) {
                            LaunchedEffect(key) { closeOr(editing.moves.value[key.id]?.let(Route::Artist)) }
                        } else {
                            ArtistScreen(
                                artist, repository, player,
                                onBack = { navigator.pop() },
                                onPlay = { tracks, i, shuffle -> play(tracks, i, "Playing from artist", artist.name, artist.id, shuffle) },
                                onTogglePlay = playerViewModel::togglePlay,
                                onToggleShuffle = playerViewModel::toggleShuffle,
                                onOpenCollection = openCollection,
                                following = artist.id in user.savedIds,
                                onToggleFollow = { userData.update { toggleSaved(artist.id) } },
                                onOptions = { sheet = AppSheet.ArtistOptions(artist) },
                                onTrackOptions = trackOptions,
                            )
                        }
                    }
                    page<Route.Settings> {
                        val index by library.index.collectAsStateWithLifecycle()
                        val rows by library.allFolders.collectAsStateWithLifecycle()
                        val scanning by library.scanning.collectAsStateWithLifecycle()
                        SettingsScreen(
                            settings,
                            LibrarySummary(index?.tracks?.size ?: 0, index?.videos?.size ?: 0, rows, scanning),
                            BuildConfig.VERSION_NAME, LocalPipHost.current?.supported == true, updateSettings,
                            onRescan = library::rescan,
                            onOpenFolders = { navigator.push(Route.FolderSettings) },
                            onOpenEqualizer = rememberEqualizer(player.audioSessionId),
                            onBackUp = backupActions.save,
                            onRestore = backupActions.restore,
                            onImportPlaylists = { sheet = AppSheet.ImportPlaylists },
                            onOpenPrivacyPolicy = { deviceActions.openPage(PRIVACY_POLICY_URL) },
                            onBack = { navigator.pop() },
                        )
                    }
                    page<Route.FolderSettings> {
                        val folders by library.allFolders.collectAsStateWithLifecycle()
                        FoldersScreen(settings, folders, updateSettings, onBack = { navigator.pop() })
                    }
                    entry<Route.NowPlaying> {
                        NowPlayingScreen(
                            player, positionMs, rememberLyrics(currentInLibrary).lyrics, actions,
                            onClose = { navigator.pop() },
                            onOpenArtist = { id -> navigator.pop(); openArtist(id) },
                            onOpenQueue = { navigator.push(Route.Queue) },
                            onOpenLyrics = { navigator.push(Route.Lyrics) },
                            onMore = { sheet = AppSheet.Player },
                            modifier = playerBounds(LocalNavAnimatedContentScope.current),
                            coverModifier = playerCover(LocalNavAnimatedContentScope.current),
                        )
                    }
                    entry<Route.Queue> {
                        QueueScreen(
                            player, actions,
                            onClose = { navigator.pop() },
                            onSkipTo = playerViewModel::skipToIndex,
                            onRemove = playerViewModel::removeFromQueue,
                            onMove = playerViewModel::moveInQueue,
                            onSaveAsPlaylist = { sheet = AppSheet.NewPlaylist(player.queue.filter { repository.track(it.id) != null }) },
                            onClear = playerViewModel::clearUpNext,
                        )
                    }
                    entry<Route.Lyrics> {
                        val (lyrics, loading) = rememberLyrics(currentInLibrary)
                        LyricsScreen(
                            player, positionMs, lyrics, actions, loading,
                            onClose = { navigator.pop() },
                            onShare = { if (currentInLibrary != null && lyrics != null) sheet = AppSheet.ShareLyrics(currentInLibrary, lyrics, position.value) },
                        )
                    }
                    entry<Route.VideoPlayer> {
                        val current = player.current
                        val video = current?.let { repository.video(it.id) }
                        VideoPlayerScreen(
                            controller, player, positionMs, video,
                            moreFromFolder = remember(repository.videos, video) { repository.videos.filter { it.folder == video?.folder && it.id != video.id } },
                            settings = settings,
                            actions = actions,
                            onBack = { navigator.pop() },
                            onPlayVideo = playVideo,
                            onOpenQueue = { navigator.push(Route.Queue) },
                            onSkipTo = playerViewModel::skipToIndex,
                            onSpeed = playerViewModel::setSpeed,
                            onMuted = playerViewModel::setMuted,
                            onAddToPlaylist = { sheet = AppSheet.AddToPlaylist(listOf(it)) },
                            onVideoOptions = videoOptions,
                            onAddSubtitle = pickSubtitle,
                            onRemoveSubtitle = playerViewModel::removeSubtitle,
                            onShare = current?.let(deviceActions.share),
                        )
                    }
                },
            )
        }
    }

    OffstreamSheets(sheet, { sheet = it }, repository, player, playerViewModel, userData, navigator, deviceActions, editing, playlistFiles, playlistFileActions, resumePosition, showMessage)
    RestoreQuestion(backups)
    RestoreEdits(editing, editing.damaged.collectAsStateWithLifecycle().value)
}

/** A screen between the bars, unlike the players, which cover them. */
private inline fun <reified K : Route> EntryProviderScope<Route>.page(noinline content: @Composable (K) -> Unit) =
    entry<K> { key -> ShellPage { content(key) } }

private const val PLAYER_SETTLE_MS = 100L

/** How far the back gesture under the finger has come, from 0 to 1, or null without one. */
@Composable
private fun rememberBackProgress(): () -> Float? {
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher ?: return { null }
    val state = dispatcher.transitionState.collectAsStateWithLifecycle()
    return remember(state) { { (state.value as? NavigationEventTransitionState.InProgress)?.latestEvent?.progress } }
}

private const val PLAYER_GROWS_MS = 300

/**
 * The mini player and Now Playing are the same surface: opening one out of the other moves and resizes it.
 * It keeps the default spring: with a `tween` the bounds jump to the end when closing.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.playerBounds(scope: AnimatedVisibilityScope): Modifier = Modifier.sharedBounds(
    rememberSharedContentState("player"), scope, enter = fadeIn(tween(PLAYER_GROWS_MS)), exit = fadeOut(tween(PLAYER_GROWS_MS)),
    resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
)

/** The cover in them, which stays visible on its way. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.playerCover(scope: AnimatedVisibilityScope): Modifier =
    Modifier.sharedElement(rememberSharedContentState("cover"), scope)

private fun Scene<Route>.topKey() = entries.last().contentKey.toString()

private fun String.isPlayerKey() = this == Route.NowPlaying.toString() || this == Route.Queue.toString() ||
    this == Route.Lyrics.toString() || this == Route.VideoPlayer.toString()
