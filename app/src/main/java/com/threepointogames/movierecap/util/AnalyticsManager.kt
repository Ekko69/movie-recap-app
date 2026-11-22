package com.threepointogames.movierecap.util

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase

object AnalyticsManager {

    private var firebaseAnalytics: FirebaseAnalytics? = null

    fun initialize(context: Context) {
        if (firebaseAnalytics == null) {
            firebaseAnalytics = Firebase.analytics
        }
    }

    fun logScreenView(screenName: String, screenClass: String = "MainActivity") {
        firebaseAnalytics?.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, Bundle().apply {
            putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
            putString(FirebaseAnalytics.Param.SCREEN_CLASS, screenClass)
        })
    }

    fun logMovieClick(movieId: String, movieTitle: String) {
        firebaseAnalytics?.logEvent(FirebaseAnalytics.Event.SELECT_CONTENT, Bundle().apply {
            putString(FirebaseAnalytics.Param.CONTENT_TYPE, "movie")
            putString(FirebaseAnalytics.Param.ITEM_ID, movieId)
            putString(FirebaseAnalytics.Param.ITEM_NAME, movieTitle)
        })
    }

    fun logCategoryView(categoryName: String) {
        firebaseAnalytics?.logEvent("view_category", Bundle().apply {
            putString("category_name", categoryName)
        })
    }

    fun logVideoStart(movieId: String, movieTitle: String) {
        firebaseAnalytics?.logEvent("video_start", Bundle().apply {
            putString("movie_id", movieId)
            putString("movie_title", movieTitle)
        })
    }

    fun logVideoComplete(movieId: String, movieTitle: String, duration: String) {
        firebaseAnalytics?.logEvent("video_complete", Bundle().apply {
            putString("movie_id", movieId)
            putString("movie_title", movieTitle)
            putString("duration", duration)
        })
    }

    fun logAdRewardEarned(movieTitle: String) {
        firebaseAnalytics?.logEvent("ad_reward_earned", Bundle().apply {
            putString("movie_title", movieTitle)
        })
    }

    fun logUnlockDialogShown(movieId: String, movieTitle: String) {
        firebaseAnalytics?.logEvent("unlock_dialog_shown", movieBundle(movieId, movieTitle))
    }

    fun logUnlockDialogAccepted(movieId: String, movieTitle: String) {
        firebaseAnalytics?.logEvent("unlock_dialog_accepted", movieBundle(movieId, movieTitle))
    }

    fun logUnlockDialogDismissed(movieId: String, movieTitle: String) {
        firebaseAnalytics?.logEvent("unlock_dialog_dismissed", movieBundle(movieId, movieTitle))
    }

    /** Playback progress milestone; [percent] is 25, 50 or 75. */
    fun logVideoProgress(movieId: String, movieTitle: String, percent: Int) {
        firebaseAnalytics?.logEvent("video_progress", movieBundle(movieId, movieTitle).apply {
            putLong("percent", percent.toLong())
        })
    }

    /** User continued a movie from a saved position. */
    fun logResumePlayback(movieId: String, positionSec: Long) {
        firebaseAnalytics?.logEvent("resume_playback", Bundle().apply {
            putString("movie_id", movieId)
            putLong("position_sec", positionSec)
        })
    }

    /** The "Up next" overlay appeared after [movieId] ended, offering [nextMovieId]. */
    fun logAutoplayNextShown(movieId: String, nextMovieId: String) {
        firebaseAnalytics?.logEvent("autoplay_next_shown", nextBundle(movieId, nextMovieId))
    }

    /** The next recap was played; [trigger] is "auto" (countdown ended) or "manual" (Play now). */
    fun logAutoplayNextAccepted(movieId: String, nextMovieId: String, trigger: String) {
        firebaseAnalytics?.logEvent("autoplay_next_accepted", nextBundle(movieId, nextMovieId).apply {
            putString("trigger", trigger)
        })
    }

    fun logAutoplayNextCancelled(movieId: String, nextMovieId: String) {
        firebaseAnalytics?.logEvent("autoplay_next_cancelled", nextBundle(movieId, nextMovieId))
    }

    /** The Remove Ads dialog offered the "watch an ad, go ad-free" pass. */
    fun logAdFreePassOffered(hours: Long) {
        firebaseAnalytics?.logEvent("adfree_pass_offered", Bundle().apply { putLong("hours", hours) })
    }

    /** The rewarded ad paid out and the ad-free pass was granted for [hours]. */
    fun logAdFreePassGranted(hours: Long) {
        firebaseAnalytics?.logEvent("adfree_pass_granted", Bundle().apply { putLong("hours", hours) })
    }

    /** A Google Play purchase sheet is being launched for [productId]. */
    fun logPurchaseFlowStarted(productId: String) {
        firebaseAnalytics?.logEvent("purchase_flow_started", Bundle().apply {
            putString("product_id", productId)
        })
    }

    /** [result] is success | cancel | error; [code] is the Play Billing response code. */
    fun logPurchaseFlowResult(productId: String, result: String, code: Int) {
        firebaseAnalytics?.logEvent("purchase_flow_result", Bundle().apply {
            putString("product_id", productId)
            putString("result", result)
            putLong("code", code.toLong())
        })
    }

    fun logAppOpenAdShown() {
        firebaseAnalytics?.logEvent("app_open_ad_shown", null)
    }

    private fun nextBundle(movieId: String, nextMovieId: String) = Bundle().apply {
        putString("movie_id", movieId)
        putString("next_movie_id", nextMovieId)
    }

    private fun movieBundle(movieId: String, movieTitle: String) = Bundle().apply {
        putString("movie_id", movieId)
        putString("movie_title", movieTitle)
    }
}
