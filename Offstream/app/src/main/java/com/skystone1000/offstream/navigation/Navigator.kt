package com.skystone1000.offstream.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.skystone1000.offstream.data.model.Track
import kotlinx.serialization.Serializable

/** Every screen of the app, as a Navigation 3 back-stack key. */
@Serializable
sealed interface Route {
    @Serializable data object Home : Route
    @Serializable data object Search : Route
    @Serializable data class SearchResults(val initialQuery: String = "") : Route
    @Serializable data object Videos : Route
    @Serializable data object Library : Route
    @Serializable data class Collection(val id: String) : Route
    @Serializable data class Artist(val id: String) : Route
    @Serializable data class Browse(val kind: BrowseKind) : Route
    @Serializable data object Settings : Route
    @Serializable data object FolderSettings : Route

    // Full-screen routes: no mini player or bottom bar over them.
    @Serializable data object NowPlaying : Route
    @Serializable data object Queue : Route
    @Serializable data object Lyrics : Route

    /** Shows whichever video is current in the queue. */
    @Serializable data object VideoPlayer : Route

    val isFullScreen: Boolean get() = this == NowPlaying || this == Queue || this == Lyrics || this == VideoPlayer
}

/** The kinds of media Browse can list. */
enum class BrowseKind(val label: String) {
    Songs("Songs"), Albums("Albums"), Artists("Artists"), Folders("Folders"), Playlists("Playlists"), Genres("Genres")
}

enum class Tab(val root: Route) { Home(Route.Home), Search(Route.Search), Videos(Route.Videos), Library(Route.Library) }

/**
 * One back stack per bottom-bar tab. Leaving a tab keeps its stack; re-selecting the active tab pops it to
 * its root. Back pops the current stack, then returns to Home, then leaves the app.
 */
class Navigator(tab: Tab = Tab.Home, pages: Map<Tab, List<Route>> = emptyMap()) {
    private val stacks: Map<Tab, SnapshotStateList<Route>> = Tab.entries.associateWith { t ->
        // Whatever was saved, a tab's root is always at the bottom.
        val above = pages[t].orEmpty().let { if (it.firstOrNull() == t.root) it.drop(1) else it }
        mutableStateListOf(t.root).apply { addAll(above) }
    }

    var tab by mutableStateOf(tab)
        private set

    val backStack: List<Route> get() = stacks.getValue(tab)

    fun pagesOf(tab: Tab): List<Route> = stacks.getValue(tab).toList()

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
