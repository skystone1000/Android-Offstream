package com.skystone1000.offstream.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseAccessTest {
    private fun browses(ownApp: Boolean = false, trusted: Boolean = false, car: Boolean = false, nameVerified: Boolean = false) =
        mayBrowse(isOwnApp = ownApp, isTrusted = trusted, isCar = car, isNameVerified = nameVerified)

    @Test fun offstreamAndTheSystem_may() {
        assertTrue(browses(ownApp = true))
        assertTrue(browses(trusted = true))
    }

    @Test fun theCar_may_whenItReallyIsTheCar() {
        assertTrue(browses(car = true, nameVerified = true))
        assertFalse(browses(car = true, nameVerified = false))
    }

    @Test fun anyOtherApp_mayNot() {
        assertFalse(browses())
        assertFalse(browses(nameVerified = true))
    }

    @Test fun aName_isVerified_whenAndroidSaysTheAppRunsUnderThatUid() {
        assertTrue(nameBelongsTo("car", listOf("other", "car")))
        assertFalse(nameBelongsTo("car", listOf("other")))
        assertFalse(nameBelongsTo("car", null)) // Android 8 doesn't tell who is asking.
    }

    /** Every accepted app can read the queue, and what an assistant asks for can be the whole library. */
    @Test fun aStranger_isTurnedAway_butNotTheSystemsOldInterface() {
        assertEquals(ControllerAccess.Full, controllerAccess(mayBrowse = true, isLegacy = false))
        assertEquals(ControllerAccess.Full, controllerAccess(mayBrowse = true, isLegacy = true))
        assertEquals(ControllerAccess.None, controllerAccess(mayBrowse = false, isLegacy = false))
        assertEquals(ControllerAccess.ButtonsOnly, controllerAccess(mayBrowse = false, isLegacy = true))
    }

    @Test fun page_isAPartOfTheList() {
        val list = (0 until 25).toList()
        assertTrue(list.page(0, 10) == (0..9).toList())
        assertTrue(list.page(2, 10) == (20..24).toList())
        assertTrue(list.page(3, 10).isEmpty())
        assertTrue(list.page(0, Int.MAX_VALUE) == list)
        assertTrue(list.page(Int.MAX_VALUE, Int.MAX_VALUE).isEmpty())
    }
}
