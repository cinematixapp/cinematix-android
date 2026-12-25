# Checkpoint 3 — downloader, reminders, dead code, start-up speed, liveness, release config

Sits on top of checkpoint 2. `CHECKPOINT-3.diff` is the cumulative diff against the
original baseline.

Not compiled: no Android SDK or Gradle here. Verified by reading the diff, by grep
(no references remain to any deleted class), and by a brace/paren balance check
over every edited Kotlin file. The Media3 download APIs are the documented ones,
but the first real build is what confirms them; the list is at the end.

## 1. Start-up: what the path did, and what it does now

Before, in order:

1. `installSplashScreen()` and `prepareSplashPlayer()`; the system splash is held until the splash video renders its first frame.
2. `lifecycleScope.launch(IO)`: preferences, connectivity check, then `withTimeoutOrNull(10.seconds) { fetchFreshHomeData() }`. That call is a full `collection("content").get(Source.SERVER)` plus the pinned/site documents plus the home sections, and it is on the start path.
3. `isInitialDataLoaded = true` only after that returns or times out.
4. `CinematixApp` keeps the splash overlay until `isInitialDataLoaded` is true, so on a slow connection the app sat on the splash for up to ten seconds doing nothing but waiting for the network.

Now, in order:

1. Same splash video.
2. `CinematixApplication.onCreate` calls `DataSource.get()` and `ContentRepository.warmUp()`, which on the IO scope reads the catalog from **Firestore's own on-disk cache** (`get(Source.CACHE)`, no network) and publishes it to the shared state, then attaches the one live listener.
3. `MainActivity.onCreate` sets `isInitialDataLoaded = true` immediately after the local work. Nothing on the start path awaits the network.
4. `CinematixApp` ends the splash when the video's first frame is ready, and runs `fetchFreshHomeData()` in a `LaunchedEffect` after the first frame. The refresh lands behind the content already on screen and updates in place.

Why the disk store is Firestore's cache and not Room: the repository already
enables `PersistentCacheSettings`, so the catalog is already on disk, typed, with
no migration and no new table. Room would mean a new entity, a version bump on a
live app, and a hand-written mapping for models whose fields are `Any?` and hold
Firestore `Timestamp`s, which is exactly where a JSON round-trip would silently
lose `scheduledAt` and start showing scheduled content early. If the database is
swapped later, the new `ContentDataSource` implementation owns its own local
store, and that is a single-file concern because of the interface.

First launch after install is the only case with an empty cache: the catalog
starts empty, the home screen shows its existing loading state rather than a blank
screen, and the first server snapshot paints when it arrives.

## 2. Liveness

The single catalog listener is attached for the life of the process; there is no
`shareIn(WhileSubscribed)`, so it is not torn down when a screen stops watching,
and I added no debounce anywhere. Every consumer derives from that one state, so:

- a new document appears when the snapshot arrives, without a restart;
- an edited title or poster is a new snapshot, so it repaints in place;
- a deleted document is a removal in the snapshot, so it disappears;
- an item that becomes unpublished disappears on the same snapshot, because the derived flows re-apply the visibility rule;
- a scheduled item that goes live is handled twice over: the snapshot when the dashboard changes it, and the existing timer in `liveActiveContentFlow` for the moment the time passes.

The disk seed can never shadow a live update: `seedCatalogFromDisk()` writes only
when the state is still empty, so a snapshot that arrived first always wins.

Worst-case delay, honestly: Firestore realtime propagation is typically one to
three seconds between the dashboard write and the screen. If the device drops the
stream, Firestore reconnects with backoff and the delay can reach tens of seconds,
during which the screen shows the last state it had. If the app was killed, the
change shows up when the listener reconnects on the next open, immediately after
the disk seed paints. I am not claiming it is instantaneous.

## 3. The downloader

