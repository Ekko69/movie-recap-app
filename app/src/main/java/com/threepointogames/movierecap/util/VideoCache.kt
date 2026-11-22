package com.threepointogames.movierecap.util

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import com.threepointogames.movierecap.data.Http
import java.io.File

/**
 * App-wide media cache for streamed recaps, so resume, replay and coming back to a recap
 * after an autoplayed one read already-fetched bytes from disk instead of the network.
 *
 * SimpleCache locks its directory: there must be exactly one instance per process, hence
 * the lazy singleton.
 */
@OptIn(UnstableApi::class)
object VideoCache {
    private const val TAG = "VideoCache"
    private const val MAX_BYTES = 250L * 1024 * 1024

    @Volatile
    private var cache: SimpleCache? = null

    private fun cache(context: Context): SimpleCache =
        cache ?: synchronized(this) {
            cache ?: SimpleCache(
                File(context.applicationContext.cacheDir, "media_cache"),
                LeastRecentlyUsedCacheEvictor(MAX_BYTES),
                StandaloneDatabaseProvider(context.applicationContext)
            ).also { cache = it }
        }

    /**
     * Data source factory for the player. DefaultDataSource routes by URI scheme: file://
     * (downloaded recaps) and data: (subtitles) are read directly and never touch the cache;
     * only http(s) goes through [CacheDataSource].
     */
    fun dataSourceFactory(context: Context): DataSource.Factory {
        val http = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(Http.CONNECT_TIMEOUT_MS)
            .setReadTimeoutMs(Http.READ_TIMEOUT_MS)
            .setAllowCrossProtocolRedirects(true)
        val cached = CacheDataSource.Factory()
            .setCache(cache(context))
            .setUpstreamDataSourceFactory(http)
            // A corrupt cache entry must not break playback: fall back to the network.
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            .setEventListener(object : CacheDataSource.EventListener {
                override fun onCachedBytesRead(cacheSizeBytes: Long, cachedBytesRead: Long) {
                    Log.d(TAG, "Cache hit: read ${cachedBytesRead / 1024} KB from cache (cache size ${cacheSizeBytes / (1024 * 1024)} MB)")
                }

                override fun onCacheIgnored(reason: Int) {
                    Log.d(TAG, "Cache ignored, reason=$reason")
                }
            })
        return DefaultDataSource.Factory(context.applicationContext, cached)
    }

    fun mediaSourceFactory(context: Context): MediaSource.Factory =
        DefaultMediaSourceFactory(dataSourceFactory(context))

    /** ExoPlayer builder with this app's streaming setup; callers add audio attributes etc. */
    fun newPlayerBuilder(context: Context): ExoPlayer.Builder =
        ExoPlayer.Builder(context)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .setLoadControl(loadControl())
            .setMediaSourceFactory(mediaSourceFactory(context))

    /**
     * Buffering tuned for slow mobile links (most users are on congested 3G/4G in Myanmar,
     * Thailand and Nigeria):
     * - minBuffer 15s: keeps a modest cushion so short throughput dips don't stall.
     * - maxBuffer 30s (was 50s): recaps are short and often abandoned; buffering far ahead
     *   spends prepaid data the viewer may never watch, and memory on low-RAM phones.
     * - bufferForPlayback 1s (was 2.5s): on a ~1 Mbps link 2.5s of video can take several
     *   seconds to arrive; starting after 1s gets the picture moving much sooner, and the
     *   15s min buffer keeps filling behind it.
     * - bufferForPlaybackAfterRebuffer 3s (was 5s): after a stall, resume sooner but with a
     *   bit more margin than the initial start to avoid immediate re-stalls.
     */
    fun loadControl(): LoadControl =
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 30_000, 1_000, 3_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
}
