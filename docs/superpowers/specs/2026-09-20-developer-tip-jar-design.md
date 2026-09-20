# Developer Tip Jar — Design Spec

**Date:** 2026-09-20
**Status:** Approved for implementation

---

## Context

The app has two paid products, both non-consumable lifetime unlocks: `remove_ads_lifetime` and `unlimited_downloads_lifetime`. Neither gives users who simply like the app a way to support its development beyond those one-time purchases.

This feature adds a donation section — a "buy the developer a coffee" tip jar — reachable from the home top bar. It offers five tiers at escalating amounts. A tip unlocks nothing: it is a pure thank-you, deliberately kept separate from the two paid products so it neither competes with nor undercuts them.

Google Play policy requires developer tips to go through Play Billing, so each tier is a real in-app product. Unlike the existing two, tips are **consumable** — a user must be able to tip the same amount more than once.

---

## Decisions Made

| Question | Decision |
|---|---|
| Number of tiers | 5 — Coffee, Donut, Pizza, Burger, Feast |
| What a tip unlocks | Nothing. Pure thank-you, no ad removal, no badge, no persisted supporter state |
| Entry point | Third icon in the home top bar, after Search and Cart |
| Entry point icon | Coffee cup, white, 26.dp — matching its two neighbours |
| Tier icons | System emoji (☕🍩🍕🍔🎁) rather than hand-authored vector XML |
| Purchase type | Consumable, so tips repeat |
| Prices | Set in Play Console; the app only ever displays Play's localized `formattedPrice` |
| Dialog styling | Matches `DownloadLimitDialog` — white rounded card, purple accent, close X |

### Why emoji rather than vector XML

The existing dialogs use hand-authored XML drawables (`ic_download`, `ic_infinity`, `ic_lock`) because they are simple monochrome glyphs tinted purple. Food icons are not that — a coffee cup, donut and pizza slice drawn as XML paths would be markedly worse than the system emoji, which Android ships as Noto Color Emoji on every supported device. The existing XML icons are untouched.

### Why prices are never hardcoded

`DownloadLimitDialog` falls back to a hardcoded `"$4"` when Play has not returned a price. For a tip jar that fallback is a liability: five tiers with wrong or non-localized amounts misrepresent what the user will be charged. Instead a tier with no fetched price renders a muted "—" and is not tappable.

---

## Architecture

### New file: `ui/components/TipJarDialog.kt`

Styled to match `DownloadLimitDialog`: full-screen scrim, 340.dp white card with 24.dp corners, close X top-right, shared purple palette.

