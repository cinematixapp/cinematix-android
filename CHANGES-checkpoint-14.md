# Checkpoint 14 — the probe's version check, done properly

Baseline `4065423`; cp1…cp13 as before, cp14 is the last commit in `git log`.
`CHECKPOINT-14.diff` is the cumulative diff from the baseline. The zip carries `.git`.

Two lines of substance. **Not compiled here** (no Android SDK, Gradle or Maven route); checked brace/paren balance, interface resolution, no Firestore type in the interface, no direct Firestore call in `ui/`, zero `!!`, original line endings.

| # | Item | Result |
|---|---|---|
| N2 | `whereNotEqualTo("v", 1)` cannot see a document that has no `v` field, so a half-written backfill passed the probe and failed the listener — the ping-pong survived in the one case it was written for | **Fixed.** The probe now counts instead of negating: `whereEqualTo("v", PROJECTION_VERSION).count()` against the total it already reads. `whereEqualTo` only matches documents where the field exists, so a missing `v`, a wrong `v` and a mixed collection all show up as `withVersion < cardsInSnapshot`, which is the refusal condition. Same number of round trips, and it is an aggregate rather than a document read. |
| — | The 4-second budget covered four sequential round trips | **Widened to 8 seconds.** Four reads — `_meta`, the cards total, the version count, the `content` count — on a slow mobile connection could exceed four seconds; failing safe is fine, but failing safe on every launch for a week is not. The comment now names the four trips so the next person does not have to rediscover why the number is what it is. |
| — | `refreshCatalogWindow` could still run on a cards launch whose cache was cold, because the mode was still `UNKNOWN` when the guard was tested | **Fixed.** The guard is now a three-way `when`: a stored legacy decision counts and then probes; an undecided launch does nothing (it may be a cards launch, and the count would re-attach the listener and download the collection a second time); everything else — a certain legacy path, flag off included — counts as before. |

Nothing else changed. The flag stays off by default; the device run is what flips it.
