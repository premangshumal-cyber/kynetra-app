# Kynetra Academic & Careers — Android
Native Kotlin / Material 3 public companion for https://kynetra.in. Studio remains web-only. No separate publishing database or admin credentials.

## Goal 1 checkpoint
Version 1.1.0-alpha01 (code 2), package in.kynetra.app, Android 8+. See [GOAL-1.md](GOAL-1.md) for changes, limits and manual acceptance tests. Goal 2 (CDN architecture) and Goal 3 (automatic updates) are separate checkpoints.

## Build
JDK 17, Android SDK 35, Gradle 8.9. Run `gradle :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`. GitHub Actions uploads a debug APK. Debug signing may differ between CI runs; do not use debug keys for production. Release signing is not configured yet.

## Data
The app reads https://kynetra.in/api/public-notices, a public API backed by the existing website database. Optional KYNETRA_BASE_URL environment variable sets an HTTPS origin at build time. Refresh on resume, swipe or menu; last successful responses are cached locally and clearly labelled if stale. Saved notices are device-local. Official links use Custom Tabs. The Android app has no WebView.
