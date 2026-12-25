# Checkpoint 12 — design-review pass on the projection

Baseline `4065423`; cp1…cp11 as before, cp12 is the last commit in `git log`.
`CHECKPOINT-12.diff` is the cumulative diff from the baseline. The zip carries `.git`.

**Not compiled here** (no Android SDK, Gradle or Maven route). Checked: brace/paren balance, every `repository.<member>` resolving to the interface, no Firestore type in the interface, no direct Firestore call in `ui/`, zero `!!`, original line endings.

## The twelve

| # | Item | Result |
|---|---|---|
| R2 | Series tiles lose the episode badge: `StandardVerticalCarousel` reads `safeMaxEpisodeNumber`, which walks seasons and falls back to `maxEpisodeNumber`, and a card has neither | **Fixed.** `toContent()` maps `episodeCount` into `Content.firestoreMaxEpisodeNumber`, which is exactly the fallback branch `getMaxEpisodeNumber` already uses. Every series tile keeps its badge on the card path. |
| R3 | The hero says «الموسم 1» for every episodic title: `HeroSection` walks seasons and falls back to 1 | **Fixed.** `latestSeasonNumber` now has a home (`Content.cardLatestSeasonNumber`), and `HeroSection` prefers it and only walks seasons when it is 0. |
| — | `status` is dropped | **Fixed.** `Content.cardStatus`. **Correction to the review:** `Content` has no work-level `status` field at all — the two `status` reads in that class are `season.status` inside `applyLatestSeasonData` and `getMaxEpisodeNumber`. So this is a new field, not a field `toContent()` was dropping. Nothing renders it today; it exists so the next status badge is not silently empty. |
| P1 | One `_meta` failure downgraded the install permanently | **Fixed.** The stored decision still decides which source to *start* on, but it no longer decides forever: when the stored value is legacy and the flag is on, every launch runs `probeCardsMeta()` — one `_meta` document read plus one `content_cards` count, no collection download — and switches to cards if the gate passes. A transient count mismatch, an old heartbeat or a fast clock costs one session, not the install. |
| P2 | A negative age passes forever | **Fixed.** The gate rejects `builtAt <= 0`, `age > 72h`, **and** `age < -5 min`; a device clock ahead by more than the skew is treated as invalid rather than as permanently fresh. |
| P3 | The 72-hour window depends on the heartbeat actually running | **Noted in this file, as asked:** the window is only safe because the writer is a daily Vercel cron. If that cron stops existing, cards go stale and the app falls back — correctly — but the app cannot tell the difference between "the cron stopped" and "the catalog stopped changing". |
| P4 | The gate compared the card count to a count the same writer produced | **Fixed.** `_meta.contentCount` is read and preferred; when absent it uses the `content` aggregate this process already computes; only when neither exists does it fall back to `cardCount`. |
| P5 | `abs()` hid the direction | **Fixed.** Two explicit branches with their own messages: more cards than works is `orphan cards` (tapping one opens empty details), fewer is `partial collection`. Same tolerance, `max(5, 1%)`, applied to each side. |
| P6 | The 20-cap dropped the same ids every pass | **Fixed.** Failed ids are memoised in `missingFetchFailed` for the session, so they stop costing reads and the next pass takes the next batch instead of the same twenty. |
| P7 | Three sequential reads per missing id inside the sections `combine` | **Fixed.** Batched: one `whereIn(documentId, 10 ids)` query, then one `whereIn("slug", …)` and one `whereIn("tmdbId", …)` only for what is still missing, ten per query, with negatives cached. One dangling id no longer costs three reads on every catalog snapshot. |
| P8 | `refreshCatalogWindow` ran on the card path and could re-attach the listener, downloading the whole collection twice | **Fixed.** It is skipped when the mode is `CARDS`. It still runs on the legacy path, where it belongs. |
| P9 | The player refetch used `seasons.isEmpty()`, which fires for series whose episodes live in the subcollection and fetches the same document twice | **Fixed.** The marker is `cardEpisodic`, which is true only for card-shaped content and always false on a full document. |
| P10 | The cards error path left screens on a spinner | **Fixed.** It now seeds an empty list when the catalog is null, exactly like the legacy error path, so the banner is the only new thing on screen. |
| P11 | The banner sat under the status bar | **Fixed.** `statusBarsPadding()` before the background. On the jump: it stays in the `Scaffold`'s `topBar` on purpose — the alternative is covering the last row of every list, which was the earlier bug. It appears only when the catalog is actually stale and it is dismissible, so the shift happens once, not on a timer loop. |
| P12 | No `latestSeasonLogoUrl` yet | **Modelled and wired.** `latestSeasonLogoUrl` is in the model and `toContent()` prefers it when non-empty, falling back to `logoUrl` (which the function already resolves from the season logo). If the data side names it differently, the field reads empty and the fallback keeps today's behaviour — nothing breaks, nothing changes. |
| — | Remote Config default | **Flipped, as decided.** Absent now means **off**: the card path is opt-in until it is proven on a device. Note the timing: the flag is read at `warmUp`, and Remote Config is only fetched in `HomeViewModel`, so a flip takes effect on the **next cold start**, not immediately. |

## Reconciliation, updated

The table from checkpoint 11 stands for the other 39 fields. What changed:

| Card field | Before | Now |
|---|---|---|
| `episodeCount` | no home | → `Content.firestoreMaxEpisodeNumber` → the series tile badge |
| `latestSeasonNumber` | no home | → `Content.cardLatestSeasonNumber` → the hero's «الموسم N» |
| `status` | no home | → `Content.cardStatus` (new field; `Content` never had a work-level status) |
| `latestSeasonLogoUrl` | not in the model | → `latestSeasonLogoUrl` → `logoUrl` when non-empty |

Every card field now has a home in the app. The only ones still unrendered are `v` (the version gate) and `seasonCount` (no screen shows a season count), and both are deliberate.
