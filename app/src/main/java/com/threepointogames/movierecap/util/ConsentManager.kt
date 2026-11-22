package com.threepointogames.movierecap.util

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * GDPR / UK consent via Google's User Messaging Platform.
 *
 * [gatherConsent] runs on every launch: it refreshes the consent status and shows the
 * consent form only where one is required (EEA/UK, no stored choice). AdMob is initialized
 * and the first interstitial preloaded only once [canRequestAds] is true, and only once
 * per process.
 */
object ConsentManager {
    private const val TAG = "ConsentManager"

    private val adsInitialized = AtomicBoolean(false)
    private var consentInformation: ConsentInformation? = null

    // Observed by Compose. True once consent (or no requirement for it) allows ad requests.
    var canRequestAds by mutableStateOf(false)
        private set

    /** True when the user must be offered a way to change their choice (EEA/UK users). Observed by Compose. */
    var isPrivacyOptionsRequired by mutableStateOf(false)
        private set

    fun gatherConsent(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        consentInformation = info

        val params = ConsentRequestParameters.Builder().build()
        info.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        Log.w(TAG, "Consent form error ${formError.errorCode}: ${formError.message}")
                    }
                    onConsentResolved(activity.applicationContext, info)
                }
            },
            { requestError ->
                // Offline or misconfigured: fall back to whatever choice is already stored.
                Log.w(TAG, "Consent info update failed ${requestError.errorCode}: ${requestError.message}")
                onConsentResolved(activity.applicationContext, info)
            }
        )

        // A choice stored in an earlier session lets ads start without waiting for the update.
        onConsentResolved(activity.applicationContext, info)
    }

    /** Re-open the consent form so the user can change their choice. */
    fun showPrivacyOptionsForm(activity: Activity, onDismissed: () -> Unit = {}) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            if (formError != null) {
                Log.w(TAG, "Privacy options form error ${formError.errorCode}: ${formError.message}")
            }
            consentInformation?.let { onConsentResolved(activity.applicationContext, it) }
            onDismissed()
        }
    }

    private fun onConsentResolved(context: Context, info: ConsentInformation) {
        canRequestAds = info.canRequestAds()
        isPrivacyOptionsRequired = info.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        Log.d(TAG, "Consent status=${info.consentStatus} canRequestAds=$canRequestAds")
        if (canRequestAds) initializeAds(context)
    }

    private fun initializeAds(context: Context) {
        if (!adsInitialized.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        MobileAds.initialize(appContext) { Log.d(TAG, "MobileAds initialized") }
        // Preload the first full-screen ads (skipped automatically if the user is ad-free).
        AdManager.loadInterstitial(appContext)
        AdManager.loadRewarded(appContext)
    }
}
