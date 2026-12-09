# Goal 1 — Kotlin and Material 3
Checkpoint 1.1.0-alpha01 (code 2). Same application ID, min SDK 26 and target SDK 35.
- Native Kotlin, Material 3 DayNight, bottom sheet, icon navigation, persisted theme, AndroidX splash (blue in both themes), SwipeRefreshLayout, skeleton, offline exact-query cache, bookmark list, per-notice sharing, Custom Tabs and back handling.
- The browser may choose its own page theme; there is no embedded WebView. The Custom Tab toolbar and requested color scheme match the app.
- Removed the 60-second foreground polling; refresh on resume, pull or menu. WorkManager, conditional requests and CDN static feeds are Goal 2. Offline cache is best effort; Android may evict it and offline notices may be outdated. Deleted/unpublished detail returns 404 rather than showing saved content after a successful 404.
- The app uses BuildConfig.BASE_URL (HTTPS origin, optional KYNETRA_BASE_URL environment variable), not a secret.
- No notifications or installation permissions are added yet. Subject subscriptions and update delivery require later backend integration.
## Test
1. Build with gradle :app:testDebugUnitTest :app:assembleDebug :app:lintDebug.
2. Install debug APK (may require uninstalling an older differently signed debug APK, losing its local data). Verify splash in both themes, rotation and Android 8/12/15.
3. Tap Menu, each destination, Dark mode, exit confirmation, back from details, and back from archive and saved views.
4. Search title, select a subject/state, paginate. Publish/edit a real notice in Studio and pull refresh.
5. Load a list and notice online, turn off connectivity, reopen, confirm cached data with timestamp. Unvisited screen must show retry. Check 404 and stale deadline display.
6. Open PDF and external official links, share, save/remove, and reopen bookmarks after restart.
7. Test TalkBack, 200% font size, 48dp touch targets, contrast, narrow phones, gesture navigation and keyboard insets. Automated lint is not a substitute for device tests.
