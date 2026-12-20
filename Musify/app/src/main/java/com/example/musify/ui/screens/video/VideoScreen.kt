package com.example.musify.ui.screens.video

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.musify.R
import com.example.musify.data.model.Video
import com.example.musify.data.model.formatDuration
import com.example.musify.ui.components.BackBar
import com.example.musify.ui.components.CoverArt
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.MusifySeekBar
import com.example.musify.ui.components.PlayButton
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.Radii
import com.example.musify.ui.theme.Spacing
import kotlinx.coroutines.delay

/**
 * 11 Video: the bundled demo clip (res/raw/birds.mp4) in a Media3 PlayerView with Compose controls,
 * replacing the old VideoPlayerActivity's VideoView. The music player pauses while it plays.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(upNext: List<Video>, onBack: () -> Unit, onStart: () -> Unit) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse("android.resource://${context.packageName}/${R.raw.birds}")))
            prepare()
        }
    }
    var isPlaying by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                isPlaying = p.isPlaying
                duration = p.duration.coerceAtLeast(0)
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            position = player.currentPosition
            delay(250)
        }
        position = player.currentPosition
    }
    LaunchedEffect(isPlaying, controlsVisible) {
        if (isPlaying && controlsVisible) { delay(3_000); controlsVisible = false }
    }

    Column(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        BackBar(onBack, title = "Videos") {
            MusifyIconButton(Icons.Rounded.Devices, "Cast to a device", {}, tint = MusifyColors.Text, iconSize = 20.dp)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { controlsVisible = !controlsVisible },
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        this.player = player
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (controlsVisible || !isPlaying) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.CenterVertically) {
                    MusifyIconButton(Icons.Rounded.Replay10, "Back 10 seconds", { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) }, tint = Color.White, iconSize = 30.dp)
                    PlayButton(
                        isPlaying,
                        onClick = {
                            if (player.isPlaying) player.pause() else { onStart(); player.play() }
                        },
                        size = 64.dp, containerColor = MusifyColors.Background.copy(alpha = 0.6f), contentColor = Color.White,
                    )
                    MusifyIconButton(Icons.Rounded.Forward10, "Forward 10 seconds", { player.seekTo(player.currentPosition + 10_000) }, tint = Color.White, iconSize = 30.dp)
                }
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("${position.formatDuration()} / ${duration.formatDuration()}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    MusifySeekBar(
                        position, duration, { player.seekTo(it); position = it }, Modifier.weight(1f),
                        activeColor = MusifyColors.Accent, inactiveColor = Color.White.copy(alpha = 0.35f), showTimes = false,
                    )
                    MusifyIconButton(
                        if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        if (muted) "Unmute" else "Mute",
                        { muted = !muted; player.volume = if (muted) 0f else 1f },
                        tint = Color.White, iconSize = 18.dp,
                    )
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column {
                    Text("Birds at Dawn (Visualizer)", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text("Juniper & Ash · 182K views", style = MaterialTheme.typography.bodyMedium, color = MusifyColors.TextMuted, modifier = Modifier.padding(top = 4.dp))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillAction(Icons.Rounded.FavoriteBorder, "Like")
                    PillAction(Icons.Rounded.Share, "Share")
                    PillAction(Icons.Rounded.Add, "Save")
                }
            }
            item { Text("Up next", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp).semantics { heading() }) }
            items(upNext, key = { it.id }) { v ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        CoverArt(v.color, Modifier.width(144.dp).aspectRatio(16f / 9f), shape = Radii.card)
                        Text(
                            v.length,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).background(Color.Black.copy(alpha = 0.7f), Radii.art).padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(v.title, style = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(v.artist, style = MaterialTheme.typography.bodySmall, color = MusifyColors.TextMuted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
        }
    }
}

@Composable
private fun PillAction(icon: ImageVector, label: String) {
    Surface(onClick = {}, shape = Radii.pill, color = MusifyColors.SurfaceRaised) {
        Row(Modifier.height(36.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
