package com.example.musify.navigation

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.example.musify.data.model.Track

/** Every screen of the app, as a Navigation 3 back-stack key. */
sealed interface Route {
    data object Home : Route
    data object Search : Route
    data class SearchResults(val initialQuery: String = "") : Route
    data object Videos : Route
    data object Library : Route
    data class Collection(val id: String) : Route
    data class Artist(val id: String) : Route
    data class Browse(val kind: BrowseKind) : Route
    data object Settings : Route
    data object FolderSettings : Route

    // Full-screen routes: no mini player or bottom bar over them.
    data object NowPlaying : Route
    data object Queue : Route
    data object Lyrics : Route

    /** Shows whichever video is current in the queue. */
    data object VideoPlayer : Route

    val isFullScreen: Boolean get() = this == NowPlaying || this == Queue || this == Lyrics || this == VideoPlayer
}

/** The kinds of media Browse can list. */
enum class BrowseKind(val label: String) {
    Songs("Songs"), Albums("Albums"), Artists("Artists"), Folders("Folders"), Playlists("Playlists")
}

enum class Tab(val root: Route) { Home(Route.Home), Search(Route.Search), Videos(Route.Videos), Library(Route.Library) }

/**
 * One back stack per bottom-bar tab. Leaving a tab keeps its stack; re-selecting the active tab pops it to
 * its root. Back pops the current stack, then returns to Home, then leaves the app.
 */
class Navigator {
    private val stacks: Map<Tab, SnapshotStateList<Route>> = Tab.entries.associateWith { mutableStateListOf(it.root) }

    var tab by mutableStateOf(Tab.Home)
        private set

    val backStack: List<Route> get() = stacks.getValue(tab)

    val top: Route get() = backStack.last()

    fun push(route: Route) {
        val stack = stacks.getValue(tab)
        if (stack.last() != route) stack.add(route)
    }

    /** Swaps the top route for [route]. If [route] is right below already, the top one just closes. */
    fun replace(route: Route) {
        val stack = stacks.getValue(tab)
        stack.removeAt(stack.lastIndex)
        if (stack.lastOrNull() != route) stack.add(route)
    }

    /** Returns false when there is nothing left to go back to. */
    fun pop(): Boolean {
        val stack = stacks.getValue(tab)
        return when {
            stack.size > 1 -> { stack.removeAt(stack.lastIndex); true }
            tab != Tab.Home -> { tab = Tab.Home; true }
            else -> false
        }
    }

    fun select(tab: Tab) {
        if (tab == this.tab) {
            val stack = stacks.getValue(tab)
            while (stack.size > 1) stack.removeAt(stack.lastIndex)
        } else {
            this.tab = tab
        }
    }
}

/**
 * Songs play on Now Playing and videos on the video player. When the queue moves from one to the other, this is
 * the screen to change to, or null to stay: other screens never change by themselves, nor does a small window.
 */
fun playerRouteFor(top: Route, current: Track?, inPip: Boolean): Route? = when {
    current == null || inPip -> null
    top == Route.VideoPlayer && !current.isVideo -> Route.NowPlaying
    (top == Route.NowPlaying || top == Route.Lyrics) && current.isVideo -> Route.VideoPlayer
    else -> null
}
