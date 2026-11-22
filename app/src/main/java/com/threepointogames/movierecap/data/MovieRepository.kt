package com.threepointogames.movierecap.data

import android.content.Context
import android.util.Log
import com.threepointogames.movierecap.model.Comment
import com.threepointogames.movierecap.model.Movie
import com.threepointogames.movierecap.model.Reply
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class MovieRepository(context: Context) {

    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = MovieListCache(File(appContext.filesDir, MovieListCache.FILE_NAME))

    /**
     * Stale-while-revalidate movie list. Emits the on-disk cached catalogue first (when there
     * is one) so Home renders immediately, then fetches movies.json and emits the fresh list.
     * Both emissions go through [StableOrder] against the order already shown in this
     * process, so the refresh never reshuffles visible rows.
     *
     * Throws if the network fetch fails; when the cached list was already emitted the caller
     * simply keeps showing it.
     */
    // No flowOn here on purpose: flowOn adds a buffer, and when the network fetch then fails
    // the cancellation can drop the already-emitted cached list before the collector sees it
    // (seen on device in airplane mode). Blocking work runs in withContext instead, so each
    // emission is delivered before the next step starts.
    fun movieUpdates(): Flow<List<Movie>> = flow {
        val startMs = android.os.SystemClock.elapsedRealtime()
        val cached = withContext(Dispatchers.IO) {
            cache.read()?.let { cachedJson ->
                try {
                    MovieListCache.parse(cachedJson)
                } catch (e: Exception) {
                    Log.w(TAG, "Discarding unreadable movie cache", e)
                    emptyList()
                }
            }
        }
        if (cached != null) {
            if (cached.isNotEmpty()) {
                Log.d(TAG, "Movie list cache hit: ${cached.size} movies in ${android.os.SystemClock.elapsedRealtime() - startMs} ms")
                emit(arrange(cached))
            }
        } else {
            Log.d(TAG, "Movie list cache miss")
        }

        val fresh = withContext(Dispatchers.IO) {
            val body = Http.getString(MOVIES_URL)
            val parsed = MovieListCache.parse(body) // throws on a broken payload: never cached
            if (parsed.isNotEmpty()) cache.write(body)
            parsed
        }
        Log.d(TAG, "Movie list refreshed from network: ${fresh.size} movies")
        emit(arrange(fresh))
    }

    /** One-shot network fetch (no cache). */
    suspend fun getMovies(): List<Movie> = withContext(Dispatchers.IO) {
        MovieListCache.parse(Http.getString(MOVIES_URL))
    }

    suspend fun getComments(movieId: String): List<Comment> = withContext(Dispatchers.IO) {
        try {
            val body = Http.getString("$BASE_URL/comments/$movieId.json")
            if (body.trim() == "null") return@withContext emptyList()
            json.decodeFromString<Map<String, Comment>>(body)
                .map { (key, value) -> value.copy(id = key) }
                .sortedByDescending { it.timestamp }
        } catch (e: Exception) {
            // Network or structure problem: show no comments rather than an error.
            emptyList()
        }
    }

    suspend fun addComment(movieId: String, text: String, userName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val comment = Comment(
                id = "", // Firebase generates the key
                movieId = movieId,
                userName = userName,
                text = text,
                timestamp = System.currentTimeMillis()
            )
            Http.postJson("$BASE_URL/comments/$movieId.json", json.encodeToString(comment))
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun addReply(movieId: String, commentId: String, text: String, userName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val reply = Reply(
                id = "",
                userName = userName,
                text = text,
                timestamp = System.currentTimeMillis()
            )
            Http.postJson("$BASE_URL/comments/$movieId/$commentId/replies.json", json.encodeToString(reply))
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    companion object {
        private const val TAG = "MovieRepository"
        private const val BASE_URL = "https://movie-recap-1306e-default-rtdb.firebaseio.com"
        private const val MOVIES_URL = "$BASE_URL/movies.json"

        /** Catalogue order shown in this process; shuffled once, then kept stable. */
        private var sessionOrder: List<Movie> = emptyList()

        @Synchronized
        private fun arrange(movies: List<Movie>): List<Movie> {
            sessionOrder = StableOrder.merge(sessionOrder, movies)
            return sessionOrder
        }
    }
}
