package com.threepointogames.movierecap.util

import android.util.Log
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.google.firebase.remoteconfig.ktx.remoteConfigSettings
import com.threepointogames.movierecap.BuildConfig
import com.threepointogames.movierecap.R

/**
 * Firebase Remote Config: the ad-pressure and monetization knobs, tunable (and A/B-testable)
 * from the console without shipping a build.
 *
 * In-app defaults live in res/xml/remote_config_defaults.xml and reproduce the behavior from
 * before Remote Config, so the app behaves identically offline or with an empty backend.
 * Values fetched on one launch are activated immediately ([fetchAndActivate]); getters read
 * the active values, so a change usually applies from the launch after it is published, or
 * mid-session once the fetch lands.
 *
 * Getters never throw: before [initialize] (e.g. in JVM unit tests) they return the defaults.
 */
object RemoteConfigManager {
    private const val TAG = "RemoteConfig"

    const val KEY_NEW_USER_GRACE_VIDEOS = "new_user_grace_videos"
    const val KEY_INTERSTITIAL_ON_VIDEO_END = "interstitial_on_video_end"
    const val KEY_INTERSTITIAL_MIN_INTERVAL_SEC = "interstitial_min_interval_sec"
    const val KEY_BANNER_ENABLED = "banner_enabled"
    const val KEY_APP_OPEN_ENABLED = "app_open_enabled"
    const val KEY_APP_OPEN_AD_UNIT_ID = "app_open_ad_unit_id"
    const val KEY_APP_OPEN_MIN_INTERVAL_MIN = "app_open_min_interval_min"
    const val KEY_REWARD_ADFREE_HOURS = "reward_adfree_hours"
    const val KEY_REWARD_ADFREE_ENABLED = "reward_adfree_enabled"
    const val KEY_EXPERIMENT_VARIANT = "experiment_variant"

    /** Mirror of remote_config_defaults.xml, used before [initialize] and in unit tests. */
    private object Defaults {
        const val NEW_USER_GRACE_VIDEOS = 2
        const val INTERSTITIAL_ON_VIDEO_END = true
        const val INTERSTITIAL_MIN_INTERVAL_SEC = 30L // the old limit: 2 interstitials / 60s
        const val BANNER_ENABLED = true
        const val APP_OPEN_ENABLED = false
        const val APP_OPEN_AD_UNIT_ID = ""
        const val APP_OPEN_MIN_INTERVAL_MIN = 240L
        const val REWARD_ADFREE_HOURS = 24L
        const val REWARD_ADFREE_ENABLED = true
        const val EXPERIMENT_VARIANT = "control"
    }

    private const val FETCH_INTERVAL_RELEASE_SEC = 3600L

    private var config: FirebaseRemoteConfig? = null

    /** Call once from Application.onCreate. Sets defaults and starts a background fetch. */
    fun initialize() {
        if (config != null) return
        val rc = try {
            Firebase.remoteConfig
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Firebase not initialized; using in-app defaults", e)
            return
        }
        rc.setConfigSettingsAsync(remoteConfigSettings {
            minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 0L else FETCH_INTERVAL_RELEASE_SEC
        })
        rc.setDefaultsAsync(R.xml.remote_config_defaults)
        config = rc

        rc.fetchAndActivate().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                Log.d(TAG, "fetchAndActivate ok (updated=${task.result}) ${snapshot()}")
            } else {
                Log.w(TAG, "fetchAndActivate failed; using cached/default values ${snapshot()}", task.exception)
            }
            logVariantUserProperty()
        }
    }

    /**
     * Tags the user with `rc_variant` once a Remote Config value for experiment_variant is
     * set (by a parameter or an A/B test arm), so the variants can be compared in Analytics.
     */
    private fun logVariantUserProperty() {
        val rc = config ?: return
        val value = rc.getValue(KEY_EXPERIMENT_VARIANT)
        if (value.source != FirebaseRemoteConfig.VALUE_SOURCE_REMOTE) return
        val variant = value.asString().take(36) // user property values are capped at 36 chars
        Firebase.analytics.setUserProperty("rc_variant", variant)
        Log.d(TAG, "rc_variant=$variant")
    }

    private fun long(key: String, default: Long): Long = config?.getLong(key) ?: default
    private fun bool(key: String, default: Boolean): Boolean = config?.getBoolean(key) ?: default
    private fun string(key: String, default: String): String = config?.getString(key) ?: default

    val newUserGraceVideos: Int
        get() = long(KEY_NEW_USER_GRACE_VIDEOS, Defaults.NEW_USER_GRACE_VIDEOS.toLong())
            .coerceIn(0, 100).toInt()

    val interstitialOnVideoEnd: Boolean
        get() = bool(KEY_INTERSTITIAL_ON_VIDEO_END, Defaults.INTERSTITIAL_ON_VIDEO_END)

    val interstitialMinIntervalSec: Long
        get() = long(KEY_INTERSTITIAL_MIN_INTERVAL_SEC, Defaults.INTERSTITIAL_MIN_INTERVAL_SEC)
            .coerceAtLeast(0)

    val bannerEnabled: Boolean
        get() = bool(KEY_BANNER_ENABLED, Defaults.BANNER_ENABLED)

    val appOpenEnabled: Boolean
        get() = bool(KEY_APP_OPEN_ENABLED, Defaults.APP_OPEN_ENABLED)

    val appOpenAdUnitId: String
        get() = string(KEY_APP_OPEN_AD_UNIT_ID, Defaults.APP_OPEN_AD_UNIT_ID).trim()

    val appOpenMinIntervalMin: Long
        get() = long(KEY_APP_OPEN_MIN_INTERVAL_MIN, Defaults.APP_OPEN_MIN_INTERVAL_MIN)
            .coerceAtLeast(0)

    val rewardAdFreeHours: Long
        get() = long(KEY_REWARD_ADFREE_HOURS, Defaults.REWARD_ADFREE_HOURS).coerceIn(1, 24 * 30)

    val rewardAdFreeEnabled: Boolean
        get() = bool(KEY_REWARD_ADFREE_ENABLED, Defaults.REWARD_ADFREE_ENABLED)

    val experimentVariant: String
        get() = string(KEY_EXPERIMENT_VARIANT, Defaults.EXPERIMENT_VARIANT)

    private fun snapshot(): String =
        "grace=$newUserGraceVideos endInterstitial=$interstitialOnVideoEnd " +
            "interstitialMinSec=$interstitialMinIntervalSec banner=$bannerEnabled " +
            "appOpen=$appOpenEnabled appOpenUnit='$appOpenAdUnitId' appOpenMinMin=$appOpenMinIntervalMin " +
            "adFreeHours=$rewardAdFreeHours adFreeReward=$rewardAdFreeEnabled variant=$experimentVariant"
}
