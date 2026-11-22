package com.threepointogames.movierecap.util

import com.threepointogames.movierecap.model.Movie

/**
 * Chooses the recap to autoplay after [current] ends. Pure, so it is unit-testable.
 *
 * Preference order:
 *  1. shares current's primary category and is not in the recent watch history
 *  2. shares current's primary category (recently watched allowed)
 *  3. any other movie not in the recent watch history
 *  4. any other movie
 * Within each tier the catalogue order wins (the catalogue is shuffled once per launch).
 * Never returns [current]; returns null only when there is no other movie.
 */
object NextMoviePicker {
    /** Promotional tags rather than genres; skipped when picking the primary category. */
    private val NON_GENRE_CATEGORIES = setOf("New", "Top Picks")

    /** The movie's first real category, falling back to its first category of any kind. */
    fun primaryCategory(movie: Movie): String? =
        movie.categories.firstOrNull { it !in NON_GENRE_CATEGORIES } ?: movie.categories.firstOrNull()

    fun pick(current: Movie, all: List<Movie>, recentIds: List<String>): Movie? {
        val others = all.filter { it.id != current.id }
        if (others.isEmpty()) return null
        val recent = recentIds.toSet()
        val category = primaryCategory(current)
        val sameCategory = if (category == null) emptyList() else others.filter { category in it.categories }
        return sameCategory.firstOrNull { it.id !in recent }
            ?: sameCategory.firstOrNull()
            ?: others.firstOrNull { it.id !in recent }
            ?: others.first()
    }
}
