# Weekly Top 10 Row — Design Spec

**Date:** 2026-09-21
**Status:** Approved for implementation

---

## Context

A Netflix-style "Top 10" row for the home screen: giant outlined numerals behind portrait posters, localized to the viewer's country, rotating weekly.

The app has no aggregated viewing data — `WatchHistoryManager` is per-device and never leaves it — so the list cannot reflect real popularity. It is a random selection, and it is labelled as picks rather than as a ranking of what is most watched.

---

## Decisions

| Question | Decision |
|---|---|
| Title | "Top 10 Picks in the Philippines This Week" — "Picks", not "Movies", because the list is not based on viewing data |
| "Today" vs "This Week" | This Week — the list rotates weekly, so "Today" would be false |
| Placement | After Recently Added: Hero → Top Picks → Recently Added → Top 10 |
| Selection | Deterministic shuffle seeded by (week, country) |
| Rotation | Every Monday at local midnight |
| Country source | Mobile network → SIM → device locale; no permissions, no network call |
| Badge | Red "Recently Added" when the movie is in the 20 most recently updated |

---

## Selection

`weeklyTopTen(movies, countryCode, nowMillis)`:

1. **Dedupe by normalized title.** The catalog carries 35 duplicate titles, so without this the same film could appear twice in one Top 10.
2. **Sort by `id`.** `MainActivity` shuffles the catalog on every launch, so input order is not stable. Sorting first is what makes the seeded shuffle reproducible.
3. **Shuffle with `java.util.Random(seed)`**, where the seed hashes `"$weekIndex-$country"`.
4. **Take 10.**

The same country sees the same ten for the whole week, across restarts and devices. Different countries get different lists, so the country in the title reflects something real.

**Week index.** Core-library desugaring is not enabled and `minSdk` is 24, so `java.time` is unavailable on API 24–25. The index is computed from local epoch days: `floorDiv(localEpochDay + 3, 7)`. Epoch day 0 was a Thursday, so the `+ 3` makes the index roll over on Monday.

## Country

`TelephonyManager.networkCountryIso` → `simCountryIso` → `Locale.getDefault().country`, first non-blank, upper-cased. The name comes from `Locale("", code).getDisplayCountry(Locale.ENGLISH)`.

Some country names take a definite article — *the* Philippines, *the* United States, *the* Netherlands — and some do not (*Japan*). A small set of ISO codes gets "the". If no country resolves, the title falls back to "Top 10 Picks This Week".

## Visuals

New `ui/components/TopTenSection.kt`:

- Row title in the existing section style
- `LazyRow` of ten items; each is a `Box` with a numeral behind a portrait poster
- **Numeral:** white, outline only (`TextStyle.drawStyle = Stroke`), bottom-aligned, sized close to the poster height, font padding off. Its right side is hidden behind the poster.
- **Poster:** 2:3 portrait, rounded corners
- **"10"** gets a wider slot than the single digits so it does not crowd its neighbour
- **Badge:** red pill, "Recently Added", along the poster's bottom edge
- Tapping opens the detail screen through the existing `onMovieClick`

**Poster image.** `MovieCard` already contains the image logic that took real work: prefer the local cached thumbnail, then `featuredThumbnail`, then fall back to `thumbnail` when the poster 404s (12 of 124 do), then a letter tile. That logic is extracted into a shared `MoviePosterImage` composable used by both `MovieCard` and the Top 10, so the 404 fallback lives in one place.

---

## Out of Scope

- Real popularity ranking — needs server-side aggregation the app does not have
- Per-user personalisation
- A "See All" screen for the Top 10
