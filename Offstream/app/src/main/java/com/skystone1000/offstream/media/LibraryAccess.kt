package com.skystone1000.offstream.media

import com.skystone1000.offstream.AppContainer
import com.skystone1000.offstream.data.LocalMusicRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The library for a caller that can't wait for the app to be opened: a headset button, the car, the widget. Null
 * without media access, or when it takes too long.
 */
suspend fun AppContainer.readyRepository(): LocalMusicRepository? = awaitLibrary(canReadMedia(), repository) {
    // The repository also starts out empty when the library is ready but nobody has looked at it yet.
    if (library.index.value == null) library.start()
}

/** The first [value] there is. [start] is called once if there is none yet. */
suspend fun <T : Any> awaitLibrary(canRead: Boolean, value: Flow<T?>, timeoutMs: Long = 3_000, start: () -> Unit): T? {
    if (!canRead) return null
    return withTimeoutOrNull(timeoutMs) {
        var started = false
        value.first { current ->
            if (current == null && !started) {
                started = true
                start()
            }
            current != null
        }
    }
}

/** Every value after the one there is now, so also the first one if there is none yet. */
fun <T : Any> StateFlow<T?>.changes(): Flow<T> {
    val now = value
    return filterNotNull().dropWhile { it === now }
}

/** Whether a play button would do anything while the app is closed. */
suspend fun AppContainer.hasSomethingToPlay(): Boolean {
    if (nowPlaying.value != null) return true
    readyRepository() // Without it, lastSession() doesn't know which files are gone.
    val session = lastSession() ?: return false
    return canPlay(session.items[session.index].id)
}
