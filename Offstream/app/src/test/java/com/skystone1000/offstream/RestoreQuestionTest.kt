package com.skystone1000.offstream

import com.skystone1000.offstream.userdata.RestoreSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class RestoreQuestionTest {
    private val keeps = "What you have now stays. Only your settings are replaced."

    @Test fun saysWhatIsInIt() = assertEquals(
        "From 23 December 2026: 4 playlists and 120 liked.\n\n3 songs aren’t on this phone yet. They show up once you copy them.\n\n$keeps",
        restoreText("23 December 2026", RestoreSummary(playlists = 4, liked = 120, missing = 3)),
    )

    @Test fun nothingMissing_isNotMentioned() =
        assertEquals("From today: 1 playlist and 1 liked.\n\n$keeps", restoreText("today", RestoreSummary(1, 1, 0)))

    @Test fun onlyNamesWhatThereIs() {
        assertEquals("From today: 2 playlists.\n\n$keeps", restoreText("today", RestoreSummary(2, 0, 0)))
        assertEquals("From today: 5 liked.\n\n$keeps", restoreText("today", RestoreSummary(0, 5, 0)))
        assertEquals("From today, without playlists or likes.\n\n$keeps", restoreText("today", RestoreSummary(0, 0, 0)))
    }

    @Test fun oneMissingVideo() =
        assertEquals("From today: 1 liked.\n\n1 video isn’t on this phone yet. It shows up once you copy it.\n\n$keeps", restoreText("today", RestoreSummary(0, 1, 1, missingVideos = 1)))
}
