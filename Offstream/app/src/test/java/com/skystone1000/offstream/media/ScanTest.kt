package com.skystone1000.offstream.media

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class ScanTest {
    @Test fun failedScan_keepsWhatWasThere() = runTest { assertEquals("old", scanOr("old") { throw IllegalStateException("Volume external not found") }) }

    @Test fun goodScan_replacesIt() = runTest { assertEquals("new", scanOr("old") { "new" }) }

    @Test fun cancelling_isNotAFailure() = runTest {
        try { scanOr("old") { throw CancellationException() }; fail() } catch (_: CancellationException) { }
    }
}
