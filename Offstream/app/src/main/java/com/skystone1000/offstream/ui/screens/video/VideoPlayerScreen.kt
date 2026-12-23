package com.skystone1000.offstream.ui.screens.video

import android.content.pm.ActivityInfo
import android.graphics.Rect
import android.view.OrientationEventListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.Video
import com.skystone1000.offstream.data.model.folderName
import com.skystone1000.offstream.data.model.formatFileSize
import com.skystone1000.offstream.media.rememberBackdrop
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.player.QueuedTrack
import com.skystone1000.offstream.settings.BackgroundVideoMode
import com.skystone1000.offstream.settings.Settings
import com.skystone1000.offstream.ui.components.OffstreamIconButton
import com.skystone1000.offstream.ui.components.SectionHeader
import com.skystone1000.offstream.ui.components.TrackRow
import com.skystone1000.offstream.ui.components.VideoRow
import com.skystone1000.offstream.ui.layout.LOW_WINDOW_DP
import com.skystone1000.offstream.ui.layout.isSideBySide
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.pip.LocalPipHost
import com.skystone1000.offstream.ui.pip.pipAspect
import com.skystone1000.offstream.ui.pip.rememberIsInPipMode
import com.skystone1000.offstream.ui.screens.player.PlayerActions
import com.skystone1000.offstream.ui.screens.player.PlayerTopBar
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.Radii
import com.skystone1000.offstream.ui.theme.Spacing
import com.skystone1000.offstream.ui.theme.shade

/**
 * 11 Video: the video that is current in the shared queue, with its own controls and gestures, what comes next,
 * and more from its folder. In picture-in-picture only the picture is left.
 *
 * @param video the current item in the library, or null when it was opened from another app or is a song.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    player: Player?,
    state: PlayerState,
    positionMs: () -> Long,
    video: Video?,
    moreFromFolder: List<Video>,
    settings: Settings,
    actions: PlayerActions,
    onBack: () -> Unit,
    onPlayVideo: (Video) -> Unit,
    onOpenQueue: () -> Unit,
    onSkipTo: (mediaIndex: Int) -> Unit,
    onSpeed: (Float) -> Unit,
    onMuted: (Boolean) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onVideoOptions: (Video) -> Unit,
    onAddSubtitle: (Video) -> Unit,
    onRemoveSubtitle: (videoId: String, uri: String) -> Unit,
    onShare: (() -> Unit)? = null,
) {
    val track = state.current
    val inPip = rememberIsInPipMode()
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    // Full screen was left while the phone was still sideways: stay upright until the phone is, too.
    var stayUpright by remember { mutableStateOf(false) }
    if (stayUpright) WhenHeldUpright { stayUpright = false }
    val playback = rememberVideoPlayback(player, state.isPlaying, settings.backgroundVideo)

    // A file from another app can't be opened again later, so it can't keep any either.
    val subtitles = video?.let { v -> SubtitleActions(v.subtitles.filter { it.picked }, add = { onAddSubtitle(v) }, remove = { uri -> onRemoveSubtitle(v.id, uri) }) }

    val leave = {
        if (state.isPlaying && pausesOnBack(settings.backgroundVideo)) actions.togglePlay()
        onBack()
    }
    BackHandler { if (fullscreen) fullscreen = false else leave() }

    BoxWithConstraints(Modifier.fillMaxSize().background(OffstreamColors.Background)) {
        val low = maxHeight.value < LOW_WINDOW_DP
        val sideways = maxWidth > maxHeight && low
        val sideBySide = isSideBySide(maxWidth.value, maxHeight.value) && !low
        val full = fullscreen || sideways
        FullscreenEffect(full && !inPip, orientation = when {
            fullscreen -> if (playback.isTall) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            stayUpright -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> null
        })
        if (!full && !inPip) {
            val backdrop = rememberBackdrop(track?.artworkUri, track?.color ?: OffstreamColors.Surface)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to backdrop.shade(0.22f), 0.7f to OffstreamColors.Background)))
        }
        Column(if (full || inPip) Modifier.fillMaxSize() else Modifier.fillMaxSize().sideInsets()) {
            if (!full && !inPip) {
                PlayerTopBar(state.contextLabel, state.contextTitle, "Close video", leave, Modifier.statusBarsPadding()) {
                    OffstreamIconButton(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", onOpenQueue, tint = OffstreamColors.Text)
                }
            }
            // One layout for every shape, so the video view stays the same one and doesn't go black in between.
            PictureAndDetails(filled = full || inPip, sideBySide, Modifier.weight(1f)) {
                VideoArea(
                    player, state, positionMs, playback, actions, controls = !inPip, fullscreen = full, title = track?.title.orEmpty(), onSpeed, onMuted,
                    onToggleFullscreen = {
                        stayUpright = full && sideways && !playback.isTall
                        fullscreen = !full
                    },
                    onBack = { if (fullscreen) fullscreen = false else leave() },
                    subtitles,
                )
                if (!full && !inPip && track != null) {
                    Details(track, video, state.isLiked(track), actions.toggleLike, state.upNext.firstOrNull(), moreFromFolder, onSkipTo, onPlayVideo, onAddToPlaylist, onVideoOptions, onShare)
                }
            }
        }
    }
}

/** The picture [filled], or above its details, or at 62% of the width [sideBySide] with them. */
@Composable
private fun PictureAndDetails(filled: Boolean, sideBySide: Boolean, modifier: Modifier, content: @Composable () -> Unit) = Layout(content, modifier.fillMaxSize()) { parts, window ->
    val width = window.maxWidth
    val height = window.maxHeight
    val pictureWidth = if (sideBySide && !filled) (width * 0.62f).toInt() else width
    val pictureHeight = if (filled) height else (pictureWidth * 9 / 16).coerceAtMost(height)
    val picture = parts.first().measure(Constraints.fixed(pictureWidth, pictureHeight))
    val details = parts.getOrNull(1)?.measure(
        if (sideBySide) Constraints.fixed(width - pictureWidth, height) else Constraints.fixed(width, height - pictureHeight),
    )
    layout(width, height) {
        picture.placeRelative(0, if (sideBySide) (height - pictureHeight) / 2 else 0)
        details?.placeRelative(if (sideBySide) pictureWidth else 0, if (sideBySide) 0 else pictureHeight)
    }
}

