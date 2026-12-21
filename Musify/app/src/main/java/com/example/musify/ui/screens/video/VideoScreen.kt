package com.example.musify.ui.screens.video

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.musify.data.model.Video
import com.example.musify.data.model.folderName
import com.example.musify.data.model.formatDuration
import com.example.musify.data.model.formatFileSize
import com.example.musify.ui.components.BackBar
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.MusifySeekBar
import com.example.musify.ui.components.PlayButton
import com.example.musify.ui.components.VideoRow
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.Spacing
import kotlinx.coroutines.delay

/**
 * 11 Video: one video in a Media3 PlayerView with Compose controls, on a player of its own. The music player
 * pauses while it plays.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(video: Video, others: List<Video>, onOpen: (Video) -> Unit, onBack: () -> Unit, onStart: () -> Unit) {
    val context = LocalContext.current
    val player = remember(video.id) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(video.uri))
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
        BackBar(onBack, title = "Videos")
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { controlsVisible = !controlsVisible },
        ) {
            AndroidView(
                update = { it.player = player },
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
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
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = Spacing.screen)) {
            item {
                Column(Modifier.padding(start = Spacing.screen, end = Spacing.screen, bottom = 12.dp)) {
                    Text(video.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(listOf(folderName(video.folder), "${video.width} × ${video.height}", video.sizeBytes.formatFileSize()).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MusifyColors.TextMuted, modifier = Modifier.padding(top = 4.dp))
                }
            }
            items(others, key = { it.id }) { v -> VideoRow(v, { onOpen(v) }) }
            item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
        }
    }
}
