package com.example.musify

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.example.musify.data.MusicRepository
import com.example.musify.data.SampleMusicRepository
import com.example.musify.data.model.Track
import com.example.musify.navigation.Navigator
import com.example.musify.navigation.Route
import com.example.musify.navigation.Tab
import com.example.musify.player.PlayerViewModel
import com.example.musify.ui.components.MiniPlayer
import com.example.musify.ui.components.MusifyBottomBar
import com.example.musify.ui.screens.artist.ArtistScreen
import com.example.musify.ui.screens.collection.CollectionScreen
import com.example.musify.ui.screens.home.HomeScreen
import com.example.musify.ui.screens.library.LibraryScreen
import com.example.musify.ui.screens.player.LyricsScreen
import com.example.musify.ui.screens.player.NowPlayingScreen
import com.example.musify.ui.screens.player.PlayerActions
import com.example.musify.ui.screens.player.QueueScreen
import com.example.musify.ui.screens.profile.ProfileScreen
import com.example.musify.ui.screens.search.SearchResultsScreen
import com.example.musify.ui.screens.search.SearchScreen
import com.example.musify.ui.screens.video.VideoScreen
import com.example.musify.ui.screens.welcome.WelcomeScreen
import com.example.musify.ui.theme.MusifyColors

/**
 * The app shell: Welcome until signed in, then one Navigation 3 back stack per tab, with the mini player and
 * bottom bar over every screen except the full-screen player routes.
 */
@Composable
fun MusifyApp(
    repository: MusicRepository = remember { SampleMusicRepository() },
    navigator: Navigator = remember { Navigator() },
    playerViewModel: PlayerViewModel = viewModel(),
) {
    val player by playerViewModel.state.collectAsStateWithLifecycle()

    if (!navigator.signedIn) {
        WelcomeScreen(onSignUp = navigator::signIn, onContinueWithPhone = navigator::signIn, onLogIn = navigator::signIn)
        return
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
    fun play(tracks: List<Track>, start: Int, label: String, title: String, shuffle: Boolean = false) =
        playerViewModel.play(tracks, start, label, title, shuffle)
    val openCollection: (String) -> Unit = { navigator.push(Route.Collection(it)) }
    val openArtist: (String) -> Unit = { navigator.push(Route.Artist(it)) }
    val openProfile = { navigator.push(Route.Profile) }

    // At a tab's root, back returns to Home before leaving the app.
    BackHandler(enabled = navigator.backStack.size == 1 && navigator.tab != Tab.Home) { navigator.pop() }

    Box(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        NavDisplay(
            backStack = navigator.backStack,
            onBack = { navigator.pop() },
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                if (targetState.entries.last().contentKey.toString().isPlayerKey()) {
                    slideInVertically(tween(300)) { it } togetherWith fadeOut(tween(300))
                } else {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                }
            },
            popTransitionSpec = {
                if (initialState.entries.last().contentKey.toString().isPlayerKey()) {
                    fadeIn(tween(250)) togetherWith slideOutVertically(tween(250)) { it }
                } else {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                }
            },
            entryProvider = entryProvider {
                entry<Route.Home> {
                    HomeScreen(
                        repository, openCollection, openArtist, openProfile,
                        onOpenLibrary = { navigator.select(Tab.Library) },
                        onOpenVideos = { navigator.push(Route.Video) },
                    )
                }
                entry<Route.Search> {
                    SearchScreen(
                        repository,
                        onOpenSearch = { navigator.push(Route.SearchResults(it)) },
                        onOpenCategory = { i ->
                            val pool = repository.madeForYou + repository.jumpBackIn + repository.quickPicks
                            openCollection(pool[i % pool.size].id)
                        },
                        onOpenProfile = openProfile,
                    )
                }
                entry<Route.SearchResults> { key ->
                    SearchResultsScreen(
                        repository, player, key.initialQuery,
                        onBack = { navigator.pop() },
                        onPlayTracks = { tracks, i -> play(tracks, i, "Playing from search", "“${tracks[i].title}”") },
                        onOpenArtist = openArtist,
                        onOpenCollection = openCollection,
                        onPlayArtist = { a -> play(repository.popularTracks(a.id), 0, "Playing from artist", a.name) },
                    )
                }
                entry<Route.Library> {
                    LibraryScreen(
                        repository,
                        currentCollectionId = repository.library.firstOrNull { it.title == player.contextTitle }?.id,
                        onOpenCollection = openCollection,
                        onOpenArtist = openArtist,
                        onOpenProfile = openProfile,
                        onSearch = { navigator.push(Route.SearchResults()) },
                    )
                }
                entry<Route.Collection> { key ->
                    val collection = repository.collection(key.id)
                    if (collection == null) {
                        LaunchedEffect(key) { navigator.pop() }
                    } else {
                        CollectionScreen(
                            collection, repository, player,
                            onBack = { navigator.pop() },
                            onPlay = { tracks, i, shuffle -> play(tracks, i, "Playing from ${collection.type.label.lowercase()}", collection.title, shuffle) },
                            onTogglePlay = playerViewModel::togglePlay,
                            onOpenArtist = openArtist,
                        )
                    }
                }
                entry<Route.Artist> { key ->
                    val artist = repository.artist(key.id)
                    if (artist == null) {
                        LaunchedEffect(key) { navigator.pop() }
                    } else {
                        ArtistScreen(
                            artist, repository, player,
                            onBack = { navigator.pop() },
                            onPlay = { tracks, i, shuffle -> play(tracks, i, "Playing from artist", artist.name, shuffle) },
                            onTogglePlay = playerViewModel::togglePlay,
                            onOpenCollection = openCollection,
                        )
                    }
                }
                entry<Route.Profile> {
                    ProfileScreen(onBack = { navigator.pop() }, onLogOut = navigator::signOut)
                }
                entry<Route.NowPlaying> {
                    NowPlayingScreen(
                        player, repository.lyrics(player.current?.id.orEmpty()), actions,
                        onClose = { navigator.pop() },
                        onOpenArtist = { id -> navigator.pop(); openArtist(id) },
                        onOpenQueue = { navigator.push(Route.Queue) },
                        onOpenLyrics = { navigator.push(Route.Lyrics) },
                    )
                }
                entry<Route.Queue> {
                    QueueScreen(player, actions, onClose = { navigator.pop() }, onSkipTo = playerViewModel::skipTo, onClear = playerViewModel::clearUpNext)
                }
                entry<Route.Lyrics> {
                    LyricsScreen(player, repository.lyrics(player.current?.id.orEmpty()), actions, onClose = { navigator.pop() })
                }
                entry<Route.Video> {
                    VideoScreen(
                        repository.videos,
                        onBack = { navigator.pop() },
                        onStart = { if (playerViewModel.state.value.isPlaying) playerViewModel.togglePlay() },
                    )
                }
            },
        )

        val showShell = !navigator.top.isFullScreen
        AnimatedVisibility(
            visible = showShell,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut(tween(120)),
        ) {
            Column {
                val current = player.current
                if (current != null) {
                    MiniPlayer(
                        track = current,
                        isPlaying = player.isPlaying,
                        progress = player.progress,
                        onClick = { navigator.push(Route.NowPlaying) },
                        onTogglePlay = playerViewModel::togglePlay,
                        onDevices = {},
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
                MusifyBottomBar(selected = navigator.tab, onSelect = navigator::select)
            }
        }
    }
}

private fun String.isPlayerKey() = this == Route.NowPlaying.toString() || this == Route.Queue.toString() ||
    this == Route.Lyrics.toString() || this == Route.Video.toString()
