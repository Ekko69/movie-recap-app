package com.threepointogames.movierecap.util

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The single answer to "should this user see ads right now?".
 *
 * Ad-free = the lifetime Remove Ads purchase, OR an unexpired rewarded ad-free pass (watch one
 * rewarded ad → no interstitials, banners, unlock gates or app-open ads for
 * Remote Config reward_adfree_hours). Every ad-display decision goes through [isAdFreeNow];
 * [PurchaseManager.isAdFree] is only read directly where the *purchase* itself matters
 * (e.g. the Remove Ads dialog's thank-you state).
 *
 * Compose observes both inputs (purchase flag and pass expiry are snapshot state), so
 * granting a pass hides banners immediately. Expiry by the clock is picked up at the next
 * recomposition or ad decision, not instantly.
 */
object AdsPolicy {

    /** Upper bound on a believable pass; anything further out means the clock was turned back. */
    const val MAX_PASS_DURATION_MS = 31L * 24 * 60 * 60 * 1000

    /** Pure rule, unit-tested: purchase wins; otherwise the pass must be active now. */
    fun isAdFree(purchased: Boolean, passExpiresAtMs: Long, nowMs: Long): Boolean =
        purchased || isPassActive(passExpiresAtMs, nowMs)

    fun isPassActive(passExpiresAtMs: Long, nowMs: Long): Boolean =
        passExpiresAtMs > nowMs && passExpiresAtMs - nowMs <= MAX_PASS_DURATION_MS

    fun passRemainingMs(passExpiresAtMs: Long, nowMs: Long): Long =
        if (isPassActive(passExpiresAtMs, nowMs)) passExpiresAtMs - nowMs else 0L

    /** A new pass runs [hours] from now, never shortening one that is already active. */
    fun passExpiryAfterGrant(currentExpiresAtMs: Long, nowMs: Long, hours: Long): Long {
        val fresh = nowMs + hours * 60 * 60 * 1000
        return if (isPassActive(currentExpiresAtMs, nowMs)) maxOf(currentExpiresAtMs, fresh) else fresh
    }

    fun isAdFreeNow(): Boolean =
        isAdFree(PurchaseManager.isAdFree, AdFreePassManager.expiresAtMs, System.currentTimeMillis())
}

/** Persists the rewarded ad-free pass expiry. Initialize from Application.onCreate. */
object AdFreePassManager {
    private const val TAG = "AdFreePass"
    private const val PREF_NAME = "adfree_pass_prefs"
    private const val KEY_EXPIRES_AT = "expires_at_ms"

    private var appContext: Context? = null

    /** Epoch ms when the pass ends; 0 = never granted. Observed by Compose. */
    var expiresAtMs by mutableStateOf(0L)
        private set

    fun initialize(context: Context) {
        appContext = context.applicationContext
        expiresAtMs = prefs(context).getLong(KEY_EXPIRES_AT, 0L)
    }

    fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        AdsPolicy.isPassActive(expiresAtMs, nowMs)

    fun remainingMs(nowMs: Long = System.currentTimeMillis()): Long =
        AdsPolicy.passRemainingMs(expiresAtMs, nowMs)

    /** Grants (or extends) the pass for [hours]. Called when the rewarded ad pays out. */
    fun grant(context: Context, hours: Long) {
        val now = System.currentTimeMillis()
        val expiry = AdsPolicy.passExpiryAfterGrant(expiresAtMs, now, hours)
        expiresAtMs = expiry
        prefs(context).edit().putLong(KEY_EXPIRES_AT, expiry).apply()
        Log.d(TAG, "Ad-free pass granted for ${hours}h, until $expiry")
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
}