**Layout:**
- Coffee emoji in a light-purple circle (80.dp), mirroring the existing icon treatment
- Title "Support the Developer"
- Subtitle explaining tips keep the app running and unlock nothing
- Five tier rows in a scrollable `Column` (needed — five rows exceed a small phone's dialog height)
- Footer: "Secure payment via Google Play"

**Each tier row** is a bordered, rounded, tappable card: emoji, tier name, and the localized price pulled live from Play. A tier whose price has not been fetched shows "—" and does not respond to taps.

**Thank-you state.** When `PurchaseManager.tipThanksPending` is true, the tier list is replaced in place by a thank-you panel. Dismissing the dialog clears the flag.

### Changed file: `util/PurchaseManager.kt`

**New product IDs** (consumable):

| Constant | Product ID | Tier |
|---|---|---|
| `TIP_COFFEE` | `tip_coffee` | ☕ Coffee |
| `TIP_DONUT` | `tip_donut` | 🍩 Donut |
| `TIP_PIZZA` | `tip_pizza` | 🍕 Pizza |
| `TIP_BURGER` | `tip_burger` | 🍔 Burger |
| `TIP_FEAST` | `tip_feast` | 🎁 Feast |

**Targeted cleanup.** `launchPurchaseFlow` and `launchDownloadsPurchaseFlow` are today two near-identical ~40-line functions differing only in product ID and guard clause. Adding five tip products by the same pattern would produce seven copies. A private `launchFlow(activity, productId, onError)` is extracted; both existing public functions become thin wrappers over it with their guard clauses intact. **Their behavior is unchanged** — this is a deduplication, not a redesign, and Remove Ads and Unlimited Downloads keep their exact current semantics.

**New state:**
- `tipPrices: SnapshotStateMap<String, String>` — product ID → localized price
- `tipThanksPending: Boolean` (observable, private set) — true after a tip is consumed
- `fun clearTipThanks()` — called when the dialog is dismissed

**New function:** `launchTipFlow(activity, productId, onError)` — validates the ID is a known tip, then delegates to `launchFlow`.

**`handlePurchase` gains a tip branch.** Tips are consumed with `consumeAsync`, not acknowledged — consuming implicitly acknowledges, and without it Play will refuse a repeat purchase of the same tier. On a successful consume, `tipThanksPending` is set to true on the main thread. Nothing is written to SharedPreferences: a tip changes no app state.

**`fetchProductPrice` extends to all seven products** in its existing single query, routing tip prices into `tipPrices` and leaving the two existing assignments as they are.

### Changed file: `ui/screens/HomeScreen.kt`

A third `IconButton` in the top-bar `Row` (currently Search + Cart at ~line 290), gated on a new `showTipJarDialog` state, rendered alongside the existing dialogs in the `Scaffold` body.

---

## Data Flow

1. User taps the coffee icon → `showTipJarDialog = true`
2. `TipJarDialog` reads `PurchaseManager.tipPrices` and renders five tiers with live localized prices
3. User taps a tier → `PurchaseManager.launchTipFlow(activity, productId, onError)`
4. Play sheet opens → user completes purchase
5. Billing listener → `handlePurchase` → `consumeAsync` → `tipThanksPending = true`
6. Dialog recomposes into the thank-you panel
7. User dismisses → `clearTipThanks()`, `showTipJarDialog = false`

---

## Error Handling

Consistent with the existing flows:

| Condition | Behavior |
|---|---|
| Billing client not ready | Reconnect; Toast "Connecting to Google Play… Please try again in a moment." |
| Product query fails or returns empty | Toast "Not available right now. Check your connection and try again." |
| Price not yet fetched | Tier renders "—" and is not tappable |
| User cancels the Play sheet | No-op — Play reports `USER_CANCELED`, no Toast, dialog stays open |
| Consume fails | Logged; thank-you still shown, since the user was charged |

---

## Testing

The repo has no Compose UI test suite, and Play Billing cannot be exercised end to end without the products live in Play Console plus a license-test account. Verification is therefore manual, on the emulator, matching how the download feature was verified:

1. Coffee icon appears in the top bar, correctly spaced beside Search and Cart
2. Dialog opens and renders all five tiers, scrolling cleanly on a small screen
3. Each tier opens the Play sheet with the **correct SKU and price** — observed at the sheet, not purchased
4. Tiers with no fetched price show "—" and do not respond to taps
5. No crash in `logcat -b crash` throughout
6. Remove Ads and Unlimited Downloads still open their own correct Play sheets — regression check on the `launchFlow` extraction

Completing a real tip purchase and observing the thank-you panel is **out of scope for this session** and must be verified by the developer once the products are live.

---

## Prerequisites on the Developer

1. **Create five consumable in-app products in Play Console** with exactly the IDs above, and set their prices. Until then the dialog renders all five tiers as "—" and no tip can be made.
2. **Do not ship this section in a release build until those products are live**, or it is dead weight in production.

---

## Out of Scope (YAGNI)

- Tip history, running totals, or a supporter badge — a tip unlocks nothing by design
- Server-side receipt verification — no entitlement is granted, so there is nothing to forge
- Custom tip amounts — Play Billing has no arbitrary-amount product
- Recurring or subscription support
