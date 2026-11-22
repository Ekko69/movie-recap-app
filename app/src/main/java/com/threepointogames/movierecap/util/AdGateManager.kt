package com.threepointogames.movierecap.util

import android.content.Context

/**
 * New-user grace period for the rewarded "unlock" gate.
 *
 * The first [freeVideoCount] videos a user starts play with no unlock dialog, no rewarded
 * ad and no end-of-video interstitial. The count is persisted so it survives restarts.
 * The grace size is the Remote Config key new_user_grace_videos (default 2).
 */
object AdGateManager {
    private const val PREF_NAME = "ad_gate_prefs"
    private const val KEY_VIDEOS_STARTED = "videos_started_count"

    val freeVideoCount: Int
        get() = RemoteConfigManager.newUserGraceVideos

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun videosStarted(context: Context): Int =
        prefs(context).getInt(KEY_VIDEOS_STARTED, 0)

    /** True while the next video start still falls inside the free grace period. */
    fun isInGracePeriod(context: Context): Boolean =
        videosStarted(context) < freeVideoCount

    /** Records a video start. Call once per playback, when the video actually begins. */
    fun recordVideoStart(context: Context) {
        val p = prefs(context)
        p.edit().putInt(KEY_VIDEOS_STARTED, p.getInt(KEY_VIDEOS_STARTED, 0) + 1).apply()
    }
}
