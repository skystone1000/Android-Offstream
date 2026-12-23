package com.skystone1000.offstream.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.PreviewData
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.formatDuration
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.player.QueuedTrack
import com.skystone1000.offstream.ui.components.ButtonSize
import com.skystone1000.offstream.ui.components.ButtonVariant
import com.skystone1000.offstream.ui.components.DragHandle
import com.skystone1000.offstream.ui.components.OffstreamButton
import com.skystone1000.offstream.ui.components.OffstreamIconButton
import com.skystone1000.offstream.ui.components.SectionHeader
import com.skystone1000.offstream.ui.components.TrackRow
import com.skystone1000.offstream.ui.components.TransportControls
import com.skystone1000.offstream.ui.components.next
import com.skystone1000.offstream.ui.components.rememberReorderState
import com.skystone1000.offstream.ui.components.rememberScreenReader
import com.skystone1000.offstream.ui.components.reorderable
import com.skystone1000.offstream.ui.layout.sideInsets
import com.skystone1000.offstream.ui.layout.sideRoom
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Spacing
import com.skystone1000.offstream.ui.theme.shade
import kotlinx.coroutines.launch

/** Queue and Lyrics stay one column, no wider than this. */
internal val MAX_PLAYER_WIDTH = 720.dp

/** 09 Queue: now playing, then what plays next, in play order. Swipe a row to remove it, drag it to move it. */
@Composable
fun QueueScreen(
    state: PlayerState,
    actions: PlayerActions,
    onClose: () -> Unit,
    onSkipTo: (mediaIndex: Int) -> Unit,
    onRemove: (mediaIndex: Int) -> Unit,
    onMove: (fromMediaIndex: Int, toMediaIndex: Int) -> Unit,
    onSaveAsPlaylist: () -> Unit,
    onClear: () -> Unit,
) {
    val listState = rememberLazyListState()
    val reorder = rememberReorderState(listState, state.upNext, QueuedTrack::key) { from, to -> onMove(state.upNext[from].mediaIndex, state.upNext[to].mediaIndex) }
    BoxWithConstraints(Modifier.fillMaxSize().background(OffstreamColors.Surface)) {
        val side = sideRoom(maxWidth, MAX_PLAYER_WIDTH)
        val controls = remember { mutableIntStateOf(0) }
        val screenReader = rememberScreenReader()
        LazyColumn(
            Modifier.fillMaxSize().endAbove(controls, screenReader).statusBarsPadding().sideInsets(), listState,
            contentPadding = PaddingValues(start = side, end = side, bottom = if (screenReader) 8.dp else 140.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    OffstreamIconButton(Icons.Rounded.KeyboardArrowDown, "Close queue", onClose, tint = OffstreamColors.Text, iconSize = 30.dp)
                    Text("Queue", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).semantics { heading() })
                    Spacer(Modifier.size(48.dp))
                }
            }
            val current = state.current
            if (current != null) {
                item { SectionHeader("Now playing", Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = 8.dp), large = false) }
                item { TrackRow(current, onClick = actions.togglePlay, subtitle = current.queueSubtitle(), isCurrent = true, isPlaying = state.isPlaying) }
            }
            if (state.upNext.isNotEmpty()) {
                item {
                    Column(Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = 20.dp)) {
                        SectionHeader(if (state.contextTitle.isEmpty()) "Next" else "Next from: ${state.contextTitle}", large = false)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OffstreamButton("Save as playlist", onSaveAsPlaylist, variant = ButtonVariant.Outline, size = ButtonSize.Small, borderColor = OffstreamColors.Outline)
                            OffstreamButton("Clear queue", onClear, variant = ButtonVariant.Outline, size = ButtonSize.Small, borderColor = OffstreamColors.Outline)
                        }
                    }
                }
                items(reorder.order, key = { it.key }) { queued ->
                    val remove = { onRemove(queued.mediaIndex) }
                    val actions = listOf(CustomAccessibilityAction("Remove from queue") { remove(); true })
                    RemovableRow(remove, Modifier.reorderable(reorder, queued.key, enabled = !state.shuffle, actions)) {
                        TrackRow(
                            queued.track, onClick = { onSkipTo(queued.mediaIndex) }, subtitle = queued.track.queueSubtitle(),
                            trailing = if (state.shuffle) null else {
                                { DragHandle(reorder, queued.key) }
                            },
                        )
                    }
                }
            } else {
                item {
                    Text(
                        "Nothing queued after this.", style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted,
                        modifier = Modifier.padding(Spacing.screen),
                    )
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { controls.intValue = it.height }
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to OffstreamColors.Surface.copy(alpha = 0f), 0.3f to OffstreamColors.Surface))
                .navigationBarsPadding()
                .sideInsets()
                .padding(start = side + 40.dp, end = side + 40.dp, top = 24.dp, bottom = 12.dp),
        ) {
            TransportControls(
                isPlaying = state.isPlaying, shuffle = state.shuffle, repeat = state.repeat,
                onTogglePlay = actions.togglePlay, onPrevious = actions.previous, onNext = actions.next,
                onToggleShuffle = actions.toggleShuffle, onCycleRepeat = actions.cycleRepeat, playSize = 60.dp,
            )
        }
    }
}

/** With a [screenReader] the list ends above the [controls] instead of running on behind them, as in ShellPage. */
@Composable
internal fun Modifier.endAbove(controls: IntState, screenReader: Boolean): Modifier =
    if (screenReader) padding(bottom = with(LocalDensity.current) { controls.intValue.toDp() }) else this

/** The same song can be queued twice, so the id alone isn't enough. */
private val QueuedTrack.key get() = "$mediaIndex-${track.id}"

private fun Track.queueSubtitle() = if (isVideo && durationMs > 0) "${durationMs.formatDuration()} · $artistNames" else artistNames

/** Swiping left uncovers a bin, and past half the row removes it. */
@Composable
private fun RemovableRow(onRemove: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state,
        backgroundContent = {
            Box(Modifier.fillMaxSize().background(OffstreamColors.Ember.shade(0.62f)).padding(end = 20.dp), contentAlignment = Alignment.CenterEnd) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = OffstreamColors.Text)
            }
        },
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        onDismiss = {
            onRemove()
            // The same key can come back for the next copy of this song, which must not start out swiped away.
            scope.launch { state.snapTo(SwipeToDismissBoxValue.Settled) }
        },
    ) { Box(Modifier.background(OffstreamColors.Surface)) { content() } }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun QueuePreview() = OffstreamTheme {
    val q = PreviewData.repository.allTracks.take(6)
    QueueScreen(
        PlayerState(queue = q, index = 0, upNext = q.drop(1).mapIndexed { i, t -> QueuedTrack(i + 1, t) }, isPlaying = true, contextTitle = "Late Night Drive"),
        PlayerActions(), {}, {}, {}, { _, _ -> }, {}, {},
    )
}
