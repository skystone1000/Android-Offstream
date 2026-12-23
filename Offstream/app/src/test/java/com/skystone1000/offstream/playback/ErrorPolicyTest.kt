package com.skystone1000.offstream.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorPolicyTest {
    @Test fun firstError_withNext_skips() = assertEquals(ErrorAction.SkipToNext, ErrorPolicy.onError(consecutiveErrors = 1, hasNext = true))
    @Test fun secondError_withNext_skips() = assertEquals(ErrorAction.SkipToNext, ErrorPolicy.onError(2, true))
    @Test fun thirdConsecutiveError_stops() = assertEquals(ErrorAction.Stop, ErrorPolicy.onError(3, true))
    @Test fun lastItem_stops() = assertEquals(ErrorAction.Stop, ErrorPolicy.onError(1, false))
}
