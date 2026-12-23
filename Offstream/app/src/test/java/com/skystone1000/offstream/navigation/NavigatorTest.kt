package com.skystone1000.offstream.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NavigatorTest {
    private val navigator = Navigator()

    @Test fun replace_swapsOnlyTheTop() {
        navigator.push(Route.NowPlaying)
        navigator.replace(Route.VideoPlayer)
        assertEquals(listOf(Route.Home, Route.VideoPlayer), navigator.backStack)
    }

    @Test fun replace_withTheRouteBelow_doesNotStackItTwice() {
        // Now Playing, then Lyrics, and the queue moves on to a video twice.
        navigator.push(Route.VideoPlayer)
        navigator.push(Route.Lyrics)
        navigator.replace(Route.VideoPlayer)
        assertEquals(listOf(Route.Home, Route.VideoPlayer), navigator.backStack)
    }

    @Test fun videosTab_keepsItsOwnStack() {
        navigator.select(Tab.Videos)
        navigator.push(Route.VideoPlayer)
        navigator.select(Tab.Home)
        assertEquals(Route.Home, navigator.top)
        navigator.select(Tab.Videos)
        assertEquals(Route.VideoPlayer, navigator.top)
    }

    @Test fun back_fromATabRoot_goesHome_thenLeaves() {
        navigator.select(Tab.Videos)
        navigator.pop()
        assertEquals(Tab.Home, navigator.tab)
        assertFalse(navigator.pop())
    }
}
