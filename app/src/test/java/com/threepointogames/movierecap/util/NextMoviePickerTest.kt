package com.threepointogames.movierecap.util

import com.threepointogames.movierecap.model.Movie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextMoviePickerTest {

    private fun movie(id: String, vararg categories: String) = Movie(
        id = id,
        videoURL = "https://example.com/$id.mp4",
        title = "Movie $id",
        year = 2020,
        duration = "10m",
        categories = categories.toList(),
        description = ""
    )

    private val current = movie("cur", "Action", "Thriller")

    @Test
    fun `prefers same category not recently watched`() {
        val all = listOf(current, movie("d", "Drama"), movie("a1", "Action"), movie("a2", "Action"))
        assertEquals("a2", NextMoviePicker.pick(current, all, recentIds = listOf("cur", "a1"))?.id)
    }

    @Test
    fun `same category recently watched beats other category`() {
        val all = listOf(current, movie("d", "Drama"), movie("a1", "Action"))
        assertEquals("a1", NextMoviePicker.pick(current, all, recentIds = listOf("a1"))?.id)
    }

    @Test
    fun `falls back to unwatched other movie when no category match`() {
        val all = listOf(current, movie("d1", "Drama"), movie("d2", "Comedy"))
        assertEquals("d2", NextMoviePicker.pick(current, all, recentIds = listOf("d1"))?.id)
    }

    @Test
    fun `falls back to any other movie when everything is recent`() {
        val all = listOf(current, movie("d1", "Drama"))
        assertEquals("d1", NextMoviePicker.pick(current, all, recentIds = listOf("cur", "d1"))?.id)
    }

    @Test
    fun `never picks current and returns null when alone`() {
        assertNull(NextMoviePicker.pick(current, listOf(current), emptyList()))
        assertNull(NextMoviePicker.pick(current, emptyList(), emptyList()))
    }

    @Test
    fun `primary category skips promotional tags`() {
        val m = movie("x", "Top Picks", "New", "Horror")
        assertEquals("Horror", NextMoviePicker.primaryCategory(m))
        val all = listOf(m, movie("tp", "Top Picks"), movie("h", "Horror"))
        assertEquals("h", NextMoviePicker.pick(m, all, emptyList())?.id)
        assertEquals("Top Picks", NextMoviePicker.primaryCategory(movie("y", "Top Picks")))
    }
}
