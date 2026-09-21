package com.threepointogames.movierecap.util

import com.threepointogames.movierecap.model.Movie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.TimeZone

class WeeklyTopTenTest {

    private val utc = TimeZone.getTimeZone("UTC")

    // Fixed instants around the week boundary. 2026-09-21 is a Monday.
    private val sunLate = 1_789_948_799_000L      // Sun 2026-09-20 23:59:59Z
    private val monStart = 1_789_948_800_000L     // Mon 2026-09-21 00:00:00Z
    private val nextSunLate = 1_790_553_599_000L  // Sun 2026-09-27 23:59:59Z
    private val nextMonStart = 1_790_553_600_000L // Mon 2026-09-28 00:00:00Z

    private fun movie(id: String, title: String = "Movie $id") = Movie(
        id = id,
        videoURL = "https://example.com/$id.mp4",
        title = title,
        year = 2020,
        duration = "10:00",
        categories = emptyList(),
        description = ""
    )

    private val catalog = (1..40).map { movie("id-%02d".format(it)) }

    @Test
    fun `week rolls over at Monday midnight`() {
        assertNotEquals(
            WeeklyTopTen.weekIndex(sunLate, utc),
            WeeklyTopTen.weekIndex(monStart, utc)
        )
    }

    @Test
    fun `whole week from Monday to Sunday shares one index`() {
        assertEquals(
            WeeklyTopTen.weekIndex(monStart, utc),
            WeeklyTopTen.weekIndex(nextSunLate, utc)
        )
        assertEquals(
            WeeklyTopTen.weekIndex(monStart, utc) + 1,
            WeeklyTopTen.weekIndex(nextMonStart, utc)
        )
    }

    @Test
    fun `week boundary follows local time, not UTC`() {
        // 2026-09-20 17:00Z is already Monday 01:00 in Manila (UTC+8)
        val sundayAfternoonUtc = 1_789_923_600_000L
        val manila = TimeZone.getTimeZone("Asia/Manila")
        assertEquals(
            WeeklyTopTen.weekIndex(monStart, utc),
            WeeklyTopTen.weekIndex(sundayAfternoonUtc, manila)
        )
    }

    @Test
    fun `returns ten movies`() {
        assertEquals(10, WeeklyTopTen.pick(catalog, "PH", 100).size)
    }

    @Test
    fun `returns everything when the catalog is smaller than ten`() {
        assertEquals(4, WeeklyTopTen.pick(catalog.take(4), "PH", 100).size)
    }

    @Test
    fun `same week and country gives the same list regardless of catalog order`() {
        // MainActivity shuffles the catalog on every launch; the pick must not depend on that.
        val a = WeeklyTopTen.pick(catalog, "PH", 100)
        val b = WeeklyTopTen.pick(catalog.shuffled(), "PH", 100)
        val c = WeeklyTopTen.pick(catalog.reversed(), "PH", 100)
        assertEquals(a, b)
        assertEquals(a, c)
    }

    @Test
    fun `different weeks give different lists`() {
        assertNotEquals(
            WeeklyTopTen.pick(catalog, "PH", 100),
            WeeklyTopTen.pick(catalog, "PH", 101)
        )
    }

    @Test
    fun `different countries give different lists`() {
        assertNotEquals(
            WeeklyTopTen.pick(catalog, "PH", 100),
            WeeklyTopTen.pick(catalog, "US", 100)
        )
    }

    @Test
    fun `duplicate titles appear at most once`() {
        // The real catalog carries several titles twice under different ids.
        val withDuplicates = catalog + listOf(
            movie("dup-a", "Anything for Jackson"),
            movie("dup-b", "Anything for Jackson"),
            movie("dup-c", "  anything FOR jackson ")
        )
        for (week in 0L until 200L) {
            val titles = WeeklyTopTen.pick(withDuplicates, "PH", week)
                .map { it.title.trim().lowercase() }
            assertEquals("week $week repeated a title", titles.size, titles.toSet().size)
        }
    }

    @Test
    fun `title names the country with the definite article where English needs it`() {
        assertEquals("Top 10 Movie Recaps in the Philippines This Week", WeeklyTopTen.title("PH"))
        assertEquals("Top 10 Movie Recaps in the United States This Week", WeeklyTopTen.title("US"))
        assertEquals("Top 10 Movie Recaps in Japan This Week", WeeklyTopTen.title("JP"))
    }

    @Test
    fun `title accepts lower-case codes as the telephony APIs return them`() {
        assertEquals("Top 10 Movie Recaps in the Philippines This Week", WeeklyTopTen.title("ph"))
    }

    @Test
    fun `title falls back to global when no country is detected`() {
        val global = "Top 10 Global Movie Recaps This Week"
        assertEquals(global, WeeklyTopTen.title(null))
        assertEquals(global, WeeklyTopTen.title(""))
        // Assert the exact output: these previously rendered as "…in Unknown Region…" and
        // "…in European Union…", which a check for the absence of the code itself missed.
        assertEquals(global, WeeklyTopTen.title("ZZ"))
        assertEquals(global, WeeklyTopTen.title("EU"))
        assertEquals(global, WeeklyTopTen.title("QQ"))
    }

    @Test
    fun `normalizeCountry keeps real ISO codes and rejects the rest`() {
        assertEquals("PH", WeeklyTopTen.normalizeCountry(" ph "))
        assertEquals(null, WeeklyTopTen.normalizeCountry("ZZ"))
        assertEquals(null, WeeklyTopTen.normalizeCountry("EU"))
        assertEquals(null, WeeklyTopTen.normalizeCountry(""))
        assertEquals(null, WeeklyTopTen.normalizeCountry(null))
    }
    @Test
    fun `Philippine phone with no SIM and English US language resolves to the Philippines`() {
        // The reported bug: with no network or SIM country, detection fell through to the
        // language setting and showed "United States". The timezone knows better.
        assertEquals("PH", WeeklyTopTen.resolveCountry(network = "", timeZoneRegion = "PH", sim = "", locale = "US"))
    }

    @Test
    fun `network country wins when there is one`() {
        assertEquals("PH", WeeklyTopTen.resolveCountry(network = "ph", timeZoneRegion = "JP", sim = "us", locale = "US"))
        // The Android emulator: a simulated US carrier on a host set to Manila time. The network
        // is what the device claims to be on, so it wins — a real Philippine SIM reports "ph".
        assertEquals("US", WeeklyTopTen.resolveCountry(network = "us", timeZoneRegion = "PH", sim = "us", locale = "US"))
    }

    @Test
    fun `timezone beats the SIM so a traveller sees where they are, not where they are from`() {
        // Filipino in Tokyo with no roaming network: SIM says home, timezone says here.
        assertEquals("JP", WeeklyTopTen.resolveCountry(network = "", timeZoneRegion = "JP", sim = "ph", locale = "US"))
    }

    @Test
    fun `a UTC timezone is not a country and is skipped`() {
        // android.icu maps UTC and Etc zones to "001", the world.
        assertEquals("PH", WeeklyTopTen.resolveCountry(network = "", timeZoneRegion = "001", sim = "ph", locale = "US"))
    }

    @Test
    fun `nothing detected means global`() {
        assertEquals(null, WeeklyTopTen.resolveCountry(network = "", timeZoneRegion = null, sim = "", locale = ""))
    }
}