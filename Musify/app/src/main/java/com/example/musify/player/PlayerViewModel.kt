package com.example.musify.player

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.musify.R
import com.example.musify.data.model.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RepeatMode { Off, All, One }

@Immutable
data class PlayerState(
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
    val upNext: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.Off,
    /** Where playback started from, e.g. "Late Night Drive". */
    val contextTitle: String = "",
    val contextLabel: String = "",
    val likedTrackIds: Set<String> = emptySet(),
) {
    val current: Track? get() = queue.getOrNull(index)
    val progress: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    fun isLiked(track: Track?) = track != null && track.id in likedTrackIds
}

/**
 * The app's one player, shared by the mini player, Now Playing, Queue and Lyrics (replaces the per-activity
 * MediaPlayer of the old AudioPlayerActivity, which leaked its Timer and was never released).
 *
 * Every sample track plays the bundled demo audio. Phase 2 moves the ExoPlayer into a MediaSessionService
 * for background playback and media notifications (docs/plans/plan_1_compose-revamp.md §5).
 */
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val player: ExoPlayer = ExoPlayer.Builder(application).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            /* handleAudioFocus = */ true,
        )
        setHandleAudioBecomingNoisy(true)
    }

    private val demoUri: Uri = Uri.parse("android.resource://${application.packageName}/${R.raw.audio}")

    private val _state = MutableStateFlow(PlayerState(likedTrackIds = setOf("neon-tides", "golden-hour-static", "paper-satellites")))
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var ticker: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync()
    }

    init {
        player.addListener(listener)
    }

    /** Plays [tracks] from [startIndex], naming where it came from ("PLAYING FROM PLAYLIST" / title). */
    fun play(tracks: List<Track>, startIndex: Int = 0, contextLabel: String = "", contextTitle: String = "", shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val items = tracks.map { track ->
            MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(demoUri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artistNames).build())
                .build()
        }
        _state.update { it.copy(queue = tracks, contextLabel = contextLabel, contextTitle = contextTitle) }
        player.shuffleModeEnabled = shuffle
        val start = if (shuffle && startIndex == 0) tracks.indices.random() else startIndex.coerceIn(tracks.indices)
        player.setMediaItems(items, start, 0L)
        player.prepare()
        player.play()
        sync()
    }

    fun togglePlay() {
        if (player.mediaItemCount == 0) return
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0, 0L)
        if (player.isPlaying) player.pause() else player.play()
    }

    fun next() { if (player.hasNextMediaItem()) player.seekToNextMediaItem() }

    /** Back to the start of the track after 3 s, as players do; else the previous track. */
    fun previous() = player.seekToPrevious()

    fun seekTo(positionMs: Long) {
        player.seekTo(positionMs.coerceAtLeast(0))
        _state.update { it.copy(positionMs = positionMs) }
    }

    fun skipTo(track: Track) {
        val i = _state.value.queue.indexOfFirst { it.id == track.id }
        if (i >= 0) { player.seekTo(i, 0L); player.play() }
    }

    fun toggleShuffle() { player.shuffleModeEnabled = !player.shuffleModeEnabled }

    fun cycleRepeat() {
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleLike(track: Track) = _state.update {
        it.copy(likedTrackIds = if (track.id in it.likedTrackIds) it.likedTrackIds - track.id else it.likedTrackIds + track.id)
    }

    /** Drops what is queued after the current track (the "Clear queue" action). */
    fun clearUpNext() {
        val index = player.currentMediaItemIndex
        if (index < 0) return
        val count = player.mediaItemCount
        if (index + 1 < count) player.removeMediaItems(index + 1, count)
        if (index > 0) player.removeMediaItems(0, index)
        _state.update { s -> s.copy(queue = listOfNotNull(s.queue.getOrNull(index))) }
        sync()
    }

    private fun sync() {
        val index = player.currentMediaItemIndex
        _state.update { s ->
            s.copy(
                index = if (s.queue.isEmpty()) -1 else index,
                upNext = upNextIndices().mapNotNull { s.queue.getOrNull(it) },
                isPlaying = player.isPlaying,
                positionMs = player.currentPosition,
                durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: (s.queue.getOrNull(index)?.durationMs ?: 0),
                shuffle = player.shuffleModeEnabled,
                repeat = when (player.repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatMode.All
                    Player.REPEAT_MODE_ONE -> RepeatMode.One
                    else -> RepeatMode.Off
                },
            )
        }
        if (player.isPlaying) startTicker() else stopTicker()
    }

    /** The queue after the current item, in play order (follows shuffle). */
    private fun upNextIndices(): List<Int> {
        val timeline = player.currentTimeline
        if (timeline.isEmpty) return emptyList()
        val out = mutableListOf<Int>()
        var i = player.currentMediaItemIndex
        while (out.size < timeline.windowCount) {
            i = timeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled)
            if (i == C.INDEX_UNSET) break
            out += i
        }
        return out
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = viewModelScope.launch {
            while (isActive) {
                _state.update { it.copy(positionMs = player.currentPosition) }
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
        player.removeListener(listener)
        player.release()
    }
}
