package com.skystone1000.offstream.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigatorStateTest {
    private fun Navigator.roundTrip() = decodeNavigator(encode())

    @Test fun roundTrip_keepsTabAndPages() {
        val before = Navigator()
        before.push(Route.Collection("al1"))
        before.select(Tab.Library)
        before.push(Route.Artist("ar2"))
        val after = before.roundTrip()
        assertEquals(Tab.Library, after.tab)
        assertEquals(listOf(Route.Library, Route.Artist("ar2")), after.backStack)
        after.select(Tab.Home)
        assertEquals(listOf(Route.Home, Route.Collection("al1")), after.backStack)
    }

    @Test fun restore_dropsFullScreenRoutes() {
        val before = Navigator()
        before.select(Tab.Library)
        listOf(Route.Collection("al1"), Route.NowPlaying, Route.Queue).forEach(before::push)
        assertEquals(listOf(Route.Library, Route.Collection("al1")), before.roundTrip().backStack)
    }

    @Test fun restore_brokenJson_startsAtHome() {
        for (json in listOf("", "{", "[]", """{"tab":"Radio","stacks":{}}""", """{"tab":"Home","stacks":{"Home":[{"type":"gone"}]}}""")) {
            val navigator = decodeNavigator(json)
            assertEquals("for $json", Tab.Home to listOf(Route.Home), navigator.tab to navigator.backStack)
        }
    }

    @Test fun restore_missingOrWrongRoot_isRepaired() {
        val navigator = NavigatorState(Tab.Search, mapOf(Tab.Search to listOf(Route.Collection("al1")), Tab.Home to emptyList())).restore()
        assertEquals(listOf(Route.Search, Route.Collection("al1")), navigator.backStack)
        for (tab in Tab.entries) {
            navigator.select(tab)
            assertEquals(tab.root, navigator.backStack.first())
        }
    }

    @Test fun everyRoute_survivesJson() {
        val pages = listOf(
            Route.Home, Route.Search, Route.SearchResults("ä \"quote\""), Route.Videos, Route.Library, Route.Collection("f:Music/Rock/"),
            Route.Artist("ar1"), Route.Browse(BrowseKind.Genres), Route.Settings, Route.FolderSettings,
        )
        val state = NavigatorState(Tab.Home, mapOf(Tab.Home to pages))
        assertEquals(pages, decodeNavigator(state.restore().encode()).backStack)
    }
}
