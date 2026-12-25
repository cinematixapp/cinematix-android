# Checkpoint 7 — fourth adversary pass

Baseline `4065423`; checkpoints `c362813`, `80f67af`, `7961b01`, `fd2d969`, cp5, cp6, and cp7 is the last commit in `git log`.
`CHECKPOINT-7.diff` is the cumulative diff from the baseline. The zip carries `.git`.

**Not compiled here** (no Android SDK, Gradle or Maven route). Checked: brace/paren balance on every changed file, every `repository.<member>` resolving to the interface, no Firestore type in the interface, no direct Firestore call in `ui/`, zero `!!`, original line endings restored.

## The seven

| # | Item | Result |
|---|---|---|
| 1 | The count sat in front of the seed, so every cold start waited on the network | **Closed.** The decision is persisted: `ContentRepository` now holds a `catalog_state` `SharedPreferences` and `warmUp(context)` reads `windowed` from it before anything else. Start order is now: read the stored decision (local, no network), seed from disk with exactly the listener's query, attach the listener, **then** run the count in the background. If the answer differs from the stored decision the flag is written, the listener is detached and re-attached, and the log says so. First frame is network-free again, and seed and listener still cannot disagree. |
| 1b | `withTimeoutOrNull(2500)` swallowed `CancellationException` in both catches, so the timeout made the CACHE attempt fail instantly | **Closed.** `catch (e: CancellationException) { throw e }` sits ahead of the general catch in both places, so a timeout propagates to `withTimeoutOrNull` and returns null as intended, instead of leaving the coroutine cancelled inside the inner catch. |
| 2 | The export-space guard used `remaining`, which is 0 exactly when the export runs, and ignored that peak usage is two copies | **Closed.** For a progressive download (MP4) the watchdog now requires the full `contentLength` plus the margin, because the cache copy and the exported copy coexist; HLS keeps the `remaining` rule since it is never exported. Independently, `exportIfNeeded` re-checks free space against the download's declared length at the moment the copy is about to start, and refuses with «المساحة الحرة لا تكفي لنسخ الملف إلى مجلد الأفلام» rather than failing on ENOSPC after claiming success. |
| 3 | `repositoryScope` and the download `scope` had no exception handler, and two call sites could throw synchronously | **Closed, both halves.** `CoroutineExceptionHandler` on `repositoryScope` and on the download scope, logging instead of reaching Android's default handler. `ensureCatalogListener` now wraps the attach in try/catch and leaves the listener null on failure so a later call retries. The watchdog's `downloadIndex.getDownloads()` moved inside a try with `continue`, so a throw no longer ends the watchdog loop. |
| 4 | `Meta.exportedUri` was a mutable var read from another thread | **Closed.** `Meta` is immutable; the export writes `metadata[id] = meta.copy(exportedUri = …)` and the missing-file path writes `copy(exportedUri = null)`. No in-place mutation is left. |
| 5 | `verifyRetried`, `stallCounts`, `failureNotes` were plain collections across threads | **Closed.** `ConcurrentHashMap.newKeySet()` and two `ConcurrentHashMap`s. |
| 6 | `appContext`, `manager`, `cache` were plain vars | **Closed.** All three `@Volatile`. |
| 7 | `AuthViewModel` swallowed `CancellationException` on the profile read; the interface contract was undocumented | **Closed.** The inner catch rethrows `CancellationException` before logging, so a cancelled sign-in stops instead of writing auth state. `ContentDataSource.fetchUserProfile` now carries the contract in a doc comment: null means the document is absent, a read failure is thrown. |

Nothing here was decided against. The one judgement call: item 1's persistence lives in `ContentRepository` as a private `SharedPreferences` obtained from the `Context` passed to `warmUp`, rather than in a new storage class — it is one boolean and one key, and a new abstraction for it would be more surface than the problem.

## Your question: does anything read `isAdmin` directly?

**No.** A `grep` for `isAdmin` across the app finds the field read in exactly one place, `ContentRepository.fetchUserProfile`, which maps it into `UserProfile.isAdmin`; everything else consumes it through `UserProfile` or through the cached `PreferencesManager.isAdminFlow`, which is written from that model. Nothing does `doc.getBoolean("isAdmin")` outside that mapping, so a document with no `isAdmin` field behaves exactly as before: false.

## Unchanged

No new dependency. `usesCleartextTraffic` as agreed. OscarTV untouched. `local.properties` gitignored, still carrying build values. Server-side items (Firestore rules, Supabase RLS, Remote Config URL) remain unverified from source.
