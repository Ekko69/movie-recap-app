package com.threepointogames.movierecap.data

import com.threepointogames.movierecap.model.Movie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MovieListCacheTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun movie(id: String, title: String = "T$id") = Movie(
        id = id, videoURL = "https://x/$id.mp4", title = title, year = 2024,
        duration = "10:00", categories = listOf("Action"), description = "d"
    )

    @Test
    fun readReturnsNullWhenMissing() {
        assertNull(MovieListCache(File(tmp.root, "none.json")).read())
    }

    @Test
    fun writeThenReadRoundTrips() {
        val cache = MovieListCache(File(tmp.root, "sub/movies.json"))
        val body = """{"a":{"id":"a","videoURL":"v","title":"A","year":"2020","duration":"1:00","categories":[],"description":""}}"""
        assertTrue(cache.write(body))
        assertEquals(body, cache.read())
        // Overwrite replaces the previous copy and leaves no temp file behind.
        assertTrue(cache.write("null"))
        assertEquals("null", cache.read())
        assertEquals(listOf("movies.json"), File(tmp.root, "sub").list()!!.toList())
    }

    @Test
    fun blankCacheReadsAsMissing() {
        val f = File(tmp.root, "m.json").apply { writeText("  ") }
        assertNull(MovieListCache(f).read())
    }

    @Test
    fun parseHandlesWrappedBareAndNull() {
        val item = """{"id":"a","videoURL":"v","title":"A","year":2020,"duration":"1:00","categories":["X"],"description":"","extra":1}"""
        assertEquals(listOf("a"), MovieListCache.parse("""{"movies":{"a":$item}}""").map { it.id })
        assertEquals(listOf("a"), MovieListCache.parse("""{"a":$item}""").map { it.id })
        assertEquals(emptyList<Movie>(), MovieListCache.parse("null"))
    }

    @Test(expected = Exception::class)
    fun parseThrowsOnGarbage() {
        MovieListCache.parse("<html>502</html>")
    }

    @Test
    fun firstMergeShufflesOnce() {
        val fresh = listOf(movie("a"), movie("b"), movie("c"))
        val out = StableOrder.merge(emptyList(), fresh) { it.reversed() }
        assertEquals(listOf("c", "b", "a"), out.map { it.id })
    }

    @Test
    fun refreshKeepsExistingOrderAndUpdatesData() {
        val current = listOf(movie("c"), movie("a"), movie("b"))
        val fresh = listOf(movie("a", "A2"), movie("b"), movie("c"))
        // Only new movies are shuffled; here there are none.
        val out = StableOrder.merge(current, fresh) { require(it.isEmpty()); it }
        assertEquals(listOf("c", "a", "b"), out.map { it.id })
        assertEquals("A2", out[1].title)
    }

    @Test
    fun refreshDropsRemovedAndAppendsNew() {
        val current = listOf(movie("c"), movie("a"), movie("b"))
        val fresh = listOf(movie("a"), movie("d"), movie("c"), movie("e"))
        val out = StableOrder.merge(current, fresh) { it.reversed() }
        assertEquals(listOf("c", "a", "e", "d"), out.map { it.id })
    }
}
