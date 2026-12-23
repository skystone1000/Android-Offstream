package com.skystone1000.offstream.navigation

import android.util.Log
import androidx.compose.runtime.saveable.Saver
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Where the user is: the open tab, and the pages of every tab. */
@Serializable
data class NavigatorState(val tab: Tab, val stacks: Map<Tab, List<Route>>)

fun Navigator.save() = NavigatorState(tab, Tab.entries.associateWith(::pagesOf))

/** Full-screen players stay closed: their queue comes back paused, in the mini player. */
fun NavigatorState.restore() = Navigator(tab, stacks.mapValues { (_, pages) -> pages.filterNot { it.isFullScreen } })

fun Navigator.encode(): String = Json.encodeToString(save())

/** The saved place, or Home when it can't be read, as after an update that changed the pages. */
fun decodeNavigator(json: String): Navigator = try {
    Json.decodeFromString<NavigatorState>(json).restore()
} catch (e: IllegalArgumentException) { // SerializationException is one too.
    Log.w("NavigatorState", "Starting at Home", e)
    Navigator()
}

/** Brings the user back to the same page after Android closed the app in the background. */
val NavigatorSaver: Saver<Navigator, String> = Saver(save = { it.encode() }, restore = ::decodeNavigator)
