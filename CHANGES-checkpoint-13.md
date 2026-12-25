# Checkpoint 13 — probe hardening

Baseline `4065423`; cp1…cp12 as before, cp13 is the last commit in `git log`.
`CHECKPOINT-13.diff` is the cumulative diff from the baseline. The zip carries `.git`.

**Not compiled here** (no Android SDK, Gradle or Maven route). Checked: brace/paren balance, every `repository.<member>` resolving to the interface, no Firestore type in the interface, no direct Firestore call in `ui/`, zero `!!`, original line endings.

| # | Item | Result |
|---|---|---|
| N1 | On the recovery launch the gate fell back to comparing cards to themselves, because `contentCountEstimate` is only set inside `refreshCatalogWindow` and that ran after the probe | **Fixed twice over.** Ordering: when the stored decision is legacy, `refreshCatalogWindow()` now runs **before** `probeCardsMeta()`, so the aggregate exists and the legacy listener is already attached, which is what the probe expects. And the probe no longer depends on that ordering: if both `_meta.contentCount` and the estimate are missing it counts `content` itself before calling the gate. Either alone closes the hole. |
| N2 | The probe was laxer than the listener, so they could ping-pong two full downloads per launch | **Fixed.** The probe now runs `whereNotEqualTo("v", PROJECTION_VERSION).limit(1)` on `content_cards` and refuses to promote if any card comes back. Probe and listener now agree on `v`, so a collection can no longer pass one and fail the other. |
| N3 | The negative cache memoised ids from batches that threw, so going offline emptied the manual rows for the rest of the session | **Fixed.** Each lookup records the ids whose query actually completed. An id is memoised as not-found only when the id batch, the slug batch **and** the tmdbId batch all completed and found nothing. A batch that threw is retried on the next emission; offline, nothing is memoised at all. |
| N4 | The probe had no timeout | **Fixed.** `withTimeoutOrNull(4000)` around the whole probe — `_meta`, the version check, the counts and the content aggregate. |
| — | `lastEpisodeAt` fell through the numbering | **Added and mapped.** The model carries `lastEpisodeAt` and `toContent()` passes it to `Content.lastEpisodeAt` (as `null` when empty, so `parseDate` sees nothing rather than an empty string). `effectiveUpdateDate` — the default sort key of every automatic rail — now has the same inputs for a series on the card path as on the full path, so a new episode still lifts its series in «أحدث الإضافات» even if the writer does not bump `updatedAt`. Name coded against your message; if the data side ships it as something else, it reads empty and the sort falls back to `updatedAt`, which is today's behaviour. |

Nothing else changed. The flag stays off by default: cards ship dark and the device run decides whether to flip it.
