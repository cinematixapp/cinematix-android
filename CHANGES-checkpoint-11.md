# Checkpoint 11 — card model reconciled against the function

Baseline `4065423`; cp1…cp10 as before, cp11 is the last commit in `git log`.
`CHECKPOINT-11.diff` is the cumulative diff from the baseline. The zip carries `.git`.

**Not compiled here** (no Android SDK, Gradle or Maven route). Checked: brace/paren balance, every `repository.<member>` resolving to the interface, no Firestore type in the interface, no direct Firestore call in `ui/`, zero `!!`, original line endings.

## The three corrections

1. **`PROJECTION_VERSION` stays 1.** I did not raise it. The model's constant was already 1 and the gate compares card `v` against it, so with the data side set back to 1 every card is recognised instead of every card looking unknown.
2. **40 fields, all always present, types as listed.** The model has all 40 with the card's own names. Parsing treats a missing key as the type's empty value (empty string, 0, false, empty list), so a short card degrades to blanks instead of throwing; on a healthy card every key is present and this never runs.
3. **Count check is a tolerance, not equality.** `drift = |cards - cardCount|`, allowed up to `max(5, round(cardCount × 0.01))`. A stale aggregation from a content write inside the 15-minute window no longer drops the session to full documents; a half-finished backfill, which misses hundreds, still fails. The card query is the whole collection, unfiltered and unlimited, and `_meta` is skipped by id in the one place cards are iterated.

## Reconciliation — every field the card carries, and its home in the app

Names in the model are identical to the card, character for character. "→ Content" is what the UI receives after `toContent()`.

| # | Card field | Type | ContentCard | → Content |
|---|---|---|---|---|
| 1 | `v` | number | `v` | none — the version gate only; never rendered |
| 2 | `id` | string | `id` | `id` |
| 3 | `slug` | string | `slug` | `slug` |
| 4 | `tmdbId` | string | `tmdbId` | `tmdbId` |
| 5 | `title` | string | `title` | `title` |
| 6 | `originalTitle` | string | `originalTitle` | `originalTitle` |
| 7 | `alternativeTitles` | string[] | `alternativeTitles` | `alternativeTitles` (search matches it) |
| 8 | `poster` | string | `poster` | `poster` |
| 9 | `backdrop` | string | `backdrop` | `backdrop` |
| 10 | `horizontalPoster` | string | `horizontalPoster` | `horizontalPoster` |
| 11 | `top10Poster` | string | `top10Poster` | `top10Poster` |
| 12 | `logoUrl` | string | `logoUrl` | `logoUrl` |
| 13 | `isLogoEnabled` | boolean | `isLogoEnabled` | `isLogoEnabled` |
| 14 | `latestSeasonPoster` | string | `latestSeasonPoster` | `poster` (wins when non-empty — the `applyLatestSeasonData` swap) |
| 15 | `latestSeasonBackdrop` | string | `latestSeasonBackdrop` | `backdrop` (same rule) |
| 16 | `enableMobileCrop` | boolean | `enableMobileCrop` | `enableMobileCrop` |
| 17 | `description` | string | `description` | `description` (hero synopsis; the card carries a 300-char blurb, the full text stays on details) |
| 18 | `bannerNote` | string | `bannerNote` | `bannerNote` |
| 19 | `trailerUrl` | string | `trailerUrl` | `trailerUrl` (hero trailer button) |
| 20 | `type` | string | `type` | `type` |
| 21 | `categories` | string[] | `categories` | `categories` |
| 22 | `genres` | string[] | `genres` | `genres` |
| 23 | `cast` | string[] | `cast` | `cast` |
| 24 | `country` | string | `country` | `country` |
| 25 | `releaseYear` | number | `releaseYear` | `releaseYear` |
| 26 | `rating` | number | `rating` | `rating` |
| 27 | `views` | number | `views` | `views` |
| 28 | `visibility` | string | `visibility` | `visibility` (kids/adults filter) |
| 29 | `status` | string | `status` | **none** — `Content` has no content-level status; the UI only ever reads a *season's* status, and seasons are not on cards. Carried in the model for the contract, read by nothing. |
| 30 | `isUpcoming` | boolean | `isUpcoming` | `isUpcoming` (the coming-soon badge — distinct from `isScheduled`) |
| 31 | `isScheduled` | boolean | `isScheduled` | `isScheduled` (feeds `shouldDisplay`) |
| 32 | `isEpisodic` | boolean | `isEpisodic` | `cardEpisodic`, which feeds `Content.isEpisodic` |
| 33 | `seasonCount` | number | `seasonCount` | **none** — no screen shows a season count; the dashboard badges that need it read full documents by design |
| 34 | `episodeCount` | number | `episodeCount` | **none** — same reason; the episode list is built on the player from the full document |
| 35 | `latestSeasonNumber` | number | `latestSeasonNumber` | **none** — the "watch latest season" action resolves the season from the full document on details |
| 36 | `hasUpcomingSeason` | boolean | `hasUpcomingSeason` | `cardHasUpcomingSeason` (the «قريباً» rail) |
| 37 | `nextEpisodeAt` | string | `nextEpisodeAt` | `cardNextEpisodeAt`, parsed to millis («قريباً» rail, and it can drive a "next episode" label without seasons) |
| 38 | `scheduledAt` | string | `scheduledAt` | `scheduledAt` (feeds `shouldDisplay`) |
| 39 | `createdAt` | string | `createdAt` | `createdAt` (`effectiveUpdateDate`, sorting) |
| 40 | `updatedAt` | string | `updatedAt` | `updatedAt` (same) |

**Five card fields have no home in `Content`:** `v` (gate), `status`, `seasonCount`, `episodeCount`, `latestSeasonNumber`. None of them is rendered by any list, and the two counts and the season number exist for the dashboard surfaces that keep reading full documents. They stay in the model so the contract is complete and so a later screen can use them without touching the projection.

## `_meta`

Read: `schemaVersion`, `cardCount`, `builtAt`. Not read: `kind`, `countedAt`, `sourceMaxUpdatedAt`, `repairedLastRun` — they are the data side's bookkeeping and the app needs none of them. `_meta` is skipped by id wherever cards are iterated.

The 72-hour heartbeat window stays: with a 15-minute heartbeat that is 288 consecutive missed beats before the app gives up on cards.
