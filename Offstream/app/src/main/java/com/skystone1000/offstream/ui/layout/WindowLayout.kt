package com.skystone1000.offstream.ui.layout

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.max

/*
 * How the screens arrange themselves, by the size of the window in dp. It's the window's size and not the phone's,
 * because of split screen, foldables and turning the phone.
 */

/** Below this height the window is a phone held sideways, or a low split-screen half. */
const val LOW_WINDOW_DP = 480f

/** The tabs are in a bar on the left instead of the bottom. */
fun usesSideBar(widthDp: Float): Boolean = widthDp >= 600f

/** A player shows its picture beside the controls instead of above them. */
fun isSideBySide(widthDp: Float, heightDp: Float): Boolean = usesSideBar(widthDp) && widthDp > heightDp

/** The width of a cover above the controls, small enough for the play button to be on the screen too. */
fun stackedCoverSize(widthDp: Float, heightDp: Float, fontScale: Float): Float {
    val controls = 400f + 100f * (fontScale - 1f).coerceAtLeast(0f)
    return minOf(widthDp - 48f, heightDp - controls, 560f).coerceAtLeast(160f)
}

/**
 * The width of a cover beside the controls, which need room for their five buttons. [roomDp] is what a window of
 * [widthDp] has left for both.
 */
fun sideCoverSize(widthDp: Float, roomDp: Float): Float = minOf(widthDp * 0.45f, roomDp - 288f).coerceAtLeast(96f)

/** As many columns of [cellDp] as fit into [widthDp], but at least [atLeast]. */
fun columns(widthDp: Float, cellDp: Float, atLeast: Int): Int = max(atLeast, floor(widthDp / cellDp).toInt())

/** The columns of Home's quick picks: fewer with large text, so that a tile has room for a word like "Offstream" beside its picture. */
fun quickPickColumns(widthDp: Float, fontScale: Float): Int {
    val tile = 74f + 66f * fontScale // The picture and the gaps around the title, then the word.
    return columns(widthDp, 300f, 2).coerceAtMost(columns(widthDp - 32f + 8f, tile + 8f, 1)) // The screen's margins, and the gap between tiles.
}

/** The columns of a grid by [columns]. [padding] is what the grid leaves free at its sides, which still counts as width. */
data class FittingColumns(val cell: Dp, val atLeast: Int, val padding: Dp = 0.dp) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = columns((availableSize + padding.roundToPx()).toDp().value, cell.value, atLeast)
        val room = availableSize - spacing * (count - 1)
        return List(count) { room / count + if (it < room % count) 1 else 0 }
    }
}

/** What a list leaves free at each side to keep its rows at most [max] wide and centered. */
fun sideRoom(width: Dp, max: Dp): Dp = ((width - max) / 2).coerceAtLeast(0.dp)

/** Keeps content clear of a camera cutout or Android's buttons at the sides. Backgrounds go without, to reach the edge. */
@Composable
fun Modifier.sideInsets(): Modifier = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
