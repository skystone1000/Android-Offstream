package com.skystone1000.offstream.ui.screens.video

import android.graphics.Rect
import android.media.AudioManager
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toAndroidRectF
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.skystone1000.offstream.data.model.formatDuration
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.ui.components.ArtworkSize
import com.skystone1000.offstream.ui.components.CoverArt
import com.skystone1000.offstream.ui.components.OffstreamIconButton
import com.skystone1000.offstream.ui.components.OffstreamSeekBar
import com.skystone1000.offstream.ui.components.PlayButton
import com.skystone1000.offstream.ui.components.SpeedSheet
import com.skystone1000.offstream.ui.components.next
import com.skystone1000.offstream.ui.components.rememberScreenReader
import com.skystone1000.offstream.ui.components.speedLabel
import com.skystone1000.offstream.ui.screens.player.PlayerActions
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.Radii
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val HIDE_CONTROLS_MS = 3_000L
private const val SKIP_MS = 10_000L

@OptIn(UnstableApi::class)
private enum class Fit(val label: String, val mode: Int) {
    Whole("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    Stretched("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    Cropped("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
}

/** What a gesture is changing right now, shown for a moment over the picture. */
private sealed interface Feedback {
    data class Skip(val label: String) : Feedback
    data class Level(val icon: ImageVector, val name: String, val value: Float, val left: Boolean) : Feedback
}

/** The picture with its controls: tap to show them, double-tap to skip, drag up and down for brightness and volume. */
@OptIn(UnstableApi::class)
@Composable
internal fun VideoArea(
    player: Player?, state: PlayerState, positionMs: () -> Long, playback: VideoPlayback, actions: PlayerActions,
    controls: Boolean, fullscreen: Boolean, title: String, onSpeed: (Float) -> Unit, onMuted: (Boolean) -> Unit,
    onToggleFullscreen: () -> Unit, onBack: () -> Unit, subtitles: SubtitleActions?, modifier: Modifier = Modifier,
) {
    var fit by rememberSaveable { mutableStateOf(Fit.Whole) }
    var visible by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<Feedback?>(null) }
    var sheet by remember { mutableStateOf<String?>(null) }
    /** A finger is on the picture or its controls, for example dragging the seek bar. */
    var touching by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(state)
    val position by rememberUpdatedState(positionMs)

    // TalkBack may still be reading the controls, or have its focus on one.
    val screenReader = rememberScreenReader()
    val timeout = LocalAccessibilityManager.current
        ?.calculateRecommendedTimeoutMillis(HIDE_CONTROLS_MS, containsIcons = true, containsText = true, containsControls = true) ?: HIDE_CONTROLS_MS
    LaunchedEffect(state.isPlaying, visible, sheet, touching, screenReader, state.current?.id) {
        if (state.isPlaying && visible && sheet == null && !touching && !screenReader) {
            delay(timeout)
            visible = false
        }
    }
    LaunchedEffect(feedback) {
        if (feedback != null) {
            delay(800)
            feedback = null
        }
    }
    fun skip(by: Long) {
        val end = current.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE
        actions.seekTo((position() + by).coerceIn(0, end))
    }

    val levels = rememberLevels()
    val gestures = if (!controls) Modifier else Modifier
        .pointerInput(Unit) {
            // Only watches, before anyone handles the touch, so the controls stay for as long as they are used.
            awaitPointerEventScope { while (true) touching = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed } }
        }
        .pointerInput(Unit) {
            detectTapGestures(
                onTap = { visible = !visible },
                onDoubleTap = {
                    val back = it.x < size.width / 2
                    skip(if (back) -SKIP_MS else SKIP_MS)
                    feedback = Feedback.Skip(if (back) "− 10 s" else "+ 10 s")
                },
            )
        }
        .pointerInput(levels) {
            var left = true
            detectVerticalDragGestures(onDragStart = { left = it.x < size.width / 2; levels.start(left) }) { change, dy ->
                change.consume()
                val value = levels.change(-dy / size.height)
                feedback = Feedback.Level(
                    if (left) Icons.Rounded.BrightnessMedium else Icons.AutoMirrored.Rounded.VolumeUp, if (left) "Brightness" else "Volume", value, left,
                )
            }
        }
        .semantics {
            contentDescription = "Video"
            role = Role.Image
            onClick(if (visible) "Hide controls" else "Show controls") { visible = !visible; true }
        }

