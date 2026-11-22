package com.threepointogames.movierecap.ui.screens

import androidx.compose.ui.res.stringResource
import com.threepointogames.movierecap.R

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import com.threepointogames.movierecap.ui.components.MovieCard

import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.threepointogames.movierecap.data.MovieRepository
import com.threepointogames.movierecap.ui.components.DownloadLimitDialog
import com.threepointogames.movierecap.util.DownloadManager
import com.threepointogames.movierecap.util.PurchaseManager
import com.threepointogames.movierecap.model.Movie
import com.threepointogames.movierecap.ui.components.MovieCardSize
import com.threepointogames.movierecap.ui.components.MovieSection

@Composable
fun HomeScreen(
    movies: List<Movie>,
    onMovieClick: (Movie) -> Unit,
    onSeeAllClick: () -> Unit,
    onCategorySeeAllClick: (String) -> Unit,
    onDownloadsSeeAllClick: () -> Unit,
    isLoading: Boolean = true,
    onRetry: () -> Unit = {}
) {
    // Extract unique categories from all movies and sort with "Top Picks" first
    // Deduplicate movies into categories (Smart Distribution)
    val moviesByCategory = remember(movies) {
        val distribution = mutableMapOf<String, MutableList<Movie>>()
        val assignedMovieIds = mutableSetOf<String>()

        // 1. Top Picks (Priority)
        val topPicks = movies.filter { it.categories.contains("Top Picks") }
        if (topPicks.isNotEmpty()) {
            distribution["Top Picks"] = topPicks.toMutableList()
            assignedMovieIds.addAll(topPicks.map { it.id })
        }

        // 2. Distribute remaining movies to their first valid genre
        movies.forEach { movie ->
            if (movie.id !in assignedMovieIds) {
                // Find the first valid unique category
                val targetCategory = movie.categories.firstOrNull { it != "New" && it != "Top Picks" }
                if (targetCategory != null) {
                    distribution.getOrPut(targetCategory) { mutableListOf() }.add(movie)
                    assignedMovieIds.add(movie.id)
                }
            }
        }
        distribution
    }

    // Extract unique categories from keys to maintain order
    val allCategories = remember(moviesByCategory) {
        moviesByCategory.keys.toList().sortedWith(compareBy { 
            when (it) {
                "Top Picks" -> 0
                else -> 1
            }
        })
    }
    
    // Search State
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showRemoveAdsDialog by remember { mutableStateOf(false) }
    var showTipJarDialog by remember { mutableStateOf(false) }
    var showDownloadLimitDialogFor by remember { mutableStateOf<Movie?>(null) }

    // System Back closes search instead of leaving Home. Without this the app had no
    // BackHandler at all, so pressing Back while searching popped the whole activity.
    androidx.activity.compose.BackHandler(enabled = isSearchActive) {
        isSearchActive = false
        searchQuery = ""
    }

    // Analytics: Log Screen View
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        com.threepointogames.movierecap.util.AnalyticsManager.logScreenView("Home Screen")
    }

    // State for IDs (Refreshed on lifecycle events)
    var historyIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var favoriteIds by remember { mutableStateOf<List<String>>(emptyList()) }

    fun refreshIds() {
         historyIds = com.threepointogames.movierecap.util.WatchHistoryManager.getWatchedMovieIds(context)
         favoriteIds = com.threepointogames.movierecap.util.FavoritesManager.getFavoriteMovieIds(context)
    }

    // Initial load
    LaunchedEffect(Unit) {
        refreshIds()
    }
    
    // Compute lists derived from movies and IDs
    val continueWatchingMovies = remember(movies, historyIds) {
        movies.filter { it.id in historyIds }.sortedBy { historyIds.indexOf(it.id) }
    }
    
    // Continue Watching: movies with a resumable saved position, most recent first. Keyed on
    // the progress store's revision so it refreshes when the user comes back from a video.
    val progressRevision = com.threepointogames.movierecap.util.PlaybackProgressManager.revision
    val inProgress = remember(movies, progressRevision, historyIds) {
        val entries = com.threepointogames.movierecap.util.PlaybackProgressManager.inProgress(context)
        val byId = movies.associateBy { it.id }
        entries.mapNotNull { entry -> byId[entry.movieId]?.let { it to entry.fraction } }
    }
    val inProgressMovies = remember(inProgress) { inProgress.map { it.first } }
    val inProgressFraction = remember(inProgress) { inProgress.associate { it.first.id to it.second } }

    val favoriteMovies = remember(movies, favoriteIds) {
        movies.filter { it.id in favoriteIds }
    }

    val downloadedMovies = remember(DownloadManager.downloadedMovieIds.toList(), movies) {
        DownloadManager.downloadedMovieIds.mapNotNull { id ->
            movies.find { it.id == id } ?: DownloadManager.getSavedMovie(id)
        }
    }

    // 10-second rotation for Hero Movie
    var heroMovie by remember { mutableStateOf<Movie?>(null) }
    // Keyed on emptiness, not the list, so the cached -> fresh catalogue swap doesn't restart
    // the rotation and flip the hero the moment the refresh lands. The current hero is
    // re-bound to its refreshed object, and the next pick reads the latest list.
    val latestMovies by androidx.compose.runtime.rememberUpdatedState(movies)
    LaunchedEffect(movies) {
        heroMovie = heroMovie?.let { hero -> movies.firstOrNull { it.id == hero.id } }
            ?: movies.randomOrNull()
    }
    LaunchedEffect(movies.isNotEmpty()) {
        while (latestMovies.isNotEmpty()) {
            kotlinx.coroutines.delay(10000) // 10 seconds
            latestMovies.randomOrNull()?.let { heroMovie = it }
        }
    }

    // Banner Ad: Hoisted State to persist across LazyColumn recycling
    val adView = remember {
        com.google.android.gms.ads.AdView(context).apply {
            setAdSize(com.google.android.gms.ads.AdSize.BANNER)
            adUnitId = "ca-app-pub-2958975586761098/5355724210"
            setAdListener(object : com.google.android.gms.ads.AdListener() {
                override fun onAdFailedToLoad(adError: com.google.android.gms.ads.LoadAdError) {
                    android.util.Log.e("HomeScreen", "Ad failed to load: ${adError.message}")
                }
            })
        }
    }
    // Request the banner only once consent allows ad requests. Remote Config banner_enabled
    // is read once per Home composition so the slot doesn't pop in/out mid-session.
    val canRequestAds = com.threepointogames.movierecap.util.ConsentManager.canRequestAds
    val bannerEnabled = remember { com.threepointogames.movierecap.util.RemoteConfigManager.bannerEnabled }
    LaunchedEffect(canRequestAds) {
        if (canRequestAds && bannerEnabled && !com.threepointogames.movierecap.util.PurchaseManager.isAdFree) {
            adView.loadAd(com.google.android.gms.ads.AdRequest.Builder().build())
        }
    }

    // Lifecycle Owner
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current

    // Lifecycle for AdView
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> adView.resume()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> adView.pause()
                androidx.lifecycle.Lifecycle.Event.ON_DESTROY -> adView.destroy()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            adView.destroy()
        }
    }

    // Recently Added Movies (for filtering)
    // Take top 20 newest to ensure relevance, then shuffle and take 10 for variety
    // The 20 most recently updated movies. Recently Added samples its row from this pool,
    // and the Top 10 badges against the pool itself: the row is reshuffled every launch, so
    // badging against the row would make a poster's badge appear and vanish between restarts.
    val recentlyAddedPool = remember(movies) {
        movies.sortedByDescending { it.updatedAt ?: 0L }.take(20)
    }
    // Sampled by id so a background catalogue refresh (same movies, new objects) doesn't
    // reshuffle the row under the user; only a change in the pool's membership does.
    val recentlyAddedPoolIds = remember(recentlyAddedPool) { recentlyAddedPool.map { it.id } }
    val recentlyAddedSample = remember(recentlyAddedPoolIds) { recentlyAddedPoolIds.shuffled().take(10) }
    val recentlyAdded = remember(recentlyAddedSample, recentlyAddedPool) {
        val byId = recentlyAddedPool.associateBy { it.id }
        recentlyAddedSample.mapNotNull { byId[it] }
    }

    // Weekly Top 10 — a seeded random pick per (week, country); see WeeklyTopTen.
    val topTenCountry = remember { com.threepointogames.movierecap.util.WeeklyTopTen.detectCountry(context) }
    val topTenWeek = remember { com.threepointogames.movierecap.util.WeeklyTopTen.weekIndex() }
    val topTen = remember(movies, topTenCountry, topTenWeek) {
        com.threepointogames.movierecap.util.WeeklyTopTen.pick(movies, topTenCountry, topTenWeek)
    }
    // Localized: the country name comes from ICU in the UI language, and English keeps its
    // "the Philippines" article (see WeeklyTopTen.countryForTitle).
    val topTenCountryName = remember(topTenCountry, androidx.compose.ui.platform.LocalConfiguration.current) {
        com.threepointogames.movierecap.util.WeeklyTopTen.countryForTitle(topTenCountry, java.util.Locale.getDefault())
    }
    val topTenTitle = if (topTenCountryName == null) {
        stringResource(R.string.top_ten_global)
    } else {
        stringResource(R.string.top_ten_country, topTenCountryName)
    }
    val recentlyAddedIds = remember(recentlyAddedPool) { recentlyAddedPool.map { it.id }.toSet() }

    // Refresh history on resume to capture recent watches
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                 refreshIds()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }

    }

    if (movies.isEmpty() && isLoading) {
        LoadingHomeScreen()
    } else if (movies.isEmpty()) {
        // Offline with no cached movies — show downloads if available
        OfflineHomeScreen(
            downloadedMovies = downloadedMovies,
            onMovieClick = onMovieClick,
            onDownloadsSeeAllClick = onDownloadsSeeAllClick,
            onRetry = onRetry
        )
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSearchActive) {
                 // Search Bar
                 Row(
                     modifier = Modifier
                         .fillMaxWidth()
                         .background(MaterialTheme.colorScheme.background)
                         .statusBarsPadding()
                         .padding(horizontal = 16.dp, vertical = 8.dp),
                     verticalAlignment = Alignment.CenterVertically
                 ) {
                     IconButton(onClick = { 
                         isSearchActive = false 
                         searchQuery = ""
                     }) {
                         Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = Color.White)
                     }
                     TextField(
                         value = searchQuery,
                         onValueChange = { searchQuery = it },
                         placeholder = { Text(stringResource(R.string.home_search_placeholder), color = Color.Gray) },
                         modifier = Modifier.weight(1f),
                         colors = TextFieldDefaults.colors(
                             focusedContainerColor = Color.Transparent,
                             unfocusedContainerColor = Color.Transparent,
                             focusedIndicatorColor = Color.Transparent,
                             unfocusedIndicatorColor = Color.Transparent,
                             cursorColor = Color.White,
                             focusedTextColor = Color.White,
                             unfocusedTextColor = Color.White
                         ),
                         singleLine = true
                     )
                     if (searchQuery.isNotEmpty()) {
                         IconButton(onClick = { searchQuery = "" }) {
                             Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear), tint = Color.White)
                         }
                     }
                 }
            } else {
                // Custom App Bar
                Column(modifier = Modifier
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.95f))
                    .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Logo Image
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(id = com.threepointogames.movierecap.R.drawable.app_logo),
                            contentDescription = stringResource(R.string.home_logo_cd),
                            modifier = Modifier
                                .height(60.dp) 
                                .width(200.dp),
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit
                        )

                        Row {
                            IconButton(onClick = { isSearchActive = true }) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = stringResource(R.string.home_search),
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            IconButton(onClick = { showRemoveAdsDialog = true }) {
                                Icon(
                                    imageVector = Icons.Default.ShoppingCart,
                                    contentDescription = stringResource(R.string.home_remove_ads),
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            IconButton(onClick = { showTipJarDialog = true }) {
                                Icon(
                                    painter = androidx.compose.ui.res.painterResource(
                                        id = com.threepointogames.movierecap.R.drawable.ic_coffee
                                    ),
                                    contentDescription = stringResource(R.string.home_support_developer),
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            // GDPR: EEA/UK users must be able to change their ad consent.
                            if (com.threepointogames.movierecap.util.ConsentManager.isPrivacyOptionsRequired) {
                                IconButton(onClick = {
                                    (context as? android.app.Activity)?.let {
                                        com.threepointogames.movierecap.util.ConsentManager.showPrivacyOptionsForm(it)
                                    }
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = stringResource(R.string.home_privacy_options),
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                    }
                    
                    // Category Tabs removed as per request
                }
            }
        }
    ) { paddingValues ->
        // Remove Ads dialog
        if (showRemoveAdsDialog) {
            com.threepointogames.movierecap.ui.components.RemoveAdsDialog(
                onDismiss = { showRemoveAdsDialog = false }
            )
        }

        // Developer tip jar
        if (showTipJarDialog) {
            com.threepointogames.movierecap.ui.components.TipJarDialog(
                onDismiss = {
                    showTipJarDialog = false
                    PurchaseManager.clearTipThanks()
                },
                onTip = { productId ->
                    val activity = context as? android.app.Activity
                    activity?.let { act ->
                        PurchaseManager.launchTipFlow(act, productId) { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }

        // Download limit dialog
        showDownloadLimitDialogFor?.let {
            DownloadLimitDialog(
                onDismiss = { showDownloadLimitDialogFor = null },
                onUnlock = {
                    showDownloadLimitDialogFor = null
                    val activity = context as? android.app.Activity
                    activity?.let { act ->
                        PurchaseManager.launchDownloadsPurchaseFlow(act) { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }

        if (!isSearchActive) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
            // 0. Hero Section (Random)
            heroMovie?.let { movie ->
                item(key = "hero_section") {
                   com.threepointogames.movierecap.ui.components.HeroSection(
                       movie = movie,
                       onMovieClick = { selectedMovie ->
                           com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(selectedMovie.id, selectedMovie.title)
                           onMovieClick(selectedMovie)
                       }
                   )
                   Spacer(modifier = Modifier.height(16.dp))
                }
            }
            
            // Continue Watching: in-progress recaps, right after the hero. Hidden when empty.
            if (inProgressMovies.isNotEmpty()) {
                item {
                    MovieSection(
                        title = stringResource(R.string.section_continue_watching),
                        movies = inProgressMovies,
                        onMovieClick = { movie ->
                            com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(movie.id, movie.title)
                            onMovieClick(movie)
                        },
                        isInfinite = false,
                        cardSize = MovieCardSize.LANDSCAPE,
                        progressFor = { movie -> inProgressFraction[movie.id] }
                    )
                }
            }

            // Dynamically create sections for each category

            
            allCategories.forEachIndexed { categoryIndex, category ->
                item {
                    val categoryMovies = moviesByCategory[category] ?: emptyList()
                    // ... rest of code
                    val cardSize = if (category == "Top Picks") {
                        MovieCardSize.PORTRAIT
                    } else {
                        MovieCardSize.LANDSCAPE
                    }
                    MovieSection(
                        title = category,
                        movies = categoryMovies,
                        onMovieClick = { movie ->
                            com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(movie.id, movie.title)
                            onMovieClick(movie)
                        },
                        isInfinite = true,
                        cardSize = cardSize,
                        onSeeAllClick = {
                            onCategorySeeAllClick(category)
                        },
                        onDownloadClick = { movie ->
                            DownloadManager.downloadMovie(
                                movie = movie,
                                onLimitReached = { showDownloadLimitDialogFor = movie },
                                onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                            )
                        }
                    )
                }

                // Banner Ad — hidden for ad-free users. Sits after the first category
                // section, away from the hero, with clear spacing on both sides so it is
                // never flush against tappable cards (accidental clicks hurt AdMob standing).
                if (categoryIndex == 0 && bannerEnabled && !com.threepointogames.movierecap.util.PurchaseManager.isAdFree) {
                    item(key = "banner_ad") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.ad_label),
                                color = Color.Gray,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            com.threepointogames.movierecap.ui.components.ReusableAdMobBanner(
                                adView = adView
                            )
                        }
                    }
                }

                if (category == "Top Picks") {
                     if (recentlyAdded.isNotEmpty()) {
                         item {
                             MovieSection(
                                 title = stringResource(R.string.section_recently_added),
                                 movies = recentlyAdded,
                                 onMovieClick = { movie ->
                                     com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(movie.id, movie.title)
                                     onMovieClick(movie)
                                 },
                                 isInfinite = true,
                                 cardSize = MovieCardSize.LANDSCAPE,
                                 onSeeAllClick = {
                                     onCategorySeeAllClick("Recently Added")
                                 },
                                 onDownloadClick = { movie ->
                                     DownloadManager.downloadMovie(
                                         movie = movie,
                                         onLimitReached = { showDownloadLimitDialogFor = movie },
                                         onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                                     )
                                 }
                             )
                         }
                     }

                     // Weekly Top 10, directly after Recently Added
                     if (topTen.isNotEmpty()) {
                         item {
                             com.threepointogames.movierecap.ui.components.TopTenSection(
                                 title = topTenTitle,
                                 movies = topTen,
                                 recentlyAddedIds = recentlyAddedIds,
                                 onMovieClick = { movie ->
                                     com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(movie.id, movie.title)
                                     onMovieClick(movie)
                                 }
                             )
                         }
                     }
                }


            }

            // My Favorites Section
            if (favoriteMovies.isNotEmpty()) {
                item {
                    MovieSection(
                        title = stringResource(R.string.section_my_favorites),
                        movies = favoriteMovies,
                        onMovieClick = { movie ->
                            com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(movie.id, movie.title)
                            onMovieClick(movie)
                        },
                        isInfinite = false,
                        onSeeAllClick = {
                            onCategorySeeAllClick("Favorites")
                        },
                        cardSize = MovieCardSize.LANDSCAPE,
                        onDownloadClick = { movie ->
                            DownloadManager.downloadMovie(
                                movie = movie,
                                onLimitReached = { showDownloadLimitDialogFor = movie },
                                onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                            )
                        }
                    )
                }
            }



            // Recently Watched Section
            if (continueWatchingMovies.isNotEmpty()) {
                item {
                    MovieSection(
                        title = stringResource(R.string.section_recently_watched),
                        movies = continueWatchingMovies,
                        onMovieClick = { movie ->
                            com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(movie.id, movie.title)
                            onMovieClick(movie)
                        },
                        isInfinite = false,
                        onSeeAllClick = {
                            onCategorySeeAllClick("Recently Watched")
                        },
                        cardSize = MovieCardSize.LANDSCAPE,
                        onDownloadClick = { movie ->
                            DownloadManager.downloadMovie(
                                movie = movie,
                                onLimitReached = { showDownloadLimitDialogFor = movie },
                                onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                            )
                        }
                    )
                }
            }
            
            // My Downloads Section
            if (downloadedMovies.isNotEmpty()) {
                item {
                    MovieSection(
                        title = stringResource(R.string.section_my_downloads),
                        movies = downloadedMovies,
                        onMovieClick = { movie ->
                            com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(movie.id, movie.title)
                            onMovieClick(movie)
                        },
                        isInfinite = false,
                        cardSize = MovieCardSize.LANDSCAPE,
                        onSeeAllClick = { onDownloadsSeeAllClick() },
                        onDownloadClick = { movie ->
                            DownloadManager.downloadMovie(
                                movie = movie,
                                onLimitReached = { showDownloadLimitDialogFor = movie },
                                onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                            )
                        }
                    )
                }
            }

            // Add "All Movies" section at the end
            item {
                MovieSection(
                    title = stringResource(R.string.section_all_movies),
                    movies = movies,
                    onMovieClick = { movie ->
                        com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(movie.id, movie.title)
                        onMovieClick(movie)
                    },
                    isInfinite = true,
                    onSeeAllClick = {
                        com.threepointogames.movierecap.util.AnalyticsManager.logCategoryView("All Movies Bottom")
                        onSeeAllClick()
                    },
                    onDownloadClick = { movie ->
                        DownloadManager.downloadMovie(
                            movie = movie,
                            onLimitReached = { showDownloadLimitDialogFor = movie },
                            onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                        )
                    }
                )
            }
            
            // Extra padding at bottom
            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
        } else {
            // Search Results Grid
            val searchResults = movies.filter { it.title.contains(searchQuery, ignoreCase = true) }
            
            if (searchResults.isEmpty() && searchQuery.isNotEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.search_no_results, searchQuery), color = Color.White)
                }
            } else {
                LazyVerticalGrid(
                     columns = GridCells.Fixed(2),
                     contentPadding = androidx.compose.foundation.layout.PaddingValues(
                         start = 16.dp, end = 16.dp, top = paddingValues.calculateTopPadding() + 16.dp, bottom = 16.dp
                     ),
                     horizontalArrangement = Arrangement.spacedBy(16.dp),
                     verticalArrangement = Arrangement.spacedBy(16.dp),
                     modifier = Modifier.fillMaxSize()
                ) {
                     items(searchResults) { movie ->
                         MovieCard(
                             movie = movie,
                             onClick = { 
                                 com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(movie.id, movie.title)
                                 onMovieClick(movie) 
                             },
                             modifier = Modifier.fillMaxWidth()
                         )
                     }
                }
            }
        }
        }
    }
    }

@Composable
private fun OfflineHomeScreen(
    downloadedMovies: List<com.threepointogames.movierecap.model.Movie>,
    onMovieClick: (com.threepointogames.movierecap.model.Movie) -> Unit,
    onDownloadsSeeAllClick: () -> Unit,
    onRetry: () -> Unit = {}
) {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.material3.MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(40.dp))
        Text("📡", fontSize = 48.sp)
        Spacer(Modifier.height(12.dp))
        // This screen shows for ANY load failure, not just a dead network — the old copy
        // blamed the user's connection for server and parse errors too, and gave them
        // nothing to do about it.
        Text(
            stringResource(R.string.offline_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.offline_body),
            fontSize = 13.sp,
            color = Color.Gray,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        androidx.compose.material3.Button(
            onClick = onRetry,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            ),
            shape = RoundedCornerShape(24.dp)
        ) {
            Text(stringResource(R.string.action_retry), fontWeight = FontWeight.Bold, color = Color.White)
        }

        if (downloadedMovies.isNotEmpty()) {
            Spacer(Modifier.height(32.dp))
            MovieSection(
                title = stringResource(R.string.section_my_downloads),
                movies = downloadedMovies,
                onMovieClick = { movie ->
                    com.threepointogames.movierecap.util.AnalyticsManager.logMovieClick(movie.id, movie.title)
                    onMovieClick(movie)
                },
                isInfinite = false,
                cardSize = MovieCardSize.LANDSCAPE,
                onSeeAllClick = { onDownloadsSeeAllClick() }
            )
        }
    }
}
