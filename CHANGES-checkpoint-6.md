# Checkpoint 6 — third adversary pass

Baseline `4065423`; `c362813` cp1, `80f67af` cp2, `7961b01` cp3, `fd2d969` cp4, cp5, and cp6 is the last commit in `git log`.
`CHECKPOINT-6.diff` is the cumulative diff from the baseline. The zip carries `.git`.

**Still not compiled here.** No Android SDK, no Gradle, no route to Maven. Checked instead: brace/paren balance on every changed Kotlin file, every `repository.<member>` resolving to the interface, no Firestore type in the interface, no direct Firestore call in `ui/`, zero `!!` in the app, and every edited file restored to its original line endings.

## Per item

| # | Item | Result |
|---|---|---|
| 1 | A limit with a realtime listener is a fixed window, not a cursor: past 1500 documents anything sorting above it is invisible forever and a new title enters only by id luck | **Fixed as instructed.** `warmUp` now runs one `count()` aggregation on `content` first (`AggregateSource.SERVER`, falling back to `AggregateSource.CACHE`, capped at 2.5 s). If the count is at or below the limit the listener attaches with **no limit at all**, so liveness is complete and nothing is windowed. Only above the limit does it attach `orderBy(FieldPath.documentId()).limit(1500)` and log `Catalog has N documents; windowing the listener to the first 1500 by document id`. If the count cannot be taken at all (offline, both sources failing) it listens unlimited and logs that the size is unknown — the safer branch, since a wrong unlimited read shows everything rather than hiding it. The disk seed now calls the same `catalogQuery()`, so a cache written by an earlier build can never publish documents the listener will not keep. If a listener was already attached unlimited before the decision landed, the decision detaches and re-attaches it. |
| 2 | `meta.exportedUri!!` in `verifyExportedCopies` | **Fixed.** A local `val exported = metadata[id]?.exportedUri ?: return@forEach`. The app now contains no `!!` at all. |
| 3 | The login repair could fire on a failed read and `createUserProfile` used a plain `set()` with `isAdmin = false`, wiping fields and demoting an admin | **Fixed on both halves.** `fetchUserProfile` now returns null **only** when the document does not exist and rethrows read failures (permission denied, type mismatch, network), documented on the interface member. The login path keeps three separate states — found, absent, read-failed — and repairs only on genuine absence; a failed read leaves the stored admin flag untouched instead of demoting it. `createUserProfile` now writes with `SetOptions.merge()` and never writes `isAdmin`, so an existing document keeps `lastName`, `gender`, `birthYear`, `birthMonth`, `avatarUrl`, `lastUpdated` and its admin flag. |
| 4 | `metadata` was a plain `mutableMapOf` written from the main thread and the executor, and iterated on every player open | **Fixed.** It is a `ConcurrentHashMap`, and every iteration (`refresh`, `persistMeta`, `verifyExportedCopies`, `retryPendingExports`, `localUriFor`, the re-download lookup) walks a copied key set or the values view. |
| 5 | `appWriteScope` had no `CoroutineExceptionHandler`, so a throw outside the repository's own catch would kill the process | **Fixed.** One handler on the scope logs `Uncaught error in app write scope: …` instead of propagating to the default handler. |
| 6 | The 2 GB free-disk floor refused a 100 MB episode on a phone with 1.9 GB free | **Fixed.** The enqueue floor is now 300 MB, an absolute minimum for the case where the size is not yet known. The real check is per title: every watchdog tick compares `contentLength - bytesDownloaded` against free space plus a 200 MB margin, and a download that cannot finish is stopped with `STOP_REASON_NO_SPACE` and the row reads «المساحة الحرة لا تكفي لإكمال التنزيل». |

## The question: how many documents are in `content` right now?

**I cannot tell from here, and I will not guess.** Reaching that count needs authenticated access to his Firestore project: the app's `google-services.json` only authorizes the app itself, there are no Admin SDK credentials in this environment, and there is no network route to Firestore from it. A number invented here would be exactly the kind of claim that reads as measured and is not. Ship the count-based branch: it is correct at any size, needs no number from anyone, and costs one aggregation per app start.

## One consequence to know about

Because the seed now uses the same query as the listener, the first frame waits for that one count when the app starts online (typically a few hundred milliseconds; at most 2.5 s when the network hangs, then it proceeds unlimited). That is the price of seed and listener never disagreeing. If he would rather have zero network on the start path, the alternative is to persist the window decision from the previous run and use it for the seed — a small addition, but it needs storage the repository does not currently have, so I did not do it unasked.

## Unchanged

No new dependency. `usesCleartextTraffic` left as agreed. OscarTV untouched. `local.properties` still carries the build values and is gitignored. Server-side items (Firestore rules, Supabase RLS, Remote Config `apk_direct_url` over https) remain unverified from source and unguessed.