    Box(modifier.background(Color.Black).onGloballyPositioned { playback.bounds = it.boundsInWindow().toAndroidRectF().let { r -> Rect().apply { r.round(this) } } }.then(gestures)) {
        val track = state.current
        if (track != null && !track.isVideo) {
            // The queue moved on to a song while the app is a small window.
            CoverArt(track.color, Modifier.fillMaxSize(), shape = RectangleShape, artworkUri = track.artworkUri, artworkPx = ArtworkSize.FULL)
        } else {
            AndroidView(
                factory = { PlayerView(it).apply { useController = false; setShutterBackgroundColor(android.graphics.Color.BLACK) } },
                update = {
                    it.player = player.takeIf { playback.attached }
                    it.resizeMode = fit.mode
                },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (controls) {
            AnimatedVisibility(visible || !state.isPlaying, enter = fadeIn(), exit = fadeOut()) {
                Controls(
                    state, positionMs, playback, actions, fullscreen, title, fit,
                    onFit = { fit = fit.next(); feedback = Feedback.Skip(fit.label) }, onSkip = ::skip,
                    onMute = { onMuted(!playback.muted) },
                    onSpeedSheet = { sheet = "speed" }, onTracksSheet = { sheet = "tracks" }.takeIf { subtitles != null || playback.tracks.hasChoices() },
                    onToggleFullscreen, onBack,
                )
            }
            when (val shown = feedback) {
                is Feedback.Skip -> Text(
                    shown.label, style = MaterialTheme.typography.titleMedium, color = Color.White,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp).background(Color.Black.copy(alpha = 0.6f), Radii.pill).padding(horizontal = 16.dp, vertical = 8.dp),
                )
                is Feedback.Level -> LevelBar(shown, Modifier.align(if (shown.left) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 32.dp))
                null -> Unit
            }
        }
    }
    if (controls) {
        if (sheet == "speed") SpeedSheet(state.speed, onSpeed) { sheet = null }
        if (sheet == "tracks" && player != null) TracksSheet(player, playback.tracks, subtitles) { sheet = null }
    }
}

@Composable
private fun Controls(
    state: PlayerState, positionMs: () -> Long, playback: VideoPlayback, actions: PlayerActions, fullscreen: Boolean, title: String, fit: Fit,
    onFit: () -> Unit, onSkip: (Long) -> Unit, onMute: () -> Unit, onSpeedSheet: () -> Unit, onTracksSheet: (() -> Unit)?,
    onToggleFullscreen: () -> Unit, onBack: () -> Unit,
) = Box(
    Modifier.fillMaxSize()
        .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.5f), 0.4f to Color.Black.copy(alpha = 0.2f), 1f to Color.Black.copy(alpha = 0.6f)))
        .then(if (fullscreen) Modifier.windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 16.dp, vertical = 8.dp) else Modifier),
) {
    Row(Modifier.align(Alignment.TopEnd).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (fullscreen) OffstreamIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, tint = Color.White)
        if (fullscreen) Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        else Spacer(Modifier.weight(1f))
        OffstreamIconButton(Icons.Rounded.Speed, "Playback speed, ${state.speed.speedLabel()}", onSpeedSheet, tint = Color.White, iconSize = 22.dp)
        if (onTracksSheet != null) OffstreamIconButton(Icons.Rounded.ClosedCaption, "Audio and subtitles", onTracksSheet, tint = Color.White, iconSize = 22.dp)
        OffstreamIconButton(Icons.Rounded.AspectRatio, "Picture size, ${fit.label}", onFit, tint = Color.White, iconSize = 22.dp)
    }
    Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
        OffstreamIconButton(Icons.Rounded.Replay10, "Back 10 seconds", { onSkip(-SKIP_MS) }, tint = Color.White, iconSize = 30.dp)
        PlayButton(state.isPlaying, actions.togglePlay, size = 60.dp)
        OffstreamIconButton(Icons.Rounded.Forward10, "Forward 10 seconds", { onSkip(SKIP_MS) }, tint = Color.White, iconSize = 30.dp)
    }
    Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Elapsed(positionMs, state.durationMs)
        OffstreamSeekBar(
            positionMs, state.durationMs, actions.seekTo, Modifier.weight(1f),
            activeColor = OffstreamColors.Accent, inactiveColor = Color.White.copy(alpha = 0.35f), showTimes = false,
        )
        Row {
            OffstreamIconButton(
                if (playback.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                if (playback.muted) "Unmute" else "Mute", onMute, tint = Color.White, iconSize = 20.dp,
            )
            OffstreamIconButton(
                if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                if (fullscreen) "Leave full screen" else "Full screen", onToggleFullscreen, tint = Color.White, iconSize = 24.dp,
            )
        }
    }
}

/** Reads the position in here, so only this text follows it. */
@Composable
private fun Elapsed(positionMs: () -> Long, durationMs: Long) =
    // The seek bar tells both already.
    Text(
        "${positionMs().formatDuration()} / ${durationMs.formatDuration()}", style = MaterialTheme.typography.labelSmall, color = Color.White,
        modifier = Modifier.clearAndSetSemantics {},
    )

@Composable
private fun LevelBar(level: Feedback.Level, modifier: Modifier = Modifier) = Column(
    modifier.background(Color.Black.copy(alpha = 0.6f), Radii.pill).padding(horizontal = 12.dp, vertical = 14.dp)
        .semantics { contentDescription = "${level.name} ${(level.value * 100).toInt()} percent" },
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    Box(Modifier.width(4.dp).height(96.dp).clip(Radii.pill).background(Color.White.copy(alpha = 0.3f)), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(level.value).background(OffstreamColors.Accent))
    }
    Icon(level.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
}

/** The window's brightness and the phone's media volume, both 0..1. */
private class Levels(private val window: Window?, private val audio: AudioManager) {
    private var brightness = true
    private var value = 0f
    private val steps = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    fun start(brightness: Boolean) {
        this.brightness = brightness
        value = if (brightness) {
            // Negative means "as the system has it". The system's own value isn't reliably readable, so start in the middle.
            window?.attributes?.screenBrightness?.takeIf { it >= 0 } ?: 0.5f
        } else {
            audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / steps
        }
    }

    fun change(by: Float): Float {
        value = (value + by).coerceIn(0f, 1f)
        if (brightness) setBrightness(value.coerceAtLeast(0.01f)) else audio.setStreamVolume(AudioManager.STREAM_MUSIC, (value * steps).roundToInt(), 0)
        return value
    }

    fun reset() = setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)

    private fun setBrightness(value: Float) {
        window?.attributes = window?.attributes?.apply { screenBrightness = value }
    }
}

@Composable
private fun rememberLevels(): Levels {
    val context = LocalContext.current
    val window = LocalActivity.current?.window
    val levels = remember(window) { Levels(window, context.getSystemService(AudioManager::class.java)) }
    DisposableEffect(levels) { onDispose { levels.reset() } }
    return levels
}
