package com.skystone1000.offstream.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.media.rememberBackdrop
import com.skystone1000.offstream.navigation.Tab
import com.skystone1000.offstream.ui.layout.LOW_WINDOW_DP
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.layout.usesSideBar
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii
import com.skystone1000.offstream.ui.theme.shade
import kotlinx.coroutines.launch

/**
 * MiniPlayer: the persistent bar above the bottom nav. Tinted from the track's art color, with a progress
 * line along its bottom edge. Tap opens Now Playing, or the video player for a video. [coverModifier] is for the cover alone.
 */
@Composable
fun MiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: () -> Float,
    onClick: () -> Unit,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).semantics {
            role = Role.Button
            onClick("Open the player", null)
        },
        shape = Radii.tile,
        color = rememberBackdrop(track.artworkUri, track.color).shade(0.4f),
        contentColor = OffstreamColors.Text,
    ) {
        Box {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // [coverModifier] goes before the size, or the cover doesn't move when Now Playing closes.
                CoverArt(
                    track.color,
                    if (track.isVideo) Modifier.height(40.dp).aspectRatio(16f / 9f) else coverModifier.size(40.dp),
                    artworkUri = track.artworkUri,
                )
                Column(Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (track.isVideo) Icon(Icons.Rounded.Videocam, "Video", tint = OffstreamColors.Text.copy(alpha = 0.8f), modifier = Modifier.size(12.dp))
                        Text(track.artistNames.ifEmpty { if (track.isVideo) "Video" else "Song" }, style = MaterialTheme.typography.bodySmall, color = OffstreamColors.Text.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                PlayButton(isPlaying, onTogglePlay, size = 44.dp, containerColor = Color.Transparent, contentColor = OffstreamColors.Text)
            }
            Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).padding(horizontal = 8.dp)) {
                val y = size.height / 2
                drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
                drawLine(OffstreamColors.Text, Offset(0f, y), Offset(size.width * progress(), y), size.height, StrokeCap.Round)
            }
        }
    }
}

private data class TabSpec(val tab: Tab, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val Tabs = listOf(
    TabSpec(Tab.Home, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    TabSpec(Tab.Search, "Search", Icons.Rounded.Search, Icons.Rounded.Search),
    TabSpec(Tab.Videos, "Videos", Icons.Outlined.VideoLibrary, Icons.Filled.VideoLibrary),
    TabSpec(Tab.Library, "Your Library", Icons.Outlined.LibraryMusic, Icons.Filled.LibraryMusic),
)

/** OffstreamBottomBar: Home, Search, Videos and Your Library over a fade to the background. */
@Composable
fun OffstreamBottomBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to OffstreamColors.Background.copy(alpha = 0.9f), 0.4f to OffstreamColors.Background))
            .navigationBarsPadding()
            .sideInsets(),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).selectableGroup(), horizontalArrangement = Arrangement.SpaceAround) {
            Tabs.forEach { TabItem(it, it.tab == selected, { onSelect(it.tab) }, Modifier.weight(1f).heightIn(min = 64.dp).padding(top = 10.dp)) }
        }
    }
}

/** OffstreamSideBar: the same tabs at the left edge of a wide window. It scrolls where the window is too low for them. */
@Composable
fun OffstreamSideBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier, low: Boolean = false) {
    Column(
        modifier
            .fillMaxHeight()
            .background(OffstreamColors.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .width(SIDE_BAR_WIDTH)
            .verticalScroll(rememberScrollState())
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(if (low) 8.dp else 20.dp, Alignment.CenterVertically),
    ) {
        Tabs.forEach { TabItem(it, it.tab == selected, { onSelect(it.tab) }, Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp)) }
    }
}

