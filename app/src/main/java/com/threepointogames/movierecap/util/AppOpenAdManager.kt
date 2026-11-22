package com.threepointogames.movierecap.util

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import com.threepointogames.movierecap.BuildConfig
import com.threepointogames.movierecap.MainActivity

/**
 * App-open ad shown when the user brings the app back from the background.
 *
 * Off by default (Remote Config app_open_enabled = false, app_open_ad_unit_id = ""). When on,
 * it shows only if every rule in [AppOpenRules.blockReason] passes: consent allows ads, the
 * user is not ad-free (purchase or pass), the new-user grace videos are used up, enough
 * time has passed since the last one, no video is on screen, no other full-screen ad or
 * purchase flow is in progress/just finished, and this is a return to the app rather than
 * a cold launch. Loaded ads are discarded after 4 hours (AdMob's expiry for app-open ads).
 *
 * Debug builds fall back to Google's test app-open unit when the Remote Config id is empty.
 */
object AppOpenAdManager : DefaultLifecycleObserver, Application.ActivityLifecycleCallbacks {
    private const val TAG = "AppOpenAd"
    const val TEST_AD_UNIT_ID = "ca-app-pub-3940256099942544/9257395921"
    private const val PREF_NAME = "app_open_ad_prefs"
    private const val KEY_LAST_SHOWN_AT = "last_shown_at_ms"

    private lateinit var appContext: Context
    private var currentActivity: Activity? = null

    private var appOpenAd: AppOpenAd? = null
    private var loadedAtMs = 0L
    private var isLoading = false
    private var isShowing = false

    /** False until the process' first ON_START (the cold launch) has passed. */
    private var hasStartedBefore = false

    // Signals from the rest of the app.
    private var videoHolders = 0
    private var otherFullScreenAdShowing = false
    private var otherFullScreenAdEndedAtMs = 0L
    private var purchaseFlowStartedAtMs = 0L

    fun initialize(application: Application) {
        appContext = application.applicationContext
        application.registerActivityLifecycleCallbacks(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    /** DetailScreen: a video player is on screen (inline or fullscreen). Balanced calls. */
    fun setVideoOnScreen(onScreen: Boolean) {
        videoHolders = (videoHolders + if (onScreen) 1 else -1).coerceAtLeast(0)
    }

    /** AdManager: an interstitial/rewarded started (true) or ended (false). */
    fun setOtherFullScreenAdShowing(showing: Boolean) {
        otherFullScreenAdShowing = showing
        if (!showing) otherFullScreenAdEndedAtMs = System.currentTimeMillis()
    }

    /** PurchaseManager: a Play purchase sheet is being launched. */
    fun notePurchaseFlowStarted() {
        purchaseFlowStartedAtMs = System.currentTimeMillis()
    }

    private val adUnitId: String
        get() = RemoteConfigManager.appOpenAdUnitId.ifEmpty { if (BuildConfig.DEBUG) TEST_AD_UNIT_ID else "" }

    private fun lastShownAtMs(): Long =
        appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getLong(KEY_LAST_SHOWN_AT, 0L)

    private fun inputs(now: Long, coldStart: Boolean) = AppOpenRules.Inputs(
        enabled = RemoteConfigManager.appOpenEnabled,
        adUnitId = adUnitId,
        canRequestAds = ConsentManager.canRequestAds,
        adFree = AdsPolicy.isAdFreeNow(),
        inNewUserGrace = AdGateManager.isInGracePeriod(appContext),
        nowMs = now,
        lastShownAtMs = lastShownAtMs(),
        minIntervalMin = RemoteConfigManager.appOpenMinIntervalMin,
        coldStart = coldStart,
        videoOnScreen = videoHolders > 0,
        otherFullScreenAdShowing = otherFullScreenAdShowing || isShowing,
        otherFullScreenAdEndedAtMs = otherFullScreenAdEndedAtMs,
        purchaseFlowStartedAtMs = purchaseFlowStartedAtMs,
        foregroundIsMainActivity = currentActivity is MainActivity,
    )

    override fun onStart(owner: LifecycleOwner) {
        val coldStart = !hasStartedBefore
        hasStartedBefore = true
        val now = System.currentTimeMillis()
        val blocked = AppOpenRules.blockReason(inputs(now, coldStart))
        val activity = currentActivity
        when {
            blocked != null -> Log.d(TAG, "Not showing: $blocked")
            !isAdAvailable(now) -> Log.d(TAG, "Not showing: no loaded ad")
            activity == null -> Log.d(TAG, "Not showing: no activity")
            else -> {
                show(activity)
                return
            }
        }
        loadIfUseful()
    }

    override fun onStop(owner: LifecycleOwner) {
        // Preload while in the background so an ad is ready on return.
        loadIfUseful()
    }

    private fun isAdAvailable(now: Long): Boolean =
        appOpenAd != null && !AppOpenRules.isExpired(loadedAtMs, now)

    private fun loadIfUseful() {
        val now = System.currentTimeMillis()
        if (appOpenAd != null && AppOpenRules.isExpired(loadedAtMs, now)) {
            Log.d(TAG, "Discarding expired app-open ad")
            appOpenAd = null
        }
        if (isLoading || appOpenAd != null) return
        if (!AppOpenRules.isLoadWorthwhile(inputs(now, coldStart = false))) return
        isLoading = true
        Log.d(TAG, "Loading app-open ad ($adUnitId)")
        AppOpenAd.load(appContext, adUnitId, AdRequest.Builder().build(), object : AppOpenAd.AppOpenAdLoadCallback() {
            override fun onAdLoaded(ad: AppOpenAd) {
                Log.d(TAG, "App-open ad loaded")
                appOpenAd = ad
                loadedAtMs = System.currentTimeMillis()
                isLoading = false
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                Log.d(TAG, "App-open ad failed to load: ${error.code} ${error.message}")
                isLoading = false
            }
        })
    }

    private fun show(activity: Activity) {
        val ad = appOpenAd ?: return
        isShowing = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "App-open ad showed")
                appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
                    .putLong(KEY_LAST_SHOWN_AT, System.currentTimeMillis()).apply()
                AnalyticsManager.logAppOpenAdShown()
            }

            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "App-open ad dismissed")
                appOpenAd = null
                isShowing = false
                loadIfUseful()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.d(TAG, "App-open ad failed to show: ${error.message}")
                appOpenAd = null
                isShowing = false
                loadIfUseful()
            }
        }
        Log.d(TAG, "Showing app-open ad")
        ad.show(activity)
    }

    // ActivityLifecycleCallbacks: track the foreground activity (ours, or an ad/billing one).
    override fun onActivityStarted(activity: Activity) { currentActivity = activity }
    override fun onActivityResumed(activity: Activity) { currentActivity = activity }
    override fun onActivityDestroyed(activity: Activity) {
        if (currentActivity === activity) currentActivity = null
    }
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
}