@Composable
private fun Details(
    track: Track, video: Video?, liked: Boolean, onToggleLike: () -> Unit, next: QueuedTrack?, moreFromFolder: List<Video>,
    onSkipTo: (Int) -> Unit, onPlayVideo: (Video) -> Unit, onAddToPlaylist: (Track) -> Unit, onVideoOptions: (Video) -> Unit, onShare: (() -> Unit)?,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = Spacing.screen)) {
    item {
        Column(Modifier.padding(start = Spacing.screen, end = Spacing.screen, bottom = 12.dp)) {
            Text(track.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            val facts = if (video == null) listOf(track.artistNames) else {
                listOfNotNull(folderName(video.folder), "${video.width} × ${video.height}".takeIf { video.width > 0 }, video.sizeBytes.formatFileSize())
            }
            if (facts.any { it.isNotEmpty() }) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted, modifier = Modifier.padding(top = 4.dp))
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (video != null) {
                    PillButton(
                        if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (liked) "Liked" else "Like",
                        Modifier.semantics { toggleableState = ToggleableState(liked) }, if (liked) OffstreamColors.Accent else OffstreamColors.Text, onToggleLike,
                    )
                }
                if (video != null) PillButton(Icons.Rounded.Add, "Add to playlist", onClick = { onAddToPlaylist(track) })
                if (onShare != null) PillButton(Icons.Rounded.IosShare, "Share", onClick = onShare)
            }
        }
    }
    if (next != null) {
        item { SectionHeader("Next in queue", Modifier.padding(horizontal = Spacing.screen, vertical = 6.dp), large = false) }
        item { TrackRow(next.track, { onSkipTo(next.mediaIndex) }) }
    }
    if (moreFromFolder.isNotEmpty()) {
        item { SectionHeader("More from this folder", Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = 12.dp, bottom = 6.dp), large = false) }
        items(moreFromFolder, key = { it.id }) { v -> VideoRow(v, { onPlayVideo(v) }, onMore = { onVideoOptions(v) }) }
    }
    item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
}

@Composable
private fun PillButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, iconTint: Color = OffstreamColors.Text, onClick: () -> Unit) {
    Row(
        modifier.heightIn(min = 48.dp).padding(vertical = 5.dp).clip(Radii.pill).background(OffstreamColors.SurfaceRaised).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.titleSmall)
    }
}

