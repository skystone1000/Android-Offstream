package com.skystone1000.offstream.media

import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingActionTest {
    @Test fun firstTime_requests() =
        assertEquals(OnboardingAction.Request, onboardingAction(askedBefore = false, shouldShowRationale = false))
    @Test fun deniedOnce_requestsAgain() =
        assertEquals(OnboardingAction.Request, onboardingAction(askedBefore = true, shouldShowRationale = true))
    @Test fun deniedPermanently_opensSettings() =
        assertEquals(OnboardingAction.OpenSettings, onboardingAction(askedBefore = true, shouldShowRationale = false))
}
