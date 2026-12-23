package com.skystone1000.offstream.widget

import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.playback.startingOverIfFinished
import com.skystone1000.offstream.playback.toRestorable
import com.skystone1000.offstream.userdata.StoredItem
import com.skystone1000.offstream.userdata.StoredSession

/** The player's current item. [isPlaying] stays true while it loads. */
data class NowPlaying(val item: StoredItem, val isPlaying: Boolean)

/** What the home-screen widget shows. [canSkip] is only true while the player is there to do it. */
data class WidgetState(val id: String, val title: String, val artist: String, val artworkUri: String, val isPlaying: Boolean, val canSkip: Boolean)

/** The buttons that need the player to be there. */
enum class WidgetButton { Pause, Previous, Next }

/**
 * [current] is the player's item, or null while the player isn't running. Then the widget shows where [stored], the
 * last queue, would go on. What [inLibrary] knows of the item is newer than what was saved with it. Null means that nothing was played yet.
 */
fun widgetState(current: StoredItem?, isPlaying: Boolean, stored: StoredSession?, inLibrary: (String) -> Track? = { null }): WidgetState? {
    val item = current ?: stored?.run { items.getOrNull(index) ?: items.lastOrNull() } ?: return null
    val track = inLibrary(item.id)
    return WidgetState(item.id, track?.title ?: item.title, track?.artistNames ?: item.artist, track?.artworkUri ?: item.uri, isPlaying = current != null && isPlaying, canSkip = current != null)
}

/** The height the tall layout needs: an 80 dp cover, 48 dp buttons, and the space around them. */
const val TALL_FROM_DP = 160

/** Whether there is room for the tall layout. */
fun isTall(heightDp: Int): Boolean = heightDp >= TALL_FROM_DP

/** The queue where play would go on with it: without the files that are gone, and from the start if it had finished. */
fun StoredSession.goingOn(exists: (String) -> Boolean, durationMs: (String) -> Long): StoredSession? =
    toRestorable(exists)?.startingOverIfFinished(durationMs)?.let { copy(items = it.items, index = it.index, positionMs = it.positionMs) }