/** What the video screen knows about the player beyond [PlayerState]. */
@Stable
class VideoPlayback {
    /** False while only the sound plays: the picture is neither decoded nor attached. */
    var attached by mutableStateOf(true)
        internal set
    var tracks by mutableStateOf(Tracks.EMPTY)
        internal set
    var size by mutableStateOf(VideoSize.UNKNOWN)
        internal set
    var muted by mutableStateOf(false)
        internal set

    /** Where the picture is in the window, for the move into picture-in-picture. */
    var bounds by mutableStateOf<Rect?>(null)
        internal set
    val isTall get() = size.height > size.width
}

/**
 * Turns the picture on while this screen is visible, applies [mode] when it stops being visible, and offers
 * picture-in-picture while a video plays.
 */
@OptIn(UnstableApi::class)
@Composable
private fun rememberVideoPlayback(player: Player?, isPlaying: Boolean, mode: BackgroundVideoMode): VideoPlayback {
    val playback = remember(player) { VideoPlayback() }
    val activity = LocalActivity.current as? ComponentActivity
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val pip = LocalPipHost.current
    val playing by rememberUpdatedState(isPlaying)
    val currentMode by rememberUpdatedState(mode)

    DisposableEffect(player, lifecycle) {
        if (player == null) return@DisposableEffect onDispose {}
        fun showPicture(on: Boolean) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !on).build()
            playback.attached = on
        }
        fun leftScreen() {
            when (backgroundAction(currentMode, playing, activity?.isInPictureInPictureMode == true, pip?.supported == true)) {
                BackgroundAction.None -> Unit
                BackgroundAction.Pause -> player.pause()
                BackgroundAction.AudioOnly -> showPicture(false)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) showPicture(true)
            if (event == Lifecycle.Event.ON_STOP) leftScreen()
        }
        // Closing the small window stops the activity first and only then ends picture-in-picture.
        val pipListener = Consumer<PictureInPictureModeChangedInfo> {
            if (!it.isInPictureInPictureMode && !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) leftScreen()
        }
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) { playback.tracks = tracks }
            override fun onVideoSizeChanged(videoSize: VideoSize) { playback.size = videoSize }
            override fun onVolumeChanged(volume: Float) { playback.muted = volume == 0f }
        }
        playback.tracks = player.currentTracks
        playback.size = player.videoSize
        playback.muted = player.volume == 0f
        player.addListener(listener)
        lifecycle.addObserver(observer)
        activity?.addOnPictureInPictureModeChangedListener(pipListener)
        onDispose {
            player.removeListener(listener)
            lifecycle.removeObserver(observer)
            activity?.removeOnPictureInPictureModeChangedListener(pipListener)
            showPicture(false)
        }
    }

    val aspect = pipAspect(playback.size.width, playback.size.height)
    LaunchedEffect(isPlaying, mode, aspect, playback.bounds) {
        pip?.update(enabled = isPlaying && mode == BackgroundVideoMode.PictureInPicture && playback.size != VideoSize.UNKNOWN, aspect, playback.bounds)
    }
    DisposableEffect(pip) { onDispose { pip?.update(enabled = false, 16 to 9, null) } }

    val view = LocalView.current
    DisposableEffect(view, isPlaying) {
        view.keepScreenOn = isPlaying
        onDispose { view.keepScreenOn = false }
    }
    return playback
}

/** Calls [onUpright] once the phone is held upright. */
@Composable
private fun WhenHeldUpright(onUpright: () -> Unit) {
    val context = LocalContext.current
    val upright by rememberUpdatedState(onUpright)
    DisposableEffect(context) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(degrees: Int) {
                if (degrees != ORIENTATION_UNKNOWN && (degrees <= 20 || degrees >= 340)) upright()
            }
        }
        listener.enable()
        onDispose { listener.disable() }
    }
}

/** Hides the system bars while [on], and turns the screen to [orientation] if given. Puts both back afterwards. */
@Composable
private fun FullscreenEffect(on: Boolean, orientation: Int?) {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    DisposableEffect(on) {
        val bars = WindowCompat.getInsetsController(activity.window, view)
        if (on) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { if (on) bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
    DisposableEffect(orientation) {
        if (orientation != null) activity.requestedOrientation = orientation
        onDispose { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}
