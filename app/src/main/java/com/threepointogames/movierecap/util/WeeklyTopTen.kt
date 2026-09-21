package com.threepointogames.movierecap.util

import android.content.Context
import android.telephony.TelephonyManager
import com.threepointogames.movierecap.model.Movie
import java.util.Locale
import java.util.Random
import java.util.TimeZone

/**
 * Picks the home screen's weekly Top 10.
 *
 * The app has no aggregated viewing data — watch history never leaves the device — so this is
 * a random selection, not a popularity ranking. The randomness is seeded by (week, country):
 * everyone in a country sees the same ten for the whole week, across restarts and devices, and
 * the list rotates every Monday. When no country resolves, everyone shares one global list.
 */
object WeeklyTopTen {
    private const val DAY_MS = 86_400_000L

    /** Country names that read naturally with a definite article: "the Philippines", "the United States". */
    private val TAKES_THE = setOf(
        "PH", "US", "GB", "NL", "AE", "BS", "GM", "DO", "CF", "KM",
        "MV", "MH", "SB", "VA", "KY", "VG", "VI", "FO", "FK", "TC"
    )

    /**
     * Weeks since the epoch, rolling over at local midnight on Monday. java.time is not available
     * on API 24-25 without desugaring, so this is plain epoch-day arithmetic: epoch day 0 was a
     * Thursday, and the +3 shifts the boundary to Monday.
     */
    fun weekIndex(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val localEpochDay = Math.floorDiv(nowMillis + timeZone.getOffset(nowMillis), DAY_MS)
        return Math.floorDiv(localEpochDay + 3, 7)
    }

    fun pick(movies: List<Movie>, countryCode: String?, weekIndex: Long): List<Movie> {
        // The catalog is shuffled on every launch, so sort to a stable order before the seeded
        // shuffle — otherwise the same seed would produce a different list each time. Then drop
        // duplicate titles (the catalog carries several) so no film appears twice in one Top 10.
        val unique = movies
            .sortedBy { it.id }
            .distinctBy { it.title.trim().lowercase(Locale.ROOT) }
        // String.hashCode is specified by the JVM, so the seed is identical on every device.
        val seed = "$weekIndex-${countryCode ?: "XX"}".hashCode().toLong()
        return unique.shuffled(Random(seed)).take(10)
    }

    /**
     * The viewer's country as an upper-case ISO code: mobile network first, then SIM, then device
     * locale. Needs no permission and makes no network call.
     */
    fun detectCountry(context: Context): String? {
        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        return listOf(
            telephony?.networkCountryIso,
            telephony?.simCountryIso,
            Locale.getDefault().country
        ).firstNotNullOfOrNull { normalizeCountry(it) }
    }

    /**
     * An upper-case ISO 3166 code, or null if [code] is not a real country. Blank, unknown and
     * non-country codes all count as "not detected" and fall back to the global list — without
     * this, "ZZ" displayed as "Unknown Region" and "EU" as "European Union" in the title.
     */
    fun normalizeCountry(code: String?): String? =
        code?.trim()?.uppercase(Locale.ROOT)?.takeIf { it in ISO_COUNTRIES }

    private val ISO_COUNTRIES: Set<String> = Locale.getISOCountries().toSet()

    fun title(countryCode: String?): String {
        val code = normalizeCountry(countryCode) ?: return "Top 10 Global Movie Recaps This Week"
        val name = Locale("", code).getDisplayCountry(Locale.ENGLISH)
        val article = if (code in TAKES_THE) "the " else ""
        return "Top 10 Movie Recaps in $article$name This Week"
    }
}
