package com.threepointogames.movierecap

import com.threepointogames.movierecap.R

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.threepointogames.movierecap.model.Movie
import com.threepointogames.movierecap.ui.screens.AllMoviesScreen
import com.threepointogames.movierecap.ui.screens.DetailScreen
import com.threepointogames.movierecap.ui.screens.HomeScreen
import com.threepointogames.movierecap.ui.theme.MovieRecapTheme
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

private const val DETAILS_ROUTE = "details?autoplay={autoplay}&fullscreen={fullscreen}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            com.threepointogames.movierecap.util.AnalyticsManager.initialize(androidx.compose.ui.platform.LocalContext.current)
            // Ad preloading happens in ConsentManager once consent allows ad requests.


            MovieRecapTheme {
                val navController = rememberNavController()
                
                // Using a simple state to pass data or we could pass arguments in route.
                // For simplicity and to avoid serialization issues in route arguments for complex objects
                // we can just stick to ID passing or simple storage. 
                // But since our Movie list is loaded in Home, passing it to Detail via route arg is standard pattern 
                // but requires serialization.
                // Let's implement a simple memory storage for this MVP or pass ID and reload (but we don't have reloading by ID easily setup).
                // I will pass the Movie object by saving it temporarily in a shared state or just serialize it to URL param.
                
                // Simplest for MVP: Single Activity State
                // Hoist State for Stability
                val context = androidx.compose.ui.platform.LocalContext.current
                val repository = remember { com.threepointogames.movierecap.data.MovieRepository(context) }
                // Load and shuffle ONCE
                var allMovies by remember { mutableStateOf<List<Movie>>(emptyList()) }
                var isLoadingMovies by remember { mutableStateOf(true) }
                // Bumping this re-runs the load, which is what makes Retry possible.
                var loadAttempt by remember { mutableStateOf(0) }

                // Stale-while-revalidate: the cached catalogue arrives first (Home renders with
                // no spinner), then the network copy replaces it. The repository keeps the
                // order stable across the two, so rows don't jump when the refresh lands.
                androidx.compose.runtime.LaunchedEffect(loadAttempt) {
                    isLoadingMovies = true
                    try {
                        repository.movieUpdates().collect { loaded ->
                            allMovies = loaded
                        }
                    } catch (e: Exception) {
                        // With a cached list already shown this is a silent failed refresh;
                        // with nothing shown, Home falls through to the offline/Retry screen.
                        e.printStackTrace()
                    } finally {
                        isLoadingMovies = false
                    }
                }

                var selectedMovie by remember { mutableStateOf<Movie?>(null) }

                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            movies = allMovies,
                            isLoading = isLoadingMovies,
                            onMovieClick = { movie ->
                                selectedMovie = movie
                                navController.navigate("details")
                            },
                            onSeeAllClick = {
                                navController.navigate("all_movies")
                            },
                            onCategorySeeAllClick = { category ->
                                navController.navigate("category/${category}")
                            },
                            onDownloadsSeeAllClick = {
                                navController.navigate("downloads")
                            },
                            onRetry = { loadAttempt++ }
                        )
                    }
                    composable(
                        DETAILS_ROUTE,
                        arguments = listOf(
                            androidx.navigation.navArgument("autoplay") {
                                type = androidx.navigation.NavType.BoolType; defaultValue = false
                            },
                            androidx.navigation.navArgument("fullscreen") {
                                type = androidx.navigation.NavType.BoolType; defaultValue = false
                            }
                        )
                    ) { entry ->
                        // Pin the movie per back-stack entry so a details entry that is being
                        // replaced (autoplay next) is not rebound to the next movie mid-exit.
                        val entryMovie = remember { selectedMovie }
                        DetailScreen(
                            movie = entryMovie,
                            onBack = { navController.popBackStack() },
                            allMovies = allMovies,
                            autoStart = entry.arguments?.getBoolean("autoplay") ?: false,
                            startFullscreen = entry.arguments?.getBoolean("fullscreen") ?: false,
                            onPlayNext = { next, fullscreen ->
                                selectedMovie = next
                                // Replace this details entry so Back returns to where the
                                // user came from, not through a chain of details screens.
                                navController.navigate("details?autoplay=true&fullscreen=$fullscreen") {
                                    popUpTo(DETAILS_ROUTE) { inclusive = true }
                                }
                            }
                        )
                    }
                    composable("all_movies") {
                        AllMoviesScreen(
                            movies = allMovies, // Pass stable list here too
                            onMovieClick = { movie ->
                                selectedMovie = movie
                                navController.navigate("details")
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("downloads") {
                        com.threepointogames.movierecap.ui.screens.DownloadsScreen(
                            allMovies = allMovies,
                            onMovieClick = { movie ->
                                selectedMovie = movie
                                navController.navigate("details")
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        "category/{categoryName}",
                        arguments = listOf(androidx.navigation.navArgument("categoryName") { type = androidx.navigation.NavType.StringType })
                    ) { backStackEntry ->
                        val categoryName = backStackEntry.arguments?.getString("categoryName") ?: "Movies"
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val categoryMovies = remember(allMovies, categoryName) {
                            if (categoryName == "Recently Watched") {
                                val historyIds = com.threepointogames.movierecap.util.WatchHistoryManager.getWatchedMovieIds(context)
                                allMovies.filter { it.id in historyIds }
                                    .sortedBy { historyIds.indexOf(it.id) }
                            } else if (categoryName == "Favorites") {
                                val favoriteIds = com.threepointogames.movierecap.util.FavoritesManager.getFavoriteMovieIds(context)
                                allMovies.filter { it.id in favoriteIds }
                                    .sortedBy { favoriteIds.indexOf(it.id) }
                            } else if (categoryName == "Recently Added") {
                                allMovies.sortedByDescending { it.updatedAt ?: 0L }
                            } else {
                                allMovies.filter { it.categories.contains(categoryName) }
                            }
                        }
                        
                        AllMoviesScreen(
                            movies = categoryMovies,
                            // Built-in rows are route keys; backend category names stay as-is.
                            title = when (categoryName) {
                                "Recently Watched" -> androidx.compose.ui.res.stringResource(R.string.section_recently_watched)
                                "Favorites" -> androidx.compose.ui.res.stringResource(R.string.section_my_favorites)
                                "Recently Added" -> androidx.compose.ui.res.stringResource(R.string.section_recently_added)
                                else -> categoryName
                            },
                            onMovieClick = { movie ->
                                selectedMovie = movie
                                navController.navigate("details")
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
        // Must stay after setContent: the UMP SDK starts background work that can race with the
        // window's first layout inflation. Called earlier, it intermittently crashed onCreate with
        // "Window couldn't find content container view" when the activity was reopened.
        com.threepointogames.movierecap.util.ConsentManager.gatherConsent(this)
    }
}
