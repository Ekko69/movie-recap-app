package com.threepointogames.movierecap.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdsPolicyTest {
    private val now = 1_700_000_000_000L
    private val hour = 60 * 60 * 1000L

    @Test fun noPurchaseNoPass_showsAds() {
        assertFalse(AdsPolicy.isAdFree(purchased = false, passExpiresAtMs = 0L, nowMs = now))
    }

    @Test fun purchase_isAdFreeRegardlessOfPass() {
        assertTrue(AdsPolicy.isAdFree(true, 0L, now))
        assertTrue(AdsPolicy.isAdFree(true, now - hour, now))
        assertTrue(AdsPolicy.isAdFree(true, now + hour, now))
    }

    @Test fun activePass_isAdFree() {
        assertTrue(AdsPolicy.isAdFree(false, now + 24 * hour, now))
        assertTrue(AdsPolicy.isAdFree(false, now + 1, now))
    }

    @Test fun expiredPass_showsAds() {
        assertFalse(AdsPolicy.isAdFree(false, now, now)) // expiry instant is exclusive
        assertFalse(AdsPolicy.isAdFree(false, now - 1, now))
    }

    @Test fun passImplausiblyFarInFuture_isIgnored() {
        // Clock turned back after the grant: don't honor a "pass" lasting months.
        assertFalse(AdsPolicy.isAdFree(false, now + AdsPolicy.MAX_PASS_DURATION_MS + 1, now))
    }

    @Test fun remaining_isZeroWhenExpired() {
        assertEquals(0L, AdsPolicy.passRemainingMs(now - hour, now))
        assertEquals(2 * hour, AdsPolicy.passRemainingMs(now + 2 * hour, now))
    }

    @Test fun grant_startsFromNowWhenNoActivePass() {
        assertEquals(now + 24 * hour, AdsPolicy.passExpiryAfterGrant(0L, now, 24))
        assertEquals(now + 24 * hour, AdsPolicy.passExpiryAfterGrant(now - hour, now, 24))
    }

    @Test fun grant_neverShortensActivePass() {
        val longer = now + 30 * hour
        assertEquals(longer, AdsPolicy.passExpiryAfterGrant(longer, now, 24))
        assertEquals(now + 24 * hour, AdsPolicy.passExpiryAfterGrant(now + hour, now, 24))
    }
}
