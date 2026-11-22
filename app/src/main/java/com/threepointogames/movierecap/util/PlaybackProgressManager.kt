package com.threepointogames.movierecap.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Persists per-movie playback position + duration so a recap can be resumed, and so Home
 * can show a Continue Watching row. Stored as a JSON list in SharedPreferences, newest
 * first, capped at [ResumeRules.MAX_ENTRIES].
 */
object PlaybackProgressManager {
    private const val PREF_NAME = "playback_progress_prefs"
    private const val KEY_PROGRESS = "playback_progress"

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Bumped on every write. Compose readers (Home's Continue Watching row) key on it so the
     * row refreshes even if the detail screen's final save lands after Home resumed.
     */
    var revision by mutableStateOf(0)
        private set

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getAll(context: Context): List<PlaybackProgress> {
        val raw = prefs(context).getString(KEY_PROGRESS, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<PlaybackProgress>>(raw)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun get(context: Context, movieId: String): PlaybackProgress? =
        getAll(context).firstOrNull { it.movieId == movieId }

    /**
     * Saves the position for [movieId]. A position in the finished zone (>= 95%) clears the
     * entry instead; an unknown duration is ignored.
     */
    fun save(context: Context, movieId: String, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0) return
        if (ResumeRules.isFinished(positionMs, durationMs)) {
            clear(context, movieId)
            return
        }
        if (positionMs <= 0) return
        val updated = ResumeRules.upsert(
            getAll(context),
            PlaybackProgress(movieId, positionMs, durationMs, System.currentTimeMillis())
        )
        write(context, updated)
    }

    fun clear(context: Context, movieId: String) {
        val current = getAll(context)
        if (current.none { it.movieId == movieId }) return
        write(context, current.filter { it.movieId != movieId })
    }

    /** Resumable entries, most recently updated first. */
    fun inProgress(context: Context): List<PlaybackProgress> =
        getAll(context).filter { ResumeRules.isResumable(it) }.sortedByDescending { it.updatedAt }

    private fun write(context: Context, entries: List<PlaybackProgress>) {
        prefs(context).edit().putString(KEY_PROGRESS, json.encodeToString(entries)).apply()
        revision++
    }
}
