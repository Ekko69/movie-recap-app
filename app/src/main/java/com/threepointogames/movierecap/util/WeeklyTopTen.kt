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
     * The country the viewer is in right now, as an upper-case ISO code. Needs no permission and
     * makes no network call.
     */
    fun detectCountry(context: Context): String? {
        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        return resolveCountry(
            network = telephony?.networkCountryIso,
            timeZoneRegion = timeZoneRegion(TimeZone.getDefault().id),
            sim = telephony?.simCountryIso,
            locale = Locale.getDefault().country
        )
    }

    /**
     * The first real country among the signals, most to least indicative of where the viewer is
     * now:
     *
     * 1. **Network** — the cell network in use, so it follows the viewer when roaming.
     * 2. **Timezone** — set automatically from wherever the phone is, and still present on
     *    Wi-Fi-only phones and phones without a SIM, which have no network or SIM country.
     * 3. **SIM** — the home country, which is wrong for a traveller.
     * 4. **Locale** — the *language* setting, a last resort. Previously this came straight after
     *    SIM, so a Philippine phone with no SIM running English (US) — a very common setup
     *    there — was shown "United States".
     */
    fun resolveCountry(
        network: String?,
        timeZoneRegion: String?,
        sim: String?,
        locale: String?
    ): String? = listOf(network, timeZoneRegion, sim, locale)
        .firstNotNullOfOrNull { normalizeCountry(it) }

    /**
     * ISO country for a timezone ID, e.g. "Asia/Manila" -> "PH". UTC and Etc zones map to "001"
     * (the world), which [normalizeCountry] rejects. android.icu is available from API 24.
     */
    private fun timeZoneRegion(timeZoneId: String): String? =
        try {
            android.icu.util.TimeZone.getRegion(timeZoneId)
        } catch (e: IllegalArgumentException) {
            null
        }

    /**
     * An upper-case ISO 3166 code, or null if [code] is not a real country. Blank, unknown and
     * non-country codes all count as "not detected" and fall back to the global list — without
     * this, "ZZ" displayed as "Unknown Region" and "EU" as "European Union" in the title.
     */
    fun normalizeCountry(code: String?): String? =
        code?.trim()?.uppercase(Locale.ROOT)?.takeIf { it in ISO_COUNTRIES }

    private val ISO_COUNTRIES: Set<String> = Locale.getISOCountries().toSet()

    /** English title; the UI uses the localized string resources with [countryForTitle]. */
    fun title(countryCode: String?): String {
        val name = countryForTitle(countryCode, Locale.ENGLISH)
            ?: return "Top 10 Global Movie Recaps This Week"
        return "Top 10 Movie Recaps in $name This Week"
    }

    /**
     * The country as it reads inside the Top 10 title in [locale]'s language, or null for the
     * global list. Only English takes a definite article ("the Philippines").
     */
    fun countryForTitle(countryCode: String?, locale: Locale): String? {
        val code = normalizeCountry(countryCode) ?: return null
        val name = Locale("", code).getDisplayCountry(locale)
        val article = if (locale.language == "en" && code in TAKES_THE) "the " else ""
        return article + name
    }
}
