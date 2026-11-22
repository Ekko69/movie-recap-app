package com.threepointogames.movierecap

import android.app.ActivityManager
import android.app.Application
import androidx.core.content.getSystemService
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.threepointogames.movierecap.util.AdFreePassManager
import com.threepointogames.movierecap.util.AppOpenAdManager
import com.threepointogames.movierecap.util.DownloadManager
import com.threepointogames.movierecap.util.PurchaseManager
import com.threepointogames.movierecap.util.RemoteConfigManager

class MovieRecapApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()

        // Remote Config first: ad-pressure knobs are read from it from the first screen on.
        // Until the fetch lands the in-app defaults (= pre-Remote-Config behavior) apply.
        RemoteConfigManager.initialize()

        // Initialize In-App Purchases (must run before AdManager so isAdFree is ready)
        PurchaseManager.initialize(this)
        // Rewarded ad-free pass expiry; with the purchase it feeds AdsPolicy.isAdFreeNow().
        AdFreePassManager.initialize(this)

        // App-open ad on return from background (Remote Config gated, off by default).
        AppOpenAdManager.initialize(this)

        // Initialize Download Manager (restores download state, prunes stale files)
        DownloadManager.initialize(this)

        // AdMob init and interstitial preload happen in ConsentManager, once the UMP
        // consent flow started from MainActivity allows ad requests.
    }

    /**
     * The single app-wide Coil loader. Posters are re-shown constantly (rows, hero rotation,
     * detail, Up next), so a persistent disk cache means each image crosses a slow network
     * once. Requests have no explicit size, so Coil sizes them from the composable's
     * constraints and decodes roughly at display size, not the source's full resolution.
     */
    override fun newImageLoader(): ImageLoader {
        val lowRam = getSystemService<ActivityManager>()?.isLowRamDevice == true
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    // Default is 25% of the app's heap; trim on low-RAM phones (Go devices).
                    .maxSizePercent(if (lowRam) 0.15 else 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            // RGB_565 halves bitmap memory; posters have no alpha, so it costs little quality.
            .allowRgb565(lowRam)
            .respectCacheHeaders(false) // Firebase/CDN headers would expire posters too early.
            .build()
    }
}