/** Pure eligibility rules for the app-open ad, unit-tested in AppOpenRulesTest. */
object AppOpenRules {
    const val AD_MAX_AGE_MS = 4L * 60 * 60 * 1000
    /** Returning within this window after another full-screen ad ended doesn't count as an app open. */
    const val AFTER_OTHER_AD_COOLDOWN_MS = 30_000L
    /** A purchase sheet (incl. adding a payment method) can keep the user away this long. */
    const val AFTER_PURCHASE_FLOW_COOLDOWN_MS = 10L * 60 * 1000

    data class Inputs(
        val enabled: Boolean,
        val adUnitId: String,
        val canRequestAds: Boolean,
        val adFree: Boolean,
        val inNewUserGrace: Boolean,
        val nowMs: Long,
        val lastShownAtMs: Long,
        val minIntervalMin: Long,
        val coldStart: Boolean,
        val videoOnScreen: Boolean,
        val otherFullScreenAdShowing: Boolean,
        val otherFullScreenAdEndedAtMs: Long,
        val purchaseFlowStartedAtMs: Long,
        val foregroundIsMainActivity: Boolean,
    )

    /** Why the ad must not show now, or null if it may. */
    fun blockReason(i: Inputs): String? = when {
        !i.enabled -> "disabled (app_open_enabled=false)"
        i.adUnitId.isBlank() -> "no ad unit id"
        !i.canRequestAds -> "no ad consent"
        i.adFree -> "user is ad-free"
        i.inNewUserGrace -> "new-user grace period"
        i.coldStart -> "cold start"
        i.lastShownAtMs > 0 && i.nowMs - i.lastShownAtMs < i.minIntervalMin * 60_000 -> "min interval not reached"
        i.videoOnScreen -> "video on screen"
        i.otherFullScreenAdShowing -> "another full-screen ad is showing"
        i.otherFullScreenAdEndedAtMs > 0 &&
            i.nowMs - i.otherFullScreenAdEndedAtMs < AFTER_OTHER_AD_COOLDOWN_MS -> "returning from another full-screen ad"
        i.purchaseFlowStartedAtMs > 0 &&
            i.nowMs - i.purchaseFlowStartedAtMs < AFTER_PURCHASE_FLOW_COOLDOWN_MS -> "returning from a purchase flow"
        !i.foregroundIsMainActivity -> "foreground is not the main screen"
        else -> null
    }

    /** Loading costs a request; only do it if the ad could ever show for this user now. */
    fun isLoadWorthwhile(i: Inputs): Boolean =
        i.enabled && i.adUnitId.isNotBlank() && i.canRequestAds && !i.adFree && !i.inNewUserGrace

    fun isExpired(loadedAtMs: Long, nowMs: Long): Boolean = nowMs - loadedAtMs >= AD_MAX_AGE_MS
}
