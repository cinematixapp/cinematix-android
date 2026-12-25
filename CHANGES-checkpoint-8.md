# Checkpoint 8 — fifth adversary pass

Baseline `4065423`; cp1…cp7 as before, cp8 is the last commit in `git log`.
`CHECKPOINT-8.diff` is the cumulative diff from the baseline. The zip carries `.git`.

**Not compiled here** (no Android SDK, Gradle or Maven route). Checked: brace/paren balance, every `repository.<member>` resolving to the interface (including the new one), no Firestore type in the interface, no direct Firestore call in `ui/`, zero `!!`, original line endings.

## The four

| # | Item | Result |
|---|---|---|
| 1 | Android 15+ kills a `dataSync` foreground service after six hours; `CinematixDownloadService` had no `onTimeout` | **Closed.** `CinematixDownloadService` now overrides `onTimeout(startId, fgsType)`: it calls `DownloadsRepository.onSystemTimeout()`, which walks the download index, sets a visible reason on every downloading or queued item («أوقف النظام التنزيل بعد ست ساعات، سيكمل عند فتح التطبيق») and stops each one with `STOP_REASON_SYSTEM_TIMEOUT = 4`, then `super.onTimeout` lets the system close the service. On the next start `resumePending` clears that specific stop reason, so the download continues by itself — a download the *user* paused is not touched, because only our own reason is resumed. **Other FGS types:** the app declares exactly one foreground service, this one, with `foregroundServiceType="dataSync"`, and the permissions it declares match what it uses (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`); playback is in-Activity with PiP disabled, so there is no `mediaPlayback` service to declare, and nothing declared is unused. **Caveat I cannot remove here:** I could not read Media3 1.10.1's `DownloadService` source in this environment. Overriding `onTimeout(int, int)` is the documented Android 15 remedy and `compileSdk` is 37, but if that build reports the method final, the fallback is to drop the override and keep the stop-reason bookkeeping, which would only run on the next start. |
| 2 | A deleted download could come back: an export finishing after `remove(id)` wrote the metadata row again | **Closed.** Before writing `exportedUri` back, the export checks that the row still exists. If it does not, it deletes the file it just copied, logs it, and returns without touching metadata — no resurrected row and no orphan in `Movies`. |
| 3 | A refused export never retried within the process | **Closed.** `DownloadsRepository.retryExport(id)` clears the failure note, refreshes and re-runs the export. The row's play button uses it: if the row is complete, has no exported URI and carries a failure note, play retries the export and says «جارٍ نسخ الملف إلى مجلد الأفلام، جرّب التشغيل بعد لحظات» instead of opening a player that would stream. Small, and it is the moment the user has just freed space. |
| 4 | The catalog could go silently stale with the seed showing and no listener | **Closed.** `ContentRepository` keeps a `catalogStaleFlow(): StateFlow<Boolean>`, exposed on the data interface and delegated, so the UI reads it the same way it reads anything else. It goes true when the listener errors and the app is running on disk data, and when no snapshot has arrived 8 seconds after attaching: at that point one retry is made (detach, re-attach, logged), and only once per process. It goes false on the first snapshot. The shell renders one thin banner at the top — «تعذّر تحديث المحتوى. ما تراه قد يكون قديماً» — no new screen, no new navigation. |

Nothing here was decided against.

## What I did not do, as instructed

The light-catalog projection is untouched. It is not a patch: it changes the document schema, every list read path, and needs the dashboard's Cloud Functions, so it belongs to whatever he decides after your number.

## Unchanged

No new dependency. `usesCleartextTraffic` as agreed. OscarTV untouched. `local.properties` gitignored. Server-side items (Firestore rules, Supabase RLS, Remote Config URL) remain unverified from source and unguessed.
