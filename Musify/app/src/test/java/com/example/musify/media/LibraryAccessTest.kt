package com.example.musify.media

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryAccessTest {
    /** A scan without access finds only the demo pair, and measuring the saved queue against that would empty it. */
    @Test fun noAccess_returnsNull_andDoesNotScan() = runTest {
        assertNull(awaitLibrary(canRead = false, value = MutableStateFlow("x")) { fail("Scanned without access") })
    }

    @Test fun ready_returnsAtOnce_withoutANewScan() = runTest {
        assertEquals("x", awaitLibrary(canRead = true, value = MutableStateFlow("x")) { fail("Scanned again") })
        assertEquals(0, currentTime)
    }

    @Test fun notReady_startsOneScan_andWaitsForIt() = runTest {
        val library = MutableStateFlow<String?>(null)
        var scans = 0
        val found = awaitLibrary(canRead = true, value = library) {
            scans++
            launch { delay(200); library.value = "x" }
        }
        assertEquals("x", found)
        assertEquals(1, scans)
    }

    @Test fun tooSlow_givesUp() = runTest {
        assertNull(awaitLibrary(canRead = true, value = MutableStateFlow<String?>(null)) {})
        assertEquals(3_000, currentTime)
    }
}
