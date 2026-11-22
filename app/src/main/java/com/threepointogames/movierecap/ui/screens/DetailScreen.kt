package com.threepointogames.movierecap.ui.screens

import androidx.compose.ui.res.stringResource
import com.threepointogames.movierecap.R

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.util.regex.Pattern
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.threepointogames.movierecap.ui.components.shimmerEffect
import com.threepointogames.movierecap.model.Movie
import com.threepointogames.movierecap.ui.components.VideoPlayer
import com.threepointogames.movierecap.model.Comment
import com.threepointogames.movierecap.util.UserManager
import com.threepointogames.movierecap.data.MovieRepository
import com.threepointogames.movierecap.ui.components.DownloadButton
import com.threepointogames.movierecap.util.DownloadManager
import com.threepointogames.movierecap.util.PlaybackProgressManager
import com.threepointogames.movierecap.util.ResumeRules

@Composable
fun DetailScreen(
    movie: Movie?,
    onBack: () -> Unit,
    /** Catalogue used to pick the "Up next" recap when a video ends. */
    allMovies: List<Movie> = emptyList(),
    /** Start playback immediately, skipping the unlock gate (autoplayed next recap). */
    autoStart: Boolean = false,
    /** With [autoStart], start in fullscreen. */
    startFullscreen: Boolean = false,
    /** Navigate to [next]'s details, replacing this one, and autoplay it. */
    onPlayNext: (next: Movie, fullscreen: Boolean) -> Unit = { _, _ -> }
) {
    if (movie == null) {
        Text(stringResource(R.string.movie_not_found), color = Color.White)
        return
    }

    // Analytics: Screen View
    LaunchedEffect(movie.id) {
        com.threepointogames.movierecap.util.AnalyticsManager.logScreenView("Detail Screen: ${movie.title}")
    }

    // Custom Pause Icon so we don't need extended library
    val PauseIcon = remember {
        ImageVector.Builder(
            name = "Pause",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = androidx.compose.ui.graphics.SolidColor(Color.White)) {
                moveTo(6f, 19f)
                horizontalLineTo(10f)
                verticalLineTo(5f)
                horizontalLineTo(6f)
                verticalLineTo(19f)
                close()
                moveTo(14f, 5f)
                verticalLineTo(19f)
                horizontalLineTo(18f)
                verticalLineTo(5f)
                horizontalLineTo(14f)
                close()
            }
        }.build()
    }

    // Custom Fullscreen Icon
    val FullscreenIcon = remember {
        ImageVector.Builder(
            name = "Fullscreen",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = androidx.compose.ui.graphics.SolidColor(Color.White)) {
                // Top Left
                moveTo(7f, 14f) // Wait, this is corners
                // Let's do simple lines or filled polygons
                // Top-Left
                moveTo(5f, 5f)
                lineTo(9f, 5f)
                lineTo(9f, 7f)
                lineTo(7f, 7f)
                lineTo(7f, 9f)
                lineTo(5f, 9f)
                close()
                // Top-Right
                moveTo(15f, 5f)
                lineTo(19f, 5f)
                lineTo(19f, 9f)
                lineTo(17f, 9f)
                lineTo(17f, 7f)
                lineTo(15f, 7f)
                close()
                // Bottom-Right
                moveTo(19f, 15f)
                lineTo(19f, 19f)
                lineTo(15f, 19f)
                lineTo(15f, 17f)
                lineTo(17f, 17f)
                lineTo(17f, 15f)
                close()
                // Bottom-Left
                moveTo(5f, 15f)
                lineTo(7f, 15f)
                lineTo(7f, 17f)
                lineTo(9f, 17f)
                lineTo(9f, 19f)
                lineTo(5f, 19f)
                close()
            }
        }.build()
    }

    val context = LocalContext.current
    // Use local file when downloaded, otherwise stream remote URL
    val isDownloaded = DownloadManager.isDownloaded(movie.id)
    val videoUri = if (isDownloaded) {
        DownloadManager.getLocalUri(movie.id)?.toString() ?: movie.videoURL
    } else {
        movie.videoURL
    }
    var isFullscreen by remember { mutableStateOf(false) }
    // Fullscreen orientation preference, remembered for the life of the screen so it
    // survives entering and leaving fullscreen.
    var fullscreenLandscape by remember { mutableStateOf(true) }
    var isVideoVisible by remember { mutableStateOf(false) }
    var isPlayerPlaying by remember { mutableStateOf(false) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var shouldEnterFullscreenAfterAd by remember { mutableStateOf(false) }
    // Set when this screen's playback was started inside the new-user grace period; such a
    // playback gets no end-of-video interstitial either.
    var playbackWasGraceFree by remember { mutableStateOf(false) }
    // Bumped by the player listener on STATE_ENDED; handled by an effect below so the
    // interstitial logic runs in composition scope with lifecycle access.
    var videoEndedSignal by remember { mutableStateOf(0) }
    var endInterstitialShown by remember { mutableStateOf(false) }

    // Autoplay next: non-null while the "Up next" overlay is showing.
    var upNextMovie by remember { mutableStateOf<Movie?>(null) }
    var upNextSecondsLeft by remember { mutableStateOf(UP_NEXT_COUNTDOWN_SEC) }
    // Next movie to navigate to once the screen is resumed (after the interstitial, if any).
    var pendingNext by remember { mutableStateOf<Pair<Movie, Boolean>?>(null) }
    // Mirrors the lifecycle so the countdown pauses, and nothing navigates, in the background.
    var isResumed by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // Resume playback: the saved position for this movie, re-read whenever the store changes.
    val progressRevision = PlaybackProgressManager.revision
    val savedProgress = remember(movie.id, progressRevision) {
        PlaybackProgressManager.get(context, movie.id)
    }
    val canResume = ResumeRules.isResumable(savedProgress)

    // Subtitle Sync State
    var rawSubtitleContent by remember { mutableStateOf<String?>(null) }
    var subtitleDefMimeType by remember { mutableStateOf(MimeTypes.TEXT_VTT) }
    var subtitleOffset by remember { mutableStateOf(0L) }

    // Favorites State
    var isFavorite by remember { mutableStateOf(false) }
    LaunchedEffect(movie.id) {
        isFavorite =
            com.threepointogames.movierecap.util.FavoritesManager.isFavorite(context, movie.id)
    }


    // Initialize ExoPlayer with AudioAttributes
    val exoPlayer = remember {
        // 10s seek increments, slow-link buffering and the shared on-disk media cache (so
        // resume/replay doesn't re-download what was streamed); see VideoCache.
        com.threepointogames.movierecap.util.VideoCache.newPlayerBuilder(context)
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .build()
            .apply {
                playWhenReady = false // Do not auto-play. Wait for "Watch Now".
                addListener(object : androidx.media3.common.Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        // The user scrubbed back and is watching again: drop the Up next card.
                        if (isPlaying) upNextMovie = null
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == androidx.media3.common.Player.STATE_ENDED) {
                            com.threepointogames.movierecap.util.AnalyticsManager.logVideoComplete(
                                movie.id,
                                movie.title,
                                movie.duration
                            )
                            // Finished: nothing left to resume.
                            PlaybackProgressManager.clear(context, movie.id)
                            videoEndedSignal++
                        }
                    }
                })
            }
    }

    // 1. Fetch Subtitle Content (Once)
    LaunchedEffect(movie.subtitleURL) {
        if (!movie.subtitleURL.isNullOrEmpty()) {
            withContext(Dispatchers.IO) {
                try {
                    val content = com.threepointogames.movierecap.data.Http.getString(movie.subtitleURL)
                    val isVtt = content.contains("WEBVTT", ignoreCase = true)
                    // Update state on Main thread
                    withContext(Dispatchers.Main) {
                        rawSubtitleContent = content
                        subtitleDefMimeType =
                            if (isVtt) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
                        subtitleOffset = movie.subtitleDelay // Initialize with default delay
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    // 2. Configure Player with Subtitles (Re-run when offset changes)
    LaunchedEffect(videoUri, rawSubtitleContent, subtitleOffset) {
        val currentPos = exoPlayer.currentPosition
        val wasPlaying = exoPlayer.isPlaying

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(videoUri)

        if (rawSubtitleContent != null) {
            try {
                val processedContent = withContext(Dispatchers.Default) {
                    shiftSubtitleTimestamps(rawSubtitleContent!!, subtitleOffset)
                }

                val dataMime =
                    if (subtitleDefMimeType == MimeTypes.TEXT_VTT) "text/vtt" else "application/x-subrip"
                val encoded = Base64.encodeToString(
                    processedContent.toByteArray(StandardCharsets.UTF_8),
                    Base64.NO_WRAP
                )
                val subtitleUri = android.net.Uri.parse("data:$dataMime;base64,$encoded")

                val subtitle = MediaItem.SubtitleConfiguration.Builder(subtitleUri)
                    .setMimeType(subtitleDefMimeType)
                    .setLanguage("en")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()

                mediaItemBuilder.setSubtitleConfigurations(listOf(subtitle))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        exoPlayer.setMediaItem(mediaItemBuilder.build())
        exoPlayer.prepare()
        // Restore state
        if (currentPos > 0) {
            exoPlayer.seekTo(currentPos)
        }
        if (wasPlaying) {
            exoPlayer.play()
        }
    }


    // Control Playback via State
    LaunchedEffect(isPlayerPlaying) {
        if (isPlayerPlaying) {
            exoPlayer.play()
        } else {
            exoPlayer.pause()
        }
    }

    // Persists the current position once playback has actually started (so merely opening
    // the screen never overwrites a saved position with 0). Finished positions clear it.
    fun saveProgress() {
        if (!isVideoVisible) return
        val duration = exoPlayer.duration
        if (duration <= 0L || duration == C.TIME_UNSET) return
        PlaybackProgressManager.save(context, movie.id, exoPlayer.currentPosition, duration)
    }

    // Lifecycle Management (Auto-Pause on Minimize)
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) isResumed = true
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                isResumed = false
                isPlayerPlaying = false
                exoPlayer.pause()
                saveProgress()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            saveProgress()
            exoPlayer.release()
        }
    }

    // Analytics: video_progress at 25/50/75%, each fired once per playback.
    val firedProgressMilestones = remember(movie.id) { mutableSetOf<Int>() }
    LaunchedEffect(isVideoVisible) {
        if (!isVideoVisible) return@LaunchedEffect
        var tick = 0
        while (true) {
            kotlinx.coroutines.delay(1000)
            if (!exoPlayer.isPlaying) continue
            // Save the resume position roughly every 5 seconds of playback.
            if (++tick % 5 == 0) saveProgress()
            val duration = exoPlayer.duration
            if (duration <= 0L || duration == C.TIME_UNSET) continue
            val percent = (exoPlayer.currentPosition * 100 / duration).toInt()
            for (milestone in intArrayOf(25, 50, 75)) {
                if (percent >= milestone && firedProgressMilestones.add(milestone)) {
                    com.threepointogames.movierecap.util.AnalyticsManager.logVideoProgress(
                        movie.id,
                        movie.title,
                        milestone
                    )
                }
            }
        }
    }

    // Starts playback for real: analytics, watch history, grace counter. With [resumeFromMs]
    // it continues a previous session instead: seeks there, and neither counts as a new video
    // start for the grace period nor logs video_start (resume_playback is logged instead).
    fun beginPlayback(enterFullscreen: Boolean, resumeFromMs: Long? = null) {
        playbackWasGraceFree =
            com.threepointogames.movierecap.util.AdGateManager.isInGracePeriod(context)
        if (resumeFromMs != null) {
            exoPlayer.seekTo(resumeFromMs)
            com.threepointogames.movierecap.util.AnalyticsManager.logResumePlayback(
                movie.id,
                resumeFromMs / 1000
            )
        } else {
            com.threepointogames.movierecap.util.AdGateManager.recordVideoStart(context)
            com.threepointogames.movierecap.util.AnalyticsManager.logVideoStart(movie.id, movie.title)
        }
        com.threepointogames.movierecap.util.WatchHistoryManager.saveMovieId(context, movie.id)
        isVideoVisible = true
        isPlayerPlaying = true
        if (enterFullscreen) isFullscreen = true
    }

    // Watch Now / Fullscreen entry point: gate with the unlock dialog + rewarded ad unless
    // the user is still in the new-user grace period (or ad-free, where no rewarded ad loads).
    // Resuming a movie with saved progress skips the gate: the user already unlocked it.
    // [allowResume] = false is "Start over", which plays from 0 under the normal gating rules.
    fun requestPlayback(enterFullscreen: Boolean, allowResume: Boolean = true) {
        val resumeFrom = savedProgress?.positionMs
        if (allowResume && canResume && resumeFrom != null) {
            beginPlayback(enterFullscreen, resumeFromMs = resumeFrom)
            return
        }
        val gated = !com.threepointogames.movierecap.util.AdsPolicy.isAdFreeNow() &&
            !com.threepointogames.movierecap.util.AdGateManager.isInGracePeriod(context) &&
            com.threepointogames.movierecap.util.AdManager.isRewardedAdReady()
        if (gated) {
            shouldEnterFullscreenAfterAd = enterFullscreen
            showUnlockDialog = true
            com.threepointogames.movierecap.util.AnalyticsManager.logUnlockDialogShown(movie.id, movie.title)
        } else {
            beginPlayback(enterFullscreen)
        }
    }

    // While a video is on screen (inline or fullscreen) the app-open ad must not fire on
    // return from background. Counted, since an outgoing details entry overlaps the next.
    val videoOnScreen = isVideoVisible || isFullscreen
    androidx.compose.runtime.DisposableEffect(videoOnScreen) {
        if (videoOnScreen) com.threepointogames.movierecap.util.AppOpenAdManager.setVideoOnScreen(true)
        onDispose {
            if (videoOnScreen) com.threepointogames.movierecap.util.AppOpenAdManager.setVideoOnScreen(false)
        }
    }

    // Keep the rewarded (unlock gate) and interstitial preloaded. They are skipped while the
    // user is ad-free, so without this an expired ad-free pass would leave the gate open
    // until something else triggered a load. Both calls no-op if an ad is already loaded.
    LaunchedEffect(Unit) {
        if (com.threepointogames.movierecap.util.ConsentManager.canRequestAds &&
            !com.threepointogames.movierecap.util.AdsPolicy.isAdFreeNow()
        ) {
            com.threepointogames.movierecap.util.AdManager.loadRewarded(context)
            com.threepointogames.movierecap.util.AdManager.loadInterstitial(context)
        }
    }

    // Autoplayed next recap: start right away, no unlock gate. Saveable so it runs once per
    // details entry rather than again after a recomposition from scratch.
    var autoStartHandled by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (autoStart && !autoStartHandled) {
            autoStartHandled = true
            beginPlayback(
                enterFullscreen = startFullscreen,
                resumeFromMs = savedProgress?.positionMs?.takeIf { canResume }
            )
        }
    }

    // Leaving a finished video (Up next accepted, or cancelled). Shows the end-of-video
    // interstitial at most once per finished video, with the Phase 1 eligibility rules (not
    // ad-free, not a grace-period playback, AdManager's own rate limit, app in foreground),
    // then queues navigation to [next] if given. Fullscreen is left first, both so the ad has
    // a normal window under it and so the old dialog restores orientation before the next
    // screen re-enters fullscreen.
    fun finishVideo(next: Movie?) {
        val wasFullscreen = isFullscreen
        val activity = context as? android.app.Activity
        val adEligible = activity != null && !endInterstitialShown &&
            com.threepointogames.movierecap.util.RemoteConfigManager.interstitialOnVideoEnd &&
            !com.threepointogames.movierecap.util.AdsPolicy.isAdFreeNow() &&
            !playbackWasGraceFree
        scope.launch {
            if (isFullscreen && (adEligible || next != null)) {
                isFullscreen = false
                kotlinx.coroutines.delay(400)
            }
            val proceed = { if (next != null) pendingNext = next to wasFullscreen }
            if (adEligible && isResumed && activity != null) {
                endInterstitialShown = true
                com.threepointogames.movierecap.util.AdManager.showInterstitial(activity) { proceed() }
            } else {
                proceed()
            }
        }
    }

    fun acceptUpNext(auto: Boolean) {
        val next = upNextMovie ?: return
        upNextMovie = null
        com.threepointogames.movierecap.util.AnalyticsManager.logAutoplayNextAccepted(
            movie.id, next.id, if (auto) "auto" else "manual"
        )
        finishVideo(next)
    }

    fun cancelUpNext() {
        val next = upNextMovie ?: return
        upNextMovie = null
        com.threepointogames.movierecap.util.AnalyticsManager.logAutoplayNextCancelled(movie.id, next.id)
        finishVideo(null)
    }

    // Video ended: offer the next recap, or (nothing to offer) just the interstitial.
    LaunchedEffect(videoEndedSignal) {
        if (videoEndedSignal == 0) return@LaunchedEffect
        val next = com.threepointogames.movierecap.util.NextMoviePicker.pick(
            movie,
            allMovies,
            com.threepointogames.movierecap.util.WatchHistoryManager.getWatchedMovieIds(context)
        )
        if (next != null) {
            upNextSecondsLeft = UP_NEXT_COUNTDOWN_SEC
            upNextMovie = next
            com.threepointogames.movierecap.util.AnalyticsManager.logAutoplayNextShown(movie.id, next.id)
        } else {
            finishVideo(null)
        }
    }

    // Countdown. Keyed on isResumed, so backgrounding cancels it and returning resumes from
    // the seconds left; it can never fire (and navigate) while the app is in the background.
    LaunchedEffect(upNextMovie, isResumed) {
        if (upNextMovie == null || !isResumed) return@LaunchedEffect
        while (upNextSecondsLeft > 0) {
            kotlinx.coroutines.delay(1000)
            upNextSecondsLeft--
        }
        acceptUpNext(auto = true)
    }

    // Navigate only once resumed (e.g. after the interstitial is dismissed).
    LaunchedEffect(pendingNext, isResumed) {
        val target = pendingNext ?: return@LaunchedEffect
        if (!isResumed) return@LaunchedEffect
        pendingNext = null
        onPlayNext(target.first, target.second)
    }

    if (isFullscreen) {
        FullscreenPlayerDialog(
            exoPlayer = exoPlayer,
            landscape = fullscreenLandscape,
            onToggleOrientation = { fullscreenLandscape = !fullscreenLandscape },
            onExit = { isFullscreen = false },
            controllerEnabled = upNextMovie == null,
            overlay = {
                upNextMovie?.let { next ->
                    UpNextOverlay(
                        next = next,
                        secondsLeft = upNextSecondsLeft,
                        onPlayNow = { acceptUpNext(auto = false) },
                        onCancel = { cancelUpNext() },
                        modifier = Modifier.matchParentSize()
                    )
                }
            }
        )
    }

    if (showUnlockDialog) {
        com.threepointogames.movierecap.ui.components.UnlockDialog(
            onDismiss = { 
                showUnlockDialog = false
                shouldEnterFullscreenAfterAd = false
                com.threepointogames.movierecap.util.AnalyticsManager.logUnlockDialogDismissed(movie.id, movie.title)
            },
            onUnlock = {
                showUnlockDialog = false
                com.threepointogames.movierecap.util.AnalyticsManager.logUnlockDialogAccepted(movie.id, movie.title)
                val activity = context as? android.app.Activity
                if (activity != null) {
                    com.threepointogames.movierecap.util.AdManager.showRewarded(
                        activity,
                        onRewarded = {
                            val enterFullscreen = shouldEnterFullscreenAfterAd
                            shouldEnterFullscreenAfterAd = false
                            beginPlayback(enterFullscreen)
                        },
                        onDismissed = {
                            shouldEnterFullscreenAfterAd = false
                        }
                    )
                }
            }
        )
    }



    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Hero Section (Video or Thumbnail). statusBarsPadding keeps the video clear of
            // the status bar and camera cutout — it used to start at y=0, so on a notched
            // phone the top of the frame sat behind the hardware.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                if (isVideoVisible && !isFullscreen) {
                    VideoPlayer(
                        exoPlayer = exoPlayer,
                        onFullscreenClick = { isFullscreen = true },
                        modifier = Modifier.fillMaxSize(),
                        controllerEnabled = upNextMovie == null
                    )
                } else {
                    // Show Thumbnail if not playing.
                    // This `if` was previously nested inside an identical `if`, which made the
                    // else-branch placeholder unreachable: a movie with no thumbnail rendered a
                    // pure black hero, and the gradient overlay was skipped with it.
                    if (!movie.thumbnail.isNullOrEmpty()) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(movie.thumbnail)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            loading = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .shimmerEffect()
                                )
                            },
                            error = { DetailThumbnailFallback() }
                        )
                    } else {
                        DetailThumbnailFallback()
                    }

                    // Gradient Overlay for smooth transition to UI
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.background
                                    ),
                                    startY = 300f
                                )
                            )
                    )

                }

                if (!isFullscreen) {
                    upNextMovie?.let { next ->
                        UpNextOverlay(
                            next = next,
                            secondsLeft = upNextSecondsLeft,
                            onPlayNow = { acceptUpNext(auto = false) },
                            onCancel = { cancelUpNext() },
                            modifier = Modifier.matchParentSize()
                        )
                    }
                }

                // Back Button Overlay. This used to sit inside the else-branch above, so it
                // rendered only over the thumbnail — once playback started the branch was gone
                // and the screen had no visible way out at all, only the system Back gesture.
                // It belongs to the hero, not to either state, and navigation is not a player
                // control, so it does not hide with them.
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                        .zIndex(10f)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = Color.White
                    )
                }
            }

            // Metadata & Actions
            Column(modifier = Modifier.padding(16.dp)) {

                    // ... [Metadata Omitted - Unchanged] ...
                    Text(
                        text = movie.title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = movie.year.toString(),
                            color = Color.LightGray
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .background(Color.DarkGray, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = movie.duration,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    androidx.compose.material3.Divider(
                        color = Color.DarkGray.copy(alpha = 0.5f),
                        thickness = 1.dp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Watch Now & Fullscreen Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Watch Now Button
                        Button(
                            onClick = {
                                if (!isVideoVisible) {
                                    requestPlayback(enterFullscreen = false)
                                } else {
                                    // After the video ended (e.g. Up next cancelled), Watch
                                    // replays from the start instead of doing nothing.
                                    if (exoPlayer.playbackState == androidx.media3.common.Player.STATE_ENDED) {
                                        exoPlayer.seekTo(0)
                                        isPlayerPlaying = true
                                        exoPlayer.play()
                                    } else {
                                        isPlayerPlaying = !isPlayerPlaying
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent, // Transparent for gradient
                                contentColor = Color.White
                            ),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp), // Remove padding for full gradient
                            shape = RoundedCornerShape(25.dp) // Rounded edges like image
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                com.threepointogames.movierecap.ui.theme.GomoPrimaryPink,
                                                com.threepointogames.movierecap.ui.theme.GomoPurpleMid
                                            )
                                        ),
                                        shape = RoundedCornerShape(25.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (isPlayerPlaying) PauseIcon else Icons.Default.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            isPlayerPlaying -> stringResource(R.string.detail_watching)
                                            !isVideoVisible && canResume && savedProgress != null ->
                                                stringResource(R.string.detail_resume, ResumeRules.formatPosition(savedProgress.positionMs))
                                            else -> stringResource(R.string.detail_watch_now)
                                        },
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Fullscreen Button
                        Button(
                            onClick = {
                                // Fullscreen Button Click - Check for Ad
                                if (!isVideoVisible) {
                                    requestPlayback(enterFullscreen = true)
                                } else {
                                    // Video already visible, just toggle fullscreen
                                    isFullscreen = true
                                }
                            },
                            modifier = Modifier
                                .size(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF333333),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                        ) {
                            Icon(FullscreenIcon, contentDescription = stringResource(R.string.detail_fullscreen))
                        }


                        // Favorite Button
                        val scale by animateFloatAsState(
                            targetValue = if (isFavorite) 1.2f else 1.0f,
                            animationSpec = tween(durationMillis = 300),
                            label = "Heart Animation"
                        )

                        Button(
                            onClick = {
                                isFavorite = !isFavorite
                                if (isFavorite) {
                                    com.threepointogames.movierecap.util.FavoritesManager.addFavorite(
                                        context,
                                        movie.id
                                    )
                                } else {
                                    com.threepointogames.movierecap.util.FavoritesManager.removeFavorite(
                                        context,
                                        movie.id
                                    )
                                }
                            },
                            modifier = Modifier
                                .size(50.dp)
                                .scale(scale),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF333333),
                                contentColor = if (isFavorite) Color.Red else Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = stringResource(R.string.detail_favorite),
                                tint = if (isFavorite) Color.Red else Color.White
                            )
                        }


                    }

                    // "Start over" for a movie with saved progress: plays from 0, normal gating.
                    if (!isVideoVisible && canResume) {
                        TextButton(
                            onClick = { requestPlayback(enterFullscreen = false, allowResume = false) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.detail_start_over),
                                color = Color.LightGray,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    DownloadButton(
                        movie = movie,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = movie.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.9f),
                        lineHeight = 24.sp
                    )

                    Spacer(modifier = Modifier.height(32.dp))
                    
                    CommentsSection(movie = movie)
        }
    }

}
}

