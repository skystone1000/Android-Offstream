package com.skystone1000.offstream.ui.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowLayoutTest {
    @Test fun sideBar_isForWideWindows() {
        listOf(320f, 411f, 599f).forEach { assertFalse("$it", usesSideBar(it)) }
        listOf(600f, 673f, 844f, 1280f).forEach { assertTrue("$it", usesSideBar(it)) }
    }

    @Test fun sideBySide_needsWidth_andMoreWidthThanHeight() {
        listOf(844f to 390f, 1280f to 800f).forEach { (w, h) -> assertTrue("$w x $h", isSideBySide(w, h)) }
        listOf(390f to 844f, 673f to 841f, 800f to 1280f, 411f to 400f).forEach { (w, h) -> assertFalse("$w x $h", isSideBySide(w, h)) }
    }

    @Test fun stackedCover_leavesRoomForTheControls() {
        assertEquals(342f, stackedCoverSize(390f, 844f, 1f))
        assertEquals(342f, stackedCoverSize(390f, 844f, 2f))
        assertEquals(441f, stackedCoverSize(673f, 841f, 1f))
        assertEquals(240f, stackedCoverSize(360f, 640f, 1f))
        assertEquals(560f, stackedCoverSize(800f, 1280f, 1f))
        assertEquals(160f, stackedCoverSize(411f, 400f, 1f))
    }

    @Test fun coverBesideTheControls_leavesRoomForFiveButtons() {
        // The width of the window, what is left of it for both, and the cover.
        assertEquals(576f, sideCoverSize(1280f, 1096f)) // Any more would dwarf the controls.
        assertEquals(224f, sideCoverSize(640f, 512f))
        assertEquals(176f, sideCoverSize(640f, 464f)) // Android's buttons at the side.
        assertEquals(328f, sideCoverSize(800f, 616f))
        assertEquals(96f, sideCoverSize(600f, 300f))
    }

    @Test fun columns_areAsManyAsFit_butAtLeastTheUsualNumber() {
        assertEquals(3, columns(390f, 130f, 3))
        assertEquals(3, columns(320f, 130f, 3))
        assertEquals(9, columns(1200f, 130f, 3))
        assertEquals(2, columns(390f, 240f, 2))
        assertEquals(5, columns(1200f, 240f, 2))
        assertEquals(1, columns(764f, 420f, 1))
    }
}
