package com.threepointogames.movierecap.util

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

object AdManager {
    private const val TAG = "AdManager"
    private const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-2958975586761098/7877855823"
    private const val REWARDED_AD_UNIT_ID = "ca-app-pub-2958975586761098/2868273625"
    
    
    private var interstitialAd: InterstitialAd? = null
    private var isAdLoading = false

    private var rewardedAd: RewardedAd? = null
    private var isRewardedAdLoading = false

    // When the last interstitial was shown (0 = none this process), for the rate limit.
    private var lastInterstitialShownAt = 0L

    fun loadInterstitial(context: Context) {
        if (AdsPolicy.isAdFreeNow()) return
        if (!ConsentManager.canRequestAds) return

        // Prevent multiple simultaneous loads, but allow retry if ad is null
        if (isAdLoading) {
            Log.d(TAG, "Ad is already loading. Skipping request.")
            return
        }
        
        if (interstitialAd != null) {
            Log.d(TAG, "Ad already loaded. Skipping request.")
            return
        }
        
        Log.d(TAG, "Starting ad load request...")
        isAdLoading = true
        val adRequest = AdRequest.Builder().build()
        
        InterstitialAd.load(
            context,
            INTERSTITIAL_AD_UNIT_ID,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.d(TAG, "Ad failed to load: ${adError.message}")
                    interstitialAd = null
                    isAdLoading = false
                }

                override fun onAdLoaded(ad: InterstitialAd) {
                    Log.d(TAG, "Ad loaded successfully.")
                    interstitialAd = ad
                    isAdLoading = false
                }
            }
        )
    }

    /**
     * Rate limit: at least Remote Config interstitial_min_interval_sec (default 30s, the
     * equivalent of the old "2 per 60s" window) between two interstitials.
     */
    private fun canShowAd(): Boolean {
        val minIntervalMs = RemoteConfigManager.interstitialMinIntervalSec * 1000
        val sinceLast = System.currentTimeMillis() - lastInterstitialShownAt
        val allowed = lastInterstitialShownAt == 0L || sinceLast >= minIntervalMs
        if (!allowed) {
            Log.d(TAG, "Rate limit hit: last interstitial ${sinceLast / 1000}s ago (min ${minIntervalMs / 1000}s).")
        }
        return allowed
    }
    
    fun loadRewarded(context: Context) {
        if (AdsPolicy.isAdFreeNow()) return
        if (!ConsentManager.canRequestAds) return
        if (isRewardedAdLoading) return
        if (rewardedAd != null) return

        isRewardedAdLoading = true
        val adRequest = AdRequest.Builder().build()

        RewardedAd.load(
            context,
            REWARDED_AD_UNIT_ID,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.d(TAG, "Rewarded ad failed to load: ${adError.message}")
                    rewardedAd = null
                    isRewardedAdLoading = false
                }

                override fun onAdLoaded(ad: RewardedAd) {
                    Log.d(TAG, "Rewarded ad loaded successfully.")
                    rewardedAd = ad
                    isRewardedAdLoading = false
                }
            }
        )
    }

    fun isRewardedAdReady(): Boolean = rewardedAd != null

    fun showRewarded(
        activity: Activity,
        onRewarded: () -> Unit,
        onDismissed: () -> Unit
    ) {
        if (AdsPolicy.isAdFreeNow()) {
            onRewarded()
            return
        }

        val ad = rewardedAd
        if (ad == null) {
            Log.d(TAG, "showRewarded: Ad not ready. Triggering load.")
            loadRewarded(activity)
            onDismissed()
            return
        }

        var rewardEarned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "Rewarded ad dismissed.")
                AppOpenAdManager.setOtherFullScreenAdShowing(false)
                rewardedAd = null
                loadRewarded(activity)
                if (!rewardEarned) onDismissed()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.d(TAG, "Rewarded ad failed to show: ${adError.message}")
                AppOpenAdManager.setOtherFullScreenAdShowing(false)
                rewardedAd = null
                onDismissed()
            }

            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "Rewarded ad showed fullscreen content.")
                AppOpenAdManager.setOtherFullScreenAdShowing(true)
                rewardedAd = null
            }
        }

        ad.show(activity) { _ ->
            Log.d(TAG, "User earned reward.")
            rewardEarned = true
            onRewarded()
        }
    }

    // reset control if needed manually (for debug)
    fun resetAdsControl() {
        lastInterstitialShownAt = 0L
        interstitialAd = null
        isAdLoading = false
        rewardedAd = null
        isRewardedAdLoading = false
        Log.d(TAG, "Ads control reset.")
    }

    /**
     * Checks if an ad is ready to be shown immediately.
     */
    fun isAdReady(): Boolean {
        return interstitialAd != null && canShowAd()
    }

    fun showInterstitial(activity: Activity, onAdDismissed: () -> Unit) {
        if (AdsPolicy.isAdFreeNow()) {
            onAdDismissed()
            return
        }

        // 1. Check if Ad is Loaded
        if (interstitialAd == null) {
            Log.d(TAG, "showInterstitial: Ad is NOT ready. Triggering load.")
            loadInterstitial(activity)
            onAdDismissed()
            return
        }

        // 2. Check Rate Limit
        if (!canShowAd()) {
            Log.d(TAG, "showInterstitial: Rate limit active. Skipping ad.")
            onAdDismissed()
            return
        }

        // 3. Show Ad
        Log.d(TAG, "showInterstitial: Showing ad.")
        interstitialAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "Ad dismissed.")
                AppOpenAdManager.setOtherFullScreenAdShowing(false)
                interstitialAd = null 
                // Preload the next one immediately
                loadInterstitial(activity) 
                onAdDismissed()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.d(TAG, "Ad failed to show: ${adError.message}")
                AppOpenAdManager.setOtherFullScreenAdShowing(false)
                interstitialAd = null
                onAdDismissed()
            }

            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "Ad showed fullscreen content.")
                AppOpenAdManager.setOtherFullScreenAdShowing(true)
                interstitialAd = null 
                
                // Record timestamp for rate limiting
                lastInterstitialShownAt = System.currentTimeMillis()
            }
        }
        interstitialAd?.show(activity)
    }
}
