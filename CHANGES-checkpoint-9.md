# Checkpoint 9 — sixth adversary pass

Baseline `4065423`; cp1…cp8 as before, cp9 is the last commit in `git log`.
`CHECKPOINT-9.diff` is the cumulative diff from the baseline. The zip carries `.git`.

Small diff this time: five files, +73 / −34.

**Not compiled here** (no Android SDK, Gradle or Maven route). Checked: brace/paren balance, every `repository.<member>` resolving to the interface, no Firestore type in the interface, no direct Firestore call in `ui/`, zero `!!`, original line endings.

## The six

| # | Item | Result |
|---|---|---|
| 1 | The system-timeout resume had no foreground service, so it resumed and then died on leaving the app | **Closed.** The timed-out ids are resumed with `DownloadService.sendSetStopReason(ctx, CinematixDownloadService::class.java, id, Download.STOP_REASON_NONE, foreground = true)`, so the download comes back up with its service and notification; if the service refuses, it falls back to the direct `setStopReason`. `m.resumeDownloads()` is gone rather than left in place, since it was a no-op on an unchanged paused flag and the real restart comes from `syncTasks()` at init — nothing relies on it now. |
| 2 | `onSystemTimeout()` ran before `super.onTimeout` with no try/catch, so a throw would skip `stopSelf()` and re-open the crash | **Closed.** `try { DownloadsRepository.onSystemTimeout() } finally { super.onTimeout(startId, fgsType) }` — the service is closed whatever our bookkeeping does. |
| 3 | `containsKey` then `put` was two operations, so a `remove` landing between them still resurrected the row | **Closed.** The write-back is `metadata.compute(id) { _, old -> old?.copy(exportedUri = …) }`. A `null` result means the row is gone; the exported file is deleted and nothing is written. |
| 4 | The play-button retry could trap an HLS row that carries a note, since `exportIfNeeded` returns immediately for `.m3u8` | **Closed.** The guard now also requires the row to be progressive (no `.m3u8`, no `.mpd`); an HLS row always goes to the player. |
| 5 | The 8 s watchdog fired on the slowest snapshot in the app's life — a fresh install's full collection — and threw it away by detaching | **Closed.** It no longer detaches anything: the listener stays attached, only the banner state is set, and the snapshot lands when it lands. The timer is armed only for a process that has never had a successful snapshot (`had_snapshot` persisted in the same `catalog_state` prefs), so a returning user with a slow first snapshot is left alone. The window is 12 s rather than 8 s for that first-install case. |
| 6 | The banner was an overlay at TopCenter over the hero and over the full-screen player | **Closed.** It is now rendered only when `currentRoute in topLevelRoutes` — home, movies, series, search, account — so it never appears on the player, details or downloads, and it sits at the bottom centre above the navigation bar (`88.dp` when the bar is showing, `16.dp` otherwise) instead of over the hero artwork. |

Nothing decided against. The light projection is untouched.

## One note on item 6

I could not run the app, so the banner's placement is a reading of the layout, not a screenshot: bottom-centre inside the shell Box, above the bottom bar, on the five top-level routes only. If it looks wrong on the device, the only things to move are the `bottom` padding and the route list.