/** Comments list + composer for a movie. Split out of DetailScreen to keep that method
 * under ART's verifier limits. */
@Composable
private fun CommentsSection(movie: Movie) {
    val context = LocalContext.current
    // Comments State
    var comments by remember { mutableStateOf<List<Comment>>(emptyList()) }
    var isLoadingComments by remember { mutableStateOf(true) }
    var commentText by remember { mutableStateOf("") }
    var isPosting by remember { mutableStateOf(false) }
    var replyingTo by remember { mutableStateOf<Comment?>(null) } // State for reply context
    val userName = remember { UserManager.getUsername(context) }
    val repository = remember { MovieRepository(context) }

    // Fetch Comments
    LaunchedEffect(movie.id) {
        isLoadingComments = true
        comments = repository.getComments(movie.id)
        isLoadingComments = false
    }
    Column {
                    // Comments Section
                    Text(
                        text = stringResource(R.string.comments_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))

                    // Comment Input (Main - Root Comments)
                    if (replyingTo == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextField(
                                value = commentText,
                                onValueChange = { if (it.length <= 280) commentText = it },
                                placeholder = { Text(stringResource(R.string.comments_add_placeholder), color = Color.Gray, style = MaterialTheme.typography.bodyMedium) },
                                modifier = Modifier.weight(1f),
                                supportingText = {
                                    if (commentText.length > 200) {
                                        Text(
                                            text = stringResource(R.string.comments_counter, commentText.length, 280),
                                            color = if (commentText.length == 280) Color.Red else Color.LightGray,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = androidx.compose.ui.text.style.TextAlign.End
                                        )
                                    }
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF2A2A2A),
                                    unfocusedContainerColor = Color(0xFF2A2A2A),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent
                                ),
                                shape = RoundedCornerShape(24.dp),
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            
                            IconButton(
                                onClick = {
                                    if (commentText.isNotBlank() && !isPosting) {
                                        isPosting = true
                                    }
                                },
                                enabled = commentText.isNotBlank() && !isPosting,
                                modifier = Modifier.size(48.dp)
                            ) {
                               if (isPosting) {
                                   CircularProgressIndicator(
                                       modifier = Modifier.size(24.dp),
                                       color = com.threepointogames.movierecap.ui.theme.GomoPrimaryPink,
                                       strokeWidth = 2.dp
                                   )
                               } else {
                                   Icon(
                                       Icons.Default.Send, 
                                       contentDescription = stringResource(R.string.comments_send),
                                       tint = if (commentText.isNotBlank()) com.threepointogames.movierecap.ui.theme.GomoPrimaryPink else Color.Gray
                                   )
                               }
                            }
                        }
                    }
                    
                    // Hack to launch effect when posting
                    LaunchedEffect(isPosting) {
                        if (isPosting) {
                             val success = if (replyingTo != null) {
                                 repository.addReply(movie.id, replyingTo!!.id, commentText, userName)
                             } else {
                                 repository.addComment(movie.id, commentText, userName)
                             }
                             
                             if (success) {
                                 commentText = ""
                                 replyingTo = null
                                 comments = repository.getComments(movie.id)
                             } else {
                                 // Failure was previously swallowed: the spinner stopped, the
                                 // text stayed, nothing was said, and users re-tapped Send and
                                 // double-posted.
                                 android.widget.Toast.makeText(
                                     context,
                                     context.getString(R.string.comments_post_failed),
                                     android.widget.Toast.LENGTH_LONG
                                 ).show()
                             }
                             isPosting = false
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    if (isLoadingComments) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = com.threepointogames.movierecap.ui.theme.GomoPrimaryPink)
                        }
                    } else {
                        if (comments.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    stringResource(R.string.comments_empty),
                                    color = Color.Gray,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        } else {
                            comments.forEach { comment ->
                                Column(
                                    modifier = Modifier
                                        .padding(vertical = 1.dp)
                                        .fillMaxWidth()
                                        .background(Color(0xFF20162C), RoundedCornerShape(12.dp))
                                        .padding(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        // Avatar Circle
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(
                                                    com.threepointogames.movierecap.ui.theme.GomoPurpleMid.copy(alpha=0.3f), 
                                                    CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = comment.userName.take(1).uppercase(),
                                                color = com.threepointogames.movierecap.ui.theme.GomoPrimaryPink,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                        }
                                        
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = comment.userName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White.copy(alpha = 0.8f),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                        // Optional: Time ago
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                    
                                    // Reply/Cancel Buttons
                                    if (replyingTo?.id == comment.id) {
                                        // Inline Input
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextField(
                                                value = commentText,
                                                onValueChange = { if (it.length <= 280) commentText = it },
                                                placeholder = { Text(stringResource(R.string.comments_reply_placeholder, comment.userName), color = Color.Gray, style = MaterialTheme.typography.bodySmall) },
                                                modifier = Modifier.weight(1f),
                                                supportingText = {
                                                    if (commentText.length > 200) {
                                                        Text(
                                                            text = stringResource(R.string.comments_counter, commentText.length, 280),
                                                            color = if (commentText.length == 280) Color.Red else Color.LightGray,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.fillMaxWidth(),
                                                            textAlign = androidx.compose.ui.text.style.TextAlign.End
                                                        )
                                                    }
                                                },
                                                colors = TextFieldDefaults.colors(
                                                    focusedContainerColor = Color.Black.copy(alpha=0.3f),
                                                    unfocusedContainerColor = Color.Black.copy(alpha=0.3f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White,
                                                    focusedIndicatorColor = Color.Transparent,
                                                    unfocusedIndicatorColor = Color.Transparent,
                                                    disabledIndicatorColor = Color.Transparent
                                                ),
                                                shape = RoundedCornerShape(16.dp),
                                                textStyle = MaterialTheme.typography.bodySmall
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            IconButton(
                                                onClick = {
                                                    if (commentText.isNotBlank() && !isPosting) {
                                                        isPosting = true
                                                    }
                                                },
                                                enabled = commentText.isNotBlank() && !isPosting,
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                               if (isPosting) {
                                                   CircularProgressIndicator(
                                                       modifier = Modifier.size(20.dp),
                                                       color = com.threepointogames.movierecap.ui.theme.GomoSecondaryMint,
                                                       strokeWidth = 2.dp
                                                   )
                                               } else {
                                                   Icon(
                                                       Icons.Default.Send, 
                                                       contentDescription = stringResource(R.string.comments_send_reply),
                                                       tint = if (commentText.isNotBlank()) com.threepointogames.movierecap.ui.theme.GomoSecondaryMint else Color.Gray
                                                   )
                                               }
                                            }
                                        }
                                        // Cancel Button
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(onClick = { 
                                                replyingTo = null
                                                commentText = "" // Clear draft on cancel?
                                            }) {
                                                Text(stringResource(R.string.action_cancel), color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }

                                    } else {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(onClick = { 
                                                replyingTo = comment 
                                                commentText = "" // Start fresh
                                            }) {
                                                Text(stringResource(R.string.comments_reply), color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }

                                    // Render Replies
                                    if (comment.replies.isNotEmpty()) {
                                        comment.replies.values.sortedBy { it.timestamp }.forEach { reply ->
                                            Row(modifier = Modifier.padding(start = 16.dp, top = 8.dp)) {
                                                // Small connector line (visual only, simplified)
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .height(30.dp)
                                                        .background(Color.Gray.copy(alpha=0.3f))
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = reply.userName,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = com.threepointogames.movierecap.ui.theme.GomoSecondaryMint.copy(alpha=0.8f)
                                                        )
                                                    }
                                                    Text(
                                                        text = reply.text,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = Color.White.copy(alpha=0.8f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
    }
}

/** The fullscreen player dialog (landscape by default). [overlay] draws over the video. */
@Composable
private fun FullscreenPlayerDialog(
    exoPlayer: ExoPlayer,
    landscape: Boolean,
    onToggleOrientation: () -> Unit,
    onExit: () -> Unit,
    controllerEnabled: Boolean = true,
    overlay: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {}
) {
    val context = LocalContext.current
    // Fullscreen used to stay in portrait, so a 16:9 video was letterboxed into a sliver
    // barely larger than the inline player — "fullscreen" that wasn't. Rotating to
    // landscape for the duration makes the video fill the long edge, with no cropping.
    // The original orientation is restored on dispose, so backing out, or the screen
    // going away, puts the activity back as it was.
    val fullscreenActivity = context as? android.app.Activity

    // Capture and restore the activity's own orientation exactly once, so leaving
    // fullscreen by any route puts it back as it was.
    DisposableEffect(Unit) {
        val previousOrientation = fullscreenActivity?.requestedOrientation
        onDispose {
            fullscreenActivity?.requestedOrientation = previousOrientation
                ?: android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Landscape is the default because it makes a 16:9 recap far larger, but portrait
    // fullscreen is still useful one-handed, so the viewer can switch.
    LaunchedEffect(landscape) {
        fullscreenActivity?.requestedOrientation = if (landscape) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = { onExit() },
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        // The activity handles rotation itself (configChanges in the manifest), so the
        // dialog's window is NOT re-measured when the orientation flips — it keeps its
        // old width and the screen behind shows through at the edges. Reading the
        // configuration here ties this scope to orientation changes, and the SideEffect
        // then resizes the existing window. Recreating the dialog instead (via `key`)
        // also works visually but detaches the PlayerView's surface for good, leaving a
        // black video, so the window is resized in place.
        val currentOrientation = androidx.compose.ui.platform.LocalConfiguration.current.orientation
        // In landscape the display cutout sits on a long edge, and the dialog window
        // stops short of it by default — leaving a strip where the screen underneath
        // shows through. Draw edge to edge instead.
        val dialogWindow = (androidx.compose.ui.platform.LocalView.current.parent
            as? androidx.compose.ui.window.DialogWindowProvider)?.window
        // The window was inset by the status bar, so the player started below it and ran
        // to the bottom edge — the video sat low rather than centred, with ~156px of
        // black above it and none below. Hiding the system bars lets the player cover
        // the whole screen, which centres the video and gets the clock and battery off
        // the picture. Swiping brings the bars back temporarily.
        DisposableEffect(dialogWindow) {
            val decor = dialogWindow?.decorView
            val controller = if (dialogWindow != null && decor != null) {
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                androidx.core.view.WindowCompat.getInsetsController(dialogWindow, decor)
            } else null
            controller?.apply {
                hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat
                    .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
            onDispose {
                controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }

        androidx.compose.runtime.SideEffect {
            @Suppress("UNUSED_EXPRESSION") currentOrientation
            dialogWindow?.let { win ->
                win.setLayout(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    win.attributes = win.attributes.apply {
                        layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams
                            .LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            VideoPlayer(
                exoPlayer = exoPlayer,
                onFullscreenClick = { onExit() },
                modifier = Modifier.fillMaxSize(),
                controllerEnabled = controllerEnabled
            )

            // Fullscreen had no back affordance at all: the only way out was the shrink
            // icon inside the player controls, which auto-hides, or a system Back gesture.
            IconButton(
                onClick = { onExit() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    .zIndex(10f)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = stringResource(R.string.detail_exit_fullscreen),
                    tint = Color.White
                )
            }

            // Orientation toggle. Landscape is the default since it makes the video far
            // larger, but portrait fullscreen is easier one-handed, so let the viewer pick.
            IconButton(
                onClick = { onToggleOrientation() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    .zIndex(10f)
            ) {
                Icon(
                    painter = androidx.compose.ui.res.painterResource(
                        id = com.threepointogames.movierecap.R.drawable.ic_screen_rotation
                    ),
                    contentDescription = if (landscape) {
                        stringResource(R.string.detail_switch_portrait)
                    } else {
                        stringResource(R.string.detail_switch_landscape)
                    },
                    tint = Color.White
                )
            }
            overlay()
        }
    }
}

private const val UP_NEXT_COUNTDOWN_SEC = 5

/** "Up next" card drawn over the player when a video ends. */
@Composable
private fun UpNextOverlay(
    next: Movie,
    secondsLeft: Int,
    onPlayNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .zIndex(5f)
            .background(Color.Black.copy(alpha = 0.85f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .width(128.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(6.dp))
            ) {
                com.threepointogames.movierecap.ui.components.MoviePosterImage(
                    movie = next,
                    preferFeatured = false,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = com.threepointogames.movierecap.ui.pluralString(R.plurals.up_next_in, secondsLeft, secondsLeft),
                    color = Color.LightGray,
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = next.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onPlayNow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = com.threepointogames.movierecap.ui.theme.GomoPrimaryPink,
                            contentColor = Color.White
                        ),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.up_next_play_now), fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(onClick = onCancel, modifier = Modifier.height(36.dp)) {
                        Text(stringResource(R.string.action_cancel), color = Color.LightGray, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/** Hero artwork stand-in when the detail thumbnail is missing or fails to load. */
@Composable
private fun DetailThumbnailFallback() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.DarkGray),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.5f),
            modifier = Modifier.size(64.dp)
        )
    }
}

// Helper function to shift Subtitle timestamps (VTT uses . and SRT uses ,)
fun shiftSubtitleTimestamps(content: String, delayMs: Long): String {
    // Regex matches "MM:SS.mmm" or "HH:MM:SS.mmm" or with comma for SRT
    val pattern = Pattern.compile("(\\d{2,}:)?(\\d{2}):(\\d{2})([.,])(\\d{3})")
    val matcher = pattern.matcher(content)
    val sb = StringBuffer()

    while (matcher.find()) {
        try {
            val hours = matcher.group(1)?.removeSuffix(":")?.toLong() ?: 0L
            val minutes = matcher.group(2)?.toLong() ?: 0L
            val seconds = matcher.group(3)?.toLong() ?: 0L
            val separator = matcher.group(4) ?: "."
            val millis = matcher.group(5)?.toLong() ?: 0L

            val originalTimeMs =
                (hours * 3600000) + (minutes * 60000) + (seconds * 1000) + millis
            val newTimeMs = (originalTimeMs + delayMs).coerceAtLeast(0)

            val newHours = newTimeMs / 3600000
            val newMinutes = (newTimeMs % 3600000) / 60000
            val newSeconds = (newTimeMs % 60000) / 1000
            val newMillis = newTimeMs % 1000

            val newTimeStr = if (newHours > 0 || matcher.group(1) != null) {
                String.format(
                    "%02d:%02d:%02d%s%03d",
                    newHours,
                    newMinutes,
                    newSeconds,
                    separator,
                    newMillis
                )
            } else {
                String.format("%02d:%02d%s%03d", newMinutes, newSeconds, separator, newMillis)
            }

            matcher.appendReplacement(sb, newTimeStr)
        } catch (e: Exception) {
            // If parsing fails, preserve original
        }
    }
    matcher.appendTail(sb)
    return sb.toString()
}
