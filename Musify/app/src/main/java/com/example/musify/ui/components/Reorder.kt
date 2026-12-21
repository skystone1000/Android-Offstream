package com.example.musify.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.customActions
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.musify.ui.theme.MusifyColors
import kotlinx.coroutines.flow.first

/**
 * Drag-to-reorder for a LazyColumn. While a row is dragged only [order] changes; the real move is reported once,
 * when the row is dropped.
 */
@Stable
class ReorderState<T>(private val list: LazyListState, private val key: (T) -> Any, private val onMoved: (from: Int, to: Int) -> Unit) {
    private var source: List<T> = emptyList()

    /** The items in the order to draw them. */
    var order by mutableStateOf<List<T>>(emptyList())
        private set

    var draggedKey by mutableStateOf<Any?>(null)
        private set

    /** Where the dragged row's top edge is, in list coordinates. */
    private var top by mutableFloatStateOf(0f)

    /** The dragged row's place in the layout when it was last swapped; the next swap waits for a new layout. */
    private var swappedAt: Int? = null

    internal fun update(items: List<T>) {
        if (items == source) return
        source = items
        if (draggedKey == null) order = items
    }

    private fun placeOf(key: Any) = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    internal fun start(itemKey: Any) {
        top = (placeOf(itemKey) ?: return).offset.toFloat()
        swappedAt = null
        draggedKey = itemKey
    }

    internal fun drag(dy: Float) {
        top += dy
        swapIfNeeded()
    }

    internal fun swapIfNeeded() {
        val dragged = placeOf(draggedKey ?: return) ?: return
        if (dragged.offset == swappedAt) return
        swappedAt = null
        val center = top + dragged.size / 2f
        val target = list.layoutInfo.visibleItemsInfo.firstOrNull {
            it.key != dragged.key && center >= it.offset && center < it.offset + it.size && indexOf(it.key) >= 0
        } ?: return
        val from = indexOf(dragged.key)
        val to = indexOf(target.key)
        if (from < 0) return
        swappedAt = dragged.offset
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        // Without this the list keeps its first row in view, and scrolls along when that is the one that moved.
        list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
    }

    internal fun end() {
        val dragged = draggedKey ?: return
        draggedKey = null
        val from = source.indexOfFirst { key(it) == dragged }
        val to = indexOf(dragged)
        if (from >= 0 && to >= 0 && from != to && order.size == source.size) onMoved(from, to) else order = source
    }

    /** How far to scroll this frame while the row is held at an edge of the list. */
    internal fun edgeScroll(): Float {
        val size = placeOf(draggedKey ?: return 0f)?.size ?: return 0f
        val viewport = list.layoutInfo.viewportStartOffset + size..list.layoutInfo.viewportEndOffset - list.layoutInfo.afterContentPadding - size
        return when {
            top < viewport.first -> (top - viewport.first).coerceAtLeast(-MAX_SCROLL)
            top + size > viewport.last -> (top + size - viewport.last).coerceAtMost(MAX_SCROLL)
            else -> 0f
        } / 4
    }

    internal suspend fun scroll(by: Float) = list.scrollBy(by)

    internal fun translation(itemKey: Any): Float = if (itemKey == draggedKey) placeOf(itemKey)?.let { top - it.offset } ?: 0f else 0f

    internal fun move(itemKey: Any, by: Int): Boolean {
        val from = indexOf(itemKey)
        if (from < 0 || from + by !in order.indices) return false
        onMoved(from, from + by)
        return true
    }

    private fun indexOf(itemKey: Any) = order.indexOfFirst { key(it) == itemKey }

    private companion object {
        const val MAX_SCROLL = 60f
    }
}

@Composable
fun <T> rememberReorderState(list: LazyListState, items: List<T>, key: (T) -> Any, onMoved: (from: Int, to: Int) -> Unit): ReorderState<T> {
    val moved by rememberUpdatedState(onMoved)
    val state = remember(list) { ReorderState(list, key) { from, to -> moved(from, to) } }
    state.update(items)
    LaunchedEffect(state, state.draggedKey) {
        while (state.draggedKey != null) {
            withFrameNanos {}
            val by = state.edgeScroll()
            if (by != 0f) {
                state.scroll(by)
                state.swapIfNeeded()
            }
        }
    }
    return state
}

/**
 * Put on the whole row: lifts it while it is dragged, and gives TalkBack "Move up" and "Move down". Other
 * [actions] of the row go in here too, because a row has only one list of them.
 */
fun Modifier.reorderable(
    state: ReorderState<*>, key: Any, enabled: Boolean = true, actions: List<CustomAccessibilityAction> = emptyList(),
): Modifier = this
    .zIndex(if (state.draggedKey == key) 1f else 0f)
    .graphicsLayer { translationY = state.translation(key) }
    .then(if (state.draggedKey == key) Modifier.background(MusifyColors.SurfaceRaised) else Modifier)
    .semantics {
        customActions = actions + if (!enabled) emptyList() else listOf(
            CustomAccessibilityAction("Move up") { state.move(key, -1) },
            CustomAccessibilityAction("Move down") { state.move(key, 1) },
        )
    }

/** The handle that starts dragging the row with [key]. */
@Composable
fun DragHandle(state: ReorderState<*>, key: Any, modifier: Modifier = Modifier) {
    Box(
        modifier.size(48.dp).pointerInput(state, key) {
            detectVerticalDragGestures(
                onDragStart = { state.start(key) }, onDragEnd = { state.end() }, onDragCancel = { state.end() },
            ) { change, dy ->
                change.consume()
                state.drag(dy)
            }
        },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Rounded.DragHandle, contentDescription = "Drag to reorder", tint = MusifyColors.TextMuted) }
}
