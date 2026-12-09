# Kynetra Academic & Careers — Android
Public native Android app for https://kynetra.in. Studio is web-only. No separate content database or admin credentials.

## Build
JDK 17, Android SDK 35, Gradle 8.9: run `gradle :app:assembleDebug`. GitHub Actions builds and uploads the debug APK on pushes. For production distribution, configure a private release signing key and build an Android App Bundle. Debug APKs are for testing only.

## Data
The app reads https://kynetra.in/api/public-notices (API v1), implemented in kynetra-blogs. Deploy that repository before testing live data. GET accepts kind, q, region, subject, page, archive=1; view=terms gives public taxonomy, id gives a published notice. Relative PDF paths are served from kynetra.in. Refreshes on resume and every 60 seconds in the foreground; errors are shown rather than fabricated records. PDF and official links open in the user's browser. No bundled demo notices.

## Verification
Install debug APK, check home, categories, query, region/subject, pagination, dark mode, archive and detail. Publish a test notice using Studio, refresh app, edit it, archive it, delete it; confirm changes on both platforms. Check failed internet and draft/scheduled notice visibility. Do not publish artificial test notices on production.
