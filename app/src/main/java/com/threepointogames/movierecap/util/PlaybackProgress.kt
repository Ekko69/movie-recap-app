package com.threepointogames.movierecap.util

import kotlinx.serialization.Serializable

/** A saved playback position for one movie. */
@Serializable
data class PlaybackProgress(
    val movieId: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long
) {
    /** 0..1 fraction watched, or 0 when the duration is unknown. */
    val fraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/**
 * Pure rules for resume playback, kept free of Android types so they are unit-testable.
 */
object ResumeRules {
    /** Positions at or below this are not worth resuming; the user barely started. */
    const val MIN_RESUME_POSITION_MS = 10_000L

    /** At or beyond this fraction the video counts as finished and progress is dropped. */
    const val FINISHED_FRACTION = 0.95

    const val MAX_ENTRIES = 50

    /** True when the position is past the start threshold and before the finished threshold. */
    fun isResumable(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0 &&
            positionMs > MIN_RESUME_POSITION_MS &&
            positionMs < durationMs * FINISHED_FRACTION

    fun isResumable(progress: PlaybackProgress?): Boolean =
        progress != null && isResumable(progress.positionMs, progress.durationMs)

    /** True when the position means the video was (practically) watched to the end. */
    fun isFinished(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0 && positionMs >= durationMs * FINISHED_FRACTION

    /**
     * Inserts or replaces the entry for [entry]'s movie, newest first, dropping the oldest
     * entries beyond [cap].
     */
    fun upsert(
        entries: List<PlaybackProgress>,
        entry: PlaybackProgress,
        cap: Int = MAX_ENTRIES
    ): List<PlaybackProgress> =
        (listOf(entry) + entries.filter { it.movieId != entry.movieId })
            .sortedByDescending { it.updatedAt }
            .take(cap)

    /** "m:ss", or "h:mm:ss" from one hour up. */
    fun formatPosition(positionMs: Long): String {
        val totalSec = (positionMs.coerceAtLeast(0) / 1000)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}
