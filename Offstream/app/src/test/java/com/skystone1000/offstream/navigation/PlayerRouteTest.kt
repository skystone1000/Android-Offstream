package com.skystone1000.offstream.navigation

import com.skystone1000.offstream.media.index
import com.skystone1000.offstream.media.row
import com.skystone1000.offstream.media.videoRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerRouteTest {
    private val library = index(row(id = 1), videos = listOf(videoRow(id = 1)))
    private val song = library.track("t1")
    private val video = library.track("v1")

    @Test fun videoPlayer_songStarts_goesToNowPlaying() = assertEquals(Route.NowPlaying, playerRouteFor(Route.VideoPlayer, song, inPip = false))
    @Test fun nowPlaying_videoStarts_goesToVideoPlayer() = assertEquals(Route.VideoPlayer, playerRouteFor(Route.NowPlaying, video, false))
    @Test fun lyrics_videoStarts_goesToVideoPlayer() = assertEquals(Route.VideoPlayer, playerRouteFor(Route.Lyrics, video, false))
    @Test fun matchingScreens_stay() {
        assertNull(playerRouteFor(Route.VideoPlayer, video, false))
        assertNull(playerRouteFor(Route.NowPlaying, song, false))
    }
    @Test fun queueScreen_stays() { for (t in listOf(song, video)) assertNull(playerRouteFor(Route.Queue, t, false)) }
    @Test fun otherScreens_stay() { for (t in listOf(song, video)) assertNull(playerRouteFor(Route.Home, t, false)) }
    @Test fun inPip_stays() = assertNull(playerRouteFor(Route.VideoPlayer, song, inPip = true))
    @Test fun nothingPlaying_stays() = assertNull(playerRouteFor(Route.VideoPlayer, null, false))
}
