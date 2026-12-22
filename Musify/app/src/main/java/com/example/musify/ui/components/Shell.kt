package com.example.musify.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.data.model.Track
import com.example.musify.media.rememberBackdrop
import com.example.musify.navigation.Tab
import com.example.musify.ui.layout.LOW_WINDOW_DP
import com.example.musify.ui.layout.sideInsets
import com.example.musify.ui.layout.usesSideBar
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii
import com.example.musify.ui.theme.shade

/**
 * MiniPlayer: the persistent bar above the bottom nav. Tinted from the track's art color, with a progress
 * line along its bottom edge. Tap opens Now Playing, or the video player for a video.
 */
@Composable
fun MiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: () -> Float,
    onClick: () -> Unit,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = Radii.tile,
        color = rememberBackdrop(track.artworkUri, track.color).shade(0.4f),
        contentColor = MusifyColors.Text,
    ) {
        Box {
            Row(
                Modifier.fillMaxSize().padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CoverArt(
                    track.color,
                    if (track.isVideo) Modifier.height(40.dp).aspectRatio(16f / 9f) else Modifier.size(40.dp),
                    artworkUri = track.artworkUri,
                )
                Column(Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (track.isVideo) Icon(Icons.Rounded.Videocam, "Video", tint = MusifyColors.Text.copy(alpha = 0.8f), modifier = Modifier.size(12.dp))
                        Text(track.artistNames.ifEmpty { if (track.isVideo) "Video" else "Song" }, style = MaterialTheme.typography.bodySmall, color = MusifyColors.Text.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                PlayButton(isPlaying, onTogglePlay, size = 44.dp, containerColor = Color.Transparent, contentColor = MusifyColors.Text)
            }
            Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).padding(horizontal = 8.dp)) {
                val y = size.height / 2
                drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
                drawLine(MusifyColors.Text, Offset(0f, y), Offset(size.width * progress(), y), size.height, StrokeCap.Round)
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

/** MusifyBottomBar: Home, Search, Videos and Your Library over a fade to the background. */
@Composable
fun MusifyBottomBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to MusifyColors.Background.copy(alpha = 0.9f), 0.4f to MusifyColors.Background))
            .navigationBarsPadding()
            .sideInsets(),
    ) {
        Row(Modifier.fillMaxWidth().height(64.dp).selectableGroup(), horizontalArrangement = Arrangement.SpaceAround) {
            Tabs.forEach { TabItem(it, it.tab == selected, { onSelect(it.tab) }, Modifier.weight(1f).fillMaxSize().padding(top = 10.dp)) }
        }
    }
}

/** MusifySideBar: the same tabs at the left edge of a wide window. It scrolls where the window is too low for them. */
@Composable
fun MusifySideBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier, low: Boolean = false) {
    Column(
        modifier
            .fillMaxHeight()
            .background(MusifyColors.Background)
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
        Icon(if (selected) spec.selectedIcon else spec.icon, contentDescription = null, tint = if (selected) MusifyColors.Text else MusifyColors.TextMuted)
        Text(
            spec.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) MusifyColors.Text else MusifyColors.TextMuted,
        )
    }
}

/** What the mini player and the bottom bar cover. Screens leave this much room under their last row. */
val LocalShellClearance = compositionLocalOf { 168.dp }

/** The tabs are at the left, so the window is wide. */
val LocalSideBar = compositionLocalOf { false }
private val SIDE_BAR_WIDTH = 80.dp

/**
 * The bars around every page: tabs at the bottom, or at the left in a wide window, and the mini player. [content] stays
 * the same composition in both, so nothing restarts when the window changes. Pages in it go into a [ShellPage].
 *
 * @param showBars false while a screen covers everything.
 */
@Composable
fun ShellLayout(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    showBars: Boolean,
    modifier: Modifier = Modifier,
    miniPlayer: @Composable AnimatedVisibilityScope.(Modifier) -> Unit = {},
    snackbar: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) = BoxWithConstraints(modifier.fillMaxSize()) {
    val sideBar = usesSideBar(maxWidth.value)
    val density = LocalDensity.current
    var clearance by remember { mutableStateOf(168.dp) }
    CompositionLocalProvider(LocalSideBar provides sideBar, LocalShellClearance provides clearance, content = content)
    AnimatedVisibility(showBars && sideBar, enter = fadeIn(), exit = fadeOut(tween(120))) {
        MusifySideBar(selected, onSelect, low = this@BoxWithConstraints.maxHeight.value < LOW_WINDOW_DP)
    }
    AnimatedVisibility(showBars, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut(tween(120))) {
        Column(Modifier.onSizeChanged { clearance = with(density) { it.height.toDp() } + 24.dp }) {
            if (sideBar) {
                Box(
                    Modifier
                        .besideSideBar()
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to MusifyColors.Background.copy(alpha = 0f), 0.6f to MusifyColors.Background))
                        .navigationBarsPadding()
                        .sideInsets()
                        .padding(bottom = 8.dp),
                ) { miniPlayer(Modifier.padding(horizontal = 8.dp)) }
            } else {
                miniPlayer(Modifier.sideInsets().padding(horizontal = 8.dp))
                MusifyBottomBar(selected, onSelect)
            }
        }
    }
    Box(Modifier.align(Alignment.BottomCenter).then(if (showBars) Modifier.padding(bottom = (clearance - 24.dp).coerceAtLeast(0.dp)) else Modifier.navigationBarsPadding().padding(bottom = 16.dp))) { snackbar() }
}

/** A page of [ShellLayout] that leaves the side bar free. */
@Composable
fun ShellPage(content: @Composable () -> Unit) = Box(if (LocalSideBar.current) Modifier.besideSideBar() else Modifier) { content() }

@Composable
private fun Modifier.besideSideBar() = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)).padding(start = SIDE_BAR_WIDTH)

@Preview
@Composable
private fun ShellPreview() = MusifyTheme {
    Surface(color = MusifyColors.Background) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniPlayer(
                Track("t", "Neon Tides", listOf("a"), "Halcyon Drive", "c", MusifyColors.Ember, 227_000),
                isPlaying = true, progress = { 0.38f }, onClick = {}, onTogglePlay = {},
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            MusifyBottomBar(Tab.Home, {})
        }
    }
}