@Composable
private fun TabItem(spec: TabSpec, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(
        Modifier
            .selectable(selected = selected, onClick = onClick, role = Role.Tab, indication = ripple(bounded = false, radius = 36.dp), interactionSource = null)
            .then(modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(if (selected) spec.selectedIcon else spec.icon, contentDescription = null, tint = if (selected) OffstreamColors.Text else OffstreamColors.TextMuted)
        // As in Android's own bars, the labels stop growing where four of them no longer fit.
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_LABEL_SCALE))) {
            Text(
                spec.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                color = if (selected) OffstreamColors.Text else OffstreamColors.TextMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** What the mini player and the bottom bar cover. Screens leave this much room under their last row. */
val LocalShellClearance = compositionLocalOf { 168.dp }

/** The tabs are at the left, so the window is wide. */
val LocalSideBar = compositionLocalOf { false }
private val SIDE_BAR_WIDTH = 80.dp

/** Free room between the last row of a page and the bars. */
private val CLEARANCE_AIR = 24.dp
private const val MAX_LABEL_SCALE = 1.3f

/**
 * The bars around every page: tabs at the bottom, or at the left in a wide window, and the mini player. [content] stays
 * the same composition in both, so nothing restarts when the window changes. Pages in it go into a [ShellPage].
 *
 * @param showBars false while a screen covers everything.
 * @param revealed how far a back gesture, still under the finger, has uncovered the bars again, or null without one. A function,
 * so that only the bars are drawn again while the finger moves.
 */
@Composable
fun ShellLayout(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    showBars: Boolean,
    modifier: Modifier = Modifier,
    revealed: () -> Float? = { null },
    miniPlayer: @Composable AnimatedVisibilityScope.(Modifier) -> Unit = {},
    snackbar: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) = BoxWithConstraints(modifier.fillMaxSize()) {
    val sideBar = usesSideBar(maxWidth.value)
    val density = LocalDensity.current
    var clearance by remember { mutableStateOf(168.dp) }
    val bars = barsTransition(showBars, revealed)
    CompositionLocalProvider(LocalSideBar provides sideBar, LocalShellClearance provides clearance, content = content)
    bars.AnimatedVisibility({ it && sideBar }, enter = fadeIn(), exit = fadeOut(tween(120))) {
        OffstreamSideBar(selected, onSelect, low = this@BoxWithConstraints.maxHeight.value < LOW_WINDOW_DP)
    }
    bars.AnimatedVisibility({ it }, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut(tween(120))) {
        Column(Modifier.onSizeChanged { clearance = with(density) { it.height.toDp() } + CLEARANCE_AIR }) {
            if (sideBar) {
                Box(
                    Modifier
                        .besideSideBar()
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to OffstreamColors.Background.copy(alpha = 0f), 0.6f to OffstreamColors.Background))
                        .navigationBarsPadding()
                        .sideInsets()
                        .padding(bottom = 8.dp),
                ) { miniPlayer(Modifier.padding(horizontal = 8.dp)) }
            } else {
                miniPlayer(Modifier.sideInsets().padding(horizontal = 8.dp))
                OffstreamBottomBar(selected, onSelect)
            }
        }
    }
    val besideBar = if (showBars && sideBar) Modifier.besideSideBar() else Modifier
    Box(Modifier.align(Alignment.BottomCenter).then(besideBar).sideInsets().then(if (showBars) Modifier.padding(bottom = (clearance - CLEARANCE_AIR).coerceAtLeast(0.dp)) else Modifier.navigationBarsPadding().padding(bottom = 16.dp))) { snackbar() }
}

/** Shows and hides the bars, or goes along with the finger while a back gesture is [revealed] by that much. */
@Composable
private fun barsTransition(show: Boolean, revealed: () -> Float?): Transition<Boolean> {
    val state = remember { SeekableTransitionState(show) }
    val progress by rememberUpdatedState(revealed)
    val revealing by remember { derivedStateOf { progress() != null } }
    val followed = remember { booleanArrayOf(false) } // The finger moved the bars last, and not animateTo.
    LaunchedEffect(show, revealing) {
        val cancelled = !show && !revealing && followed[0]
        followed[0] = revealing && !show
        when {
            show -> state.animateTo(true)
            revealing -> snapshotFlow { progress() }.collect { if (it != null) state.seekTo(it.coerceIn(0f, 1f), true) }
            // All the way back.
            cancelled && state.targetState && !state.currentState -> {
                animate(state.fraction, 0f) { fraction, _ -> launch { state.seekTo(fraction, true) } }
                state.snapTo(false)
            }
            else -> state.animateTo(false)
        }
    }
    return rememberTransition(state, "bars")
}

/**
 * A page of [ShellLayout] that leaves the side bar free. It runs on behind the bars at the bottom, but not with a
 * screen reader: TalkBack takes a covered row for visible, so it would skip it instead of scrolling to it.
 */
@Composable
fun ShellPage(content: @Composable () -> Unit) {
    val screenReader = rememberScreenReader()
    val clearance = LocalShellClearance.current
    val beside = if (LocalSideBar.current) Modifier.besideSideBar() else Modifier
    // The same boxes either way, so that turning TalkBack on keeps the page as it is.
    Box(beside.padding(bottom = if (screenReader) (clearance - CLEARANCE_AIR).coerceAtLeast(0.dp) else 0.dp)) {
        CompositionLocalProvider(LocalShellClearance provides if (screenReader) CLEARANCE_AIR else clearance, content = content)
    }
}

@Composable
private fun Modifier.besideSideBar() = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)).padding(start = SIDE_BAR_WIDTH)

@Preview
@Composable
private fun ShellPreview() = OffstreamTheme {
    Surface(color = OffstreamColors.Background) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniPlayer(
                Track("t", "Neon Tides", listOf("a"), "Halcyon Drive", "c", OffstreamColors.Ember, 227_000),
                isPlaying = true, progress = { 0.38f }, onClick = {}, onTogglePlay = {},
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            OffstreamBottomBar(Tab.Home, {})
        }
    }
}
