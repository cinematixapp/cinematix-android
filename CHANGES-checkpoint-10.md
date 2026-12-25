# Checkpoint 10 — content_cards projection (app side)

Baseline `4065423`; cp1…cp9 as before, cp10 is the last commit in `git log`.
`CHECKPOINT-10.diff` is the cumulative diff from the baseline. The zip carries `.git`.

**Not compiled here** (no Android SDK, Gradle or Maven route). Checked: brace/paren balance, every `repository.<member>` resolving to the interface, no Firestore type in the interface, no direct Firestore call in `ui/`, zero `!!`, original line endings.

## R1 first, as ordered

`resumePending` calls `m.resumeDownloads()` again, unconditionally, right after the timed-out loop. My checkpoint-9 note that `syncTasks()` restarts interrupted downloads was wrong: `canDownloadsRun()` needs the paused flag cleared and nothing else clears it, so a download killed with the process sat in the queue forever. The per-download stop reasons are untouched, so a row the user paused stays paused.

## The banner, reworked

It is no longer an overlay. It is the `Scaffold`'s `topBar`, so it takes its own space and pushes content down through `innerPadding` — no last row hidden on Home, Movies, Series or Search, no per-screen padding arithmetic, no dependence on `showBottomBar` and therefore no 72 dp jump when the bottom bar animates. It shows only on the five top-level routes (never on the player or details) and has an «إخفاء» that hides it for the session.

## The projection

**Card model** — `data/ContentCard.kt`, one field per card field, no extras: the original 31 plus the twelve the review added (`isLogoEnabled`, `horizontalPoster`, `top10Poster`, `description`, `alternativeTitles`, `trailerUrl`, `enableMobileCrop`, `latestSeasonPoster`, `latestSeasonBackdrop`, and the already-present `logoUrl`, `bannerNote`, `isUpcoming`). Names were checked one by one against `Content`: `logoUrl` (not `logo`), `horizontalPoster`, `top10Poster`, `trailerUrl`, `description`, `alternativeTitles`, `enableMobileCrop`, `isLogoEnabled`.

**Series art without seasons.** `toContent()` sets `poster`/`backdrop` from `latestSeasonPoster`/`latestSeasonBackdrop` when present, which is exactly what `applyLatestSeasonData` used to get by walking seasons. That is why every series tile keeps its season art on the card path.

**Path decision, from `_meta`, never from emptiness.** `content_cards/_meta` must give a `schemaVersion` equal to 1, a `cardCount` equal to the number of cards in the snapshot, and a `builtAt` inside 72 hours. Any failure means the full-document path for the whole session. A partially populated collection fails the count check; a function that stopped fails the heartbeat, which a count cannot catch. Cache snapshots are shown as a first frame but never decide; the decision comes from a server snapshot. The decision is persisted (`catalog_state.cards_mode`) so the next launch starts on the right foot, and the switch itself is a Remote Config flag `use_content_cards` (absent = on), so it can be turned off without a release.

**Fallback, all-or-nothing per session.** `CatalogMode` is `UNKNOWN → CARDS` or `LEGACY` once. The catalog list is replaced wholesale, never merged, so one list can never hold both shapes.

**Missing card for a known id.** Manual sections, pinned hero items and top-10 entries are matched by **id, then slug, then tmdbId** — the same rule as the dashboard's `extractIdString` — and an id that still resolves to nothing is fetched once as `content/{id}` (falling back to a `slug` then a `tmdbId` query), capped at 20 ids per pass. `resolveCarouselsLocally` takes those as `extras`; the default path is unchanged.

**Soon rail.** Sections whose category or id says «قريباً» now also include titles whose card says `hasUpcomingSeason` or whose `nextEpisodeAt` is in the future. On the legacy path those fields are false/0, so behaviour there is byte-for-byte what it was.

**Memory cache.** The card listener never writes `contentMemoryCache`, and `getContentFromCache` still returns only what the full-document path wrote — so nothing card-shaped can reach a caller that expects seasons. The player is handled separately below.

**Player.** `PlayerViewModel` now refetches the full series document when the catalog item it holds has no seasons (card-shaped) and the title is episodic, before building the in-player episode list. Playback itself still reads the full document, as before.

**Nothing else changed:** no content schema change, no write to `content_cards` from the client, and the `sectionIds` field is not wired to anything — there is no consumer in the app.

## Which screens read cards, and which still read full documents

**Cards (the catalog: home rails, hero, top 10, and every list built from it)**
- Home: hero, all rails, top-10 rail, «قريباً» rail — `HomeViewModel` → `getHomeSectionsFlow` / `getHeroContentFlow` / `getTop10Flow`
- Movies, Series, Kids, Ramadan — `getContentByCategoryFlow` and the same sections path
- Search and Discover, View All, Explore More — `getAllContentForSearch` and `getFilteredContentFlow`

**Full documents (unchanged)**
- Details screen — `getContentByIdFlow` / `fetchContentById`
- Player — series document plus `episodes` collection
- Similar-content rail on details — `getSimilarContentFlow` / `fetchSimilarContent` (own query on `content`)
- Watchlist — stored copies under `users_data/{uid}/watchlist`, its own source since checkpoint 1
- Comments, notifications, requests, reports, profile — Supabase and the `users`/`requests`/`reports` collections, untouched

**Fallback:** every card surface above falls back to the full-document listener for the session when `_meta` fails its three checks, when the Remote Config flag is off, or when the card listener errors.

## What I need confirmed

The twelve added field names come from the review message, not from a card the data side has written yet: `isLogoEnabled`, `horizontalPoster`, `top10Poster`, `description`, `alternativeTitles`, `trailerUrl`, `enableMobileCrop`, `latestSeasonPoster`, `latestSeasonBackdrop`, and `_meta`'s `schemaVersion`, `cardCount`, `builtAt` (`sourceMaxUpdatedAt` is read by nothing). If any name differs in the shipped card, that field reads as its default — an empty string or false — and the effect is silent. One confirmation from the data side against `card.js` closes it.
