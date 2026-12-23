package com.skystone1000.offstream.ui.screens.video

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TrackLabelTest {
    private val before = Locale.getDefault()
    @Before fun english() = Locale.setDefault(Locale.ENGLISH)
    @After fun restore() = Locale.setDefault(before)

    @Test fun label_preferred() = assertEquals("Director’s cut", trackLabel("en", "Director’s cut", 2, 1))
    @Test fun languageAndStereo() = assertEquals("English · Stereo", trackLabel("en", null, 2, 1))
    @Test fun languageAnd51() = assertEquals("Spanish · 5.1", trackLabel("es", " ", 6, 2))
    @Test fun languageOnly_forSubtitles() = assertEquals("English", trackLabel("en", null, -1, 1))
    @Test fun threeLetterCode() = assertEquals("Spanish", trackLabel("spa", null, -1, 1))
    @Test fun noInfo_numbered() = assertEquals("Track 3", trackLabel(null, null, 0, 3))
    @Test fun undetermined_numbered() = assertEquals("Track 1 · Stereo", trackLabel("und", "", 2, 1))
}
