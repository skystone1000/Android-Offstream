package com.example.musify.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList

/** Every screen of the app, as a Navigation 3 back-stack key. */
sealed interface Route {
    data object Home : Route
    data object Search : Route
    data class SearchResults(val initialQuery: String = "") : Route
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
    data object Video : Route

    val isFullScreen: Boolean get() = this == NowPlaying || this == Queue || this == Lyrics || this == Video
}

/** The kinds of media Browse can list. */
enum class BrowseKind(val label: String) {
    Songs("Songs"), Albums("Albums"), Artists("Artists"), Folders("Folders"), Playlists("Playlists"), Videos("Videos")
}

enum class Tab(val root: Route) { Home(Route.Home), Search(Route.Search), Library(Route.Library) }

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
