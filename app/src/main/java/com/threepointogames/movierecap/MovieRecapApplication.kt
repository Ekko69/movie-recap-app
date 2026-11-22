package com.threepointogames.movierecap

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.threepointogames.movierecap.util.DownloadManager
import com.threepointogames.movierecap.util.PurchaseManager

class MovieRecapApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        
        // Initialize In-App Purchases (must run before AdManager so isAdFree is ready)
        PurchaseManager.initialize(this)

        // Initialize Download Manager (restores download state, prunes stale files)
        DownloadManager.initialize(this)

        // AdMob init and interstitial preload happen in ConsentManager, once the UMP
        // consent flow started from MainActivity allows ad requests.
    }
}