- `data/DownloadsRepository.kt`: one `DownloadManager` for the whole app, in its own `SimpleCache` with `NoOpCacheEvictor` in app-specific external storage, so streaming never evicts a download and no storage permission is needed to write.
- Requests carry `playbackHeaders()` — the same single definition the player now uses, after `PlayerViewModel.getBypassHeaders` was reduced to a call to it.
- The cache key is the URL, and `CinematixCacheManager` gained the downloads cache as a read-only layer beneath the streaming cache, so a finished download plays offline through the existing player with no new playback path.
- MP4, HLS and DASH are distinguished by MIME type; HLS goes through Media3's HLS downloader segment by segment.
- Pause, resume and cancel go through `DownloadService`, which is a foreground service, so a download survives the app being backgrounded or closed.
- Highest quality first: `serversByQualityDesc()` sorts the server list by the height parsed from its name, and the download path takes that order, so the default pick is the best copy offered.
- Integrity: a download is only accepted as complete when its byte count matches the content length the server declared; a truncated file is re-queued once, then removed so it cannot sit in the library looking finished.
- Stalls: a watchdog samples every 15 s; 30 s with no new bytes pauses and resumes the download once, a second stall removes it, and the UI shows a failure reason instead of hanging at 99%.
- Export: a finished MP4 is copied out of the cache into `Movies/Cinematix/` — through MediaStore on Android 10+, and through the legacy path plus a media scan on 7 to 9 with the storage permission requested at the moment of download. HLS is not exported, because turning segments into one file is remuxing, not copying.
- `ui/downloads/DownloadsScreen.kt`: the list with poster, progress, state text, pause/resume/remove/play, reachable from a new row in the account screen. Play opens the existing player route, which reads the cached copy.

## 4. Reminders

`NotificationHelper` is now `Content`-typed and persisted: exact alarm when the
system allows it, `setAndAllowWhileIdle` otherwise, never an exception and never a
`startActivity` from an application context. `BootReceiver` re-arms saved
reminders after a reboot or an app update. `NotificationReceiver` checks
`POST_NOTIFICATIONS`, opens the details screen through the `CONTENT_ID` extra that
`MainActivity` already handles, and uses a stable notification id. The coming-soon
button in both details screens now calls `rememberComingSoonReminder`, which asks
for the notification permission at the moment of the tap on Android 13+ and keeps
the old toast when the item has no known publish time.

## 5. Dead code removed

`data/DownloadManager.kt` (the dead system downloader with the four bugs),
`DataModels.kt` and `utils/TimeUtils.kt` (the prototype `Movie` model and its only
consumer), `ui/components/ScheduledViewModel.kt`, `ScheduledContentCard.kt`,
`ads/StartAppProvider.kt` and `ads/MockAdProvider.kt` with the `com.startapp`
dependency, `ui/player/WebPlayerScreen.kt` (a WebView player with JavaScript on and
no URL allowlist), `ui/history/HistoryScreen.kt` (a mock shell with no data
source), and `utils/DownloadReceiver.kt` with its manifest entry. The duplicated
visibility rule is now one implementation in `SchedulerHelper`.

## 6. Structure and config

- `EXCLUDED_DISPLAY_CATEGORIES` became `DisplayCategories.excluded`, filled from `settings/site` when the dashboard writes `excludedDisplayCategories`, with the old list as the default, so the hidden-category list no longer needs a build.
- Silent catches in the repository log before returning, so a failure is visible in logcat.
- `proguard-rules.pro` carries a keep-rule draft; `docs/RELEASE.md` has the build steps, the keystore steps and the R8 checklist. Minification stays off, as agreed.

## Needs a device

1. Media3 API surface on the first build: `DownloadManager`'s five-argument constructor, `DownloadRequest.Builder.setHttpRequestHeaders`, the four `DownloadService.send*` helpers, and the five-argument `DownloadService` constructor.
2. Download an MP4, kill the app, reopen: it should resume and finish, then appear in `Movies/Cinematix`.
3. Download an HLS title, switch to airplane mode, play it: it should play from cache.
4. Download a title whose server is slow: the progress notification must appear and the download must survive backgrounding.
5. Break the connection mid-download: the watchdog should retry once and then fail visibly.
6. A coming-soon reminder: schedule it, reboot the phone, confirm it fires and opens the right screen.
7. Cold start with the app force-stopped and no network: the home screen should paint the last catalog from disk instead of an empty state.
8. Liveness: add a document, edit a title and delete a document in the dashboard while the app is open on home, and time how long each takes to appear.

## Not done, and why

Parallel range downloads: Media3's `SimpleCache` allows one writer per key, so
splitting a file across connections would mean writing my own file-based
downloader outside the cache, which is a separate piece of work with its own
testing. The download is therefore a single connection with resume, not the
segmented download TDM does. I would rather say that plainly than ship something
that pretends to be parallel.
