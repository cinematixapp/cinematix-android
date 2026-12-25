# Checkpoint 1 — crash fixes and security hardening

Baseline: the archive exactly as delivered (`git` baseline commit).
This checkpoint contains only the crash and security work. The catalog, the
downloader, the reminders, the dead-code removal and the release build config
are **not** in this tree.

Nothing here was compiled: there is no Android SDK or Gradle in my environment.
Everything below was verified by reading the diff, by grep, and by a brace and
paren balance check over every edited Kotlin file.

## Files changed

### Crash fixes

| File | Change |
| --- | --- |
| `ui/movies/MoviesScreen.kt`, `ui/series/SeriesScreen.kt`, `ui/ramadan/RamadanScreen.kt`, `ui/kids/KidsScreen.kt`, `ui/coming_soon/ComingSoonScreen.kt`, `ui/home/HomeScreen.kt`, `ui/account/AccountScreen.kt` | The bottom sheet read `selectedContentForSheet!!` up to five times inside the sheet. Each file now captures `val sheetContent = selectedContentForSheet` and the guard tests that local, so the compiler enforces non-null instead of an assertion. |
| `ui/components/HeroSection.kt` | The "coming soon with promo" button force-unwrapped `trailerUrl`. It is now null-checked before deciding between an external YouTube intent and the in-app player. |
| `ui/details/DetailsScreen.kt` | `selectedSeason` and `selectedEpisodeForSheet` are captured into locals before the season overlay and the episode sheet, and the `!!` inside their callbacks are gone. |
| `ui/auth/AuthViewModel.kt` | `result.user!!` twice. Login now takes `result.user` into a local and fails with a clear auth error if it is missing; signup does the same before writing the user document. |
| `ui/details/components/TrailersSection.kt` | `trailer.duration!!` → `orEmpty()`. |
| `ui/details/MovieDetailsContent.kt`, `ui/details/SeriesDetailsContent.kt` | `content.ageRating!!` → `orEmpty()` (four places), and the ad-link callback no longer force-unwraps. |
| `ui/details/DetailsViewModel.kt` | Cached palette returned through a local instead of `cachedPalette!!`. |
| `data/CinematixCacheManager.kt` | `simpleCache!!` → a named `IllegalStateException` if the cache was released. |
| `data/ContentRepository.kt` | Two `allContentWithSnapshots!!` in the snapshot helper now fall back to an empty pair. |
| `MainActivity.kt` | `userId!!` / `fcmToken!!` on the FCM token sync → `orEmpty()`. |
| `utils/MyFirebaseMessagingService.kt` | The notification is now built inside a coroutine on the service scope instead of `runBlocking` on the FCM callback thread, so a slow image cannot stall the service. The image fetch keeps its 5 s timeout and is capped at 4 MB before decoding. |
| `data/ContentModels.kt` | `shouldDisplay` on `Content` and on `Episode` now delegate to the single rule in `SchedulerHelper` and fail **closed** for an item flagged scheduled whose date cannot be parsed (it used to fail open and reveal it early). |

### Security and privacy

| File | Change |
| --- | --- |
| `network/PlayerNetworkManager.kt` | Removed the trust-all `X509TrustManager`, the custom `SSLContext` and `hostnameVerifier { _, _ -> true }`. The player now validates certificates normally. Cookie jar, timeouts and connection specs unchanged. |
| `app/build.gradle.kts` | `buildConfig = true`, and four `buildConfigField`s read from `local.properties` (`SUPABASE_URL`, `SUPABASE_KEY`, `ANALYTICS_URL`, `ANALYTICS_KEY`). Also a release `signingConfig` that is created only when `keystore.properties` exists, so no keystore and no password ever sits in the repo. |
| `data/remote/SupabaseClient.kt` | Reads URL and key from `BuildConfig` instead of hardcoded constants. |
| `network/CinematixAnalytics.kt` | URL and key from `BuildConfig`; `ANDROID_ID` replaced with a per-install random UUID stored locally; no request is sent at all when the URL is empty. |
| `MainActivity.kt` | The per-navigation heartbeat is gone; one periodic heartbeat remains, it now carries the current screen, and it runs inside `repeatOnLifecycle(STARTED)` so it stops when the app is not in the foreground. |
| `PreferencesManager.kt` | The parental PIN is stored as a salted SHA-256 hash with a per-install salt. `getParentalPin()` is gone; `hasParentalPin()` and `verifyParentalPin(pin)` replace it, and an existing plain-text PIN is migrated silently on the first successful verification. |
| `ui/account/ParentalControlScreen.kt` | Compares through `verifyParentalPin` instead of comparing the stored string. |
| `local.properties` | Carries the real values so the project still builds. It is in `.gitignore` and in the `.gitignore` shipped with this tree. |
| `local.properties.example`, `keystore.properties.example` | Templates with the same keys and the `keytool` command to create a keystore. |

## What still needs a device

1. **TLS.** Removing the trust-all manager is the only change here that can break playback: any CDN currently serving an invalid or mismatched certificate will stop. Play one title from every server actually in use. If one fails, the certificate is the problem, not the app.
2. **Parental PIN migration.** Set a PIN on a build of the old version, upgrade, and confirm the same PIN still unlocks and that the old plain-text key is gone from the app's preferences.
3. **Notifications after the FCM change.** Send a push with a large image and confirm the notification still arrives with the picture and that no ANR appears in the logs.

## Not in this checkpoint

Catalog loading, the downloader, the reminders, the dead-code removal, the release configuration beyond the signing block, and the `ContentDataSource` interface are all checkpoint two and three. `ContentRepository` here is the original file with only the two `!!` fixes.
