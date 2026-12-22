package com.example.musify.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseAccessTest {
    private fun browses(ownApp: Boolean = false, trusted: Boolean = false, car: Boolean = false, nameVerified: Boolean = false) =
        mayBrowse(isOwnApp = ownApp, isTrusted = trusted, isCar = car, isNameVerified = nameVerified)

    @Test fun musifyAndTheSystem_may() {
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

    @Test fun page_isAPartOfTheList() {
        val list = (0 until 25).toList()
        assertTrue(list.page(0, 10) == (0..9).toList())
        assertTrue(list.page(2, 10) == (20..24).toList())
        assertTrue(list.page(3, 10).isEmpty())
        assertTrue(list.page(0, Int.MAX_VALUE) == list)
        assertTrue(list.page(Int.MAX_VALUE, Int.MAX_VALUE).isEmpty())
    }
}
