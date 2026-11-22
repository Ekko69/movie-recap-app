package com.threepointogames.movierecap.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppOpenRulesTest {
    private val now = 1_700_000_000_000L
    private val minute = 60_000L

    /** Everything allows the ad; each test flips one input. */
    private val eligible = AppOpenRules.Inputs(
        enabled = true,
        adUnitId = "ca-app-pub-x/1",
        canRequestAds = true,
        adFree = false,
        inNewUserGrace = false,
        nowMs = now,
        lastShownAtMs = 0L,
        minIntervalMin = 240,
        coldStart = false,
        videoOnScreen = false,
        otherFullScreenAdShowing = false,
        otherFullScreenAdEndedAtMs = 0L,
        purchaseFlowStartedAtMs = 0L,
        foregroundIsMainActivity = true,
    )

    private fun blocked(i: AppOpenRules.Inputs) = AppOpenRules.blockReason(i) != null

    @Test fun baseline_isEligible() = assertNull(AppOpenRules.blockReason(eligible))

    @Test fun disabledByRemoteConfig() = assertTrue(blocked(eligible.copy(enabled = false)))
    @Test fun emptyAdUnit() = assertTrue(blocked(eligible.copy(adUnitId = " ")))
    @Test fun noConsent() = assertTrue(blocked(eligible.copy(canRequestAds = false)))
    @Test fun adFreeUser() = assertTrue(blocked(eligible.copy(adFree = true)))
    @Test fun newUserGrace() = assertTrue(blocked(eligible.copy(inNewUserGrace = true)))
    @Test fun coldStart() = assertTrue(blocked(eligible.copy(coldStart = true)))
    @Test fun videoOnScreen() = assertTrue(blocked(eligible.copy(videoOnScreen = true)))
    @Test fun otherAdShowing() = assertTrue(blocked(eligible.copy(otherFullScreenAdShowing = true)))
    @Test fun notMainActivity() = assertTrue(blocked(eligible.copy(foregroundIsMainActivity = false)))

    @Test fun minInterval() {
        assertTrue(blocked(eligible.copy(lastShownAtMs = now - 239 * minute)))
        assertFalse(blocked(eligible.copy(lastShownAtMs = now - 240 * minute)))
        assertFalse(blocked(eligible.copy(lastShownAtMs = now - minute, minIntervalMin = 0)))
    }

    @Test fun returningFromOtherFullScreenAd() {
        assertTrue(blocked(eligible.copy(otherFullScreenAdEndedAtMs = now - 5_000)))
        assertFalse(blocked(eligible.copy(otherFullScreenAdEndedAtMs = now - AppOpenRules.AFTER_OTHER_AD_COOLDOWN_MS)))
    }

    @Test fun returningFromPurchaseFlow() {
        assertTrue(blocked(eligible.copy(purchaseFlowStartedAtMs = now - 2 * minute)))
        assertFalse(blocked(eligible.copy(purchaseFlowStartedAtMs = now - 11 * minute)))
    }

    @Test fun loadWorthwhile_onlyForUsersWhoCouldSeeIt() {
        assertTrue(AppOpenRules.isLoadWorthwhile(eligible))
        // Transient blockers (video, interval, cold start) don't stop preloading...
        assertTrue(AppOpenRules.isLoadWorthwhile(eligible.copy(videoOnScreen = true, coldStart = true)))
        // ...permanent-ish ones do.
        assertFalse(AppOpenRules.isLoadWorthwhile(eligible.copy(adFree = true)))
        assertFalse(AppOpenRules.isLoadWorthwhile(eligible.copy(inNewUserGrace = true)))
        assertFalse(AppOpenRules.isLoadWorthwhile(eligible.copy(enabled = false)))
        assertFalse(AppOpenRules.isLoadWorthwhile(eligible.copy(adUnitId = "")))
    }

    @Test fun loadedAdExpiresAfterFourHours() {
        assertFalse(AppOpenRules.isExpired(now, now + 4 * 60 * minute - 1))
        assertTrue(AppOpenRules.isExpired(now, now + 4 * 60 * minute))
        assertEquals(4L * 60 * 60 * 1000, AppOpenRules.AD_MAX_AGE_MS)
    }
}
