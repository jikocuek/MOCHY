# MOCHY MUSIC — Android + Backend

Premium dark/pink Android music-app foundation with Kotlin, Jetpack Compose, Media3 MediaSession service, Retrofit API client, FastAPI backend, YouTube Data API metadata search/trending, and LRCLIB lyrics lookup endpoint.

## GitHub Actions build
1. Create a GitHub repository.
2. Upload the contents of this directory to the repository root.
3. Open Actions and run **Android CI** (also runs on push to main/master).
4. Download the `MOCHY-debug-apk` artifact from the workflow run.

## Backend
See `backend/README.md`. Deploy the FastAPI service and configure `YOUTUBE_DATA_API_KEY` as a server-side environment variable. Never put API keys in the Android app.

## Configure Android API URL
Change `API_BASE_URL` in `app/build.gradle.kts` to your deployed HTTPS backend URL, then rebuild.

## Honest implementation status
Included: Android project structure, premium dark/pink UI, Home/Search/Library/Settings screens, API client, live search/trending integration, basic like/queue state, Media3 MediaSession service scaffold, backend health/search/trending/metadata and LRCLIB lookup.

Not yet complete: authorized playable audio source, actual ExoPlayer controller wiring to a licensed provider, persistent local database, full playlist/artist/album APIs, personalized recommendation provider, timestamped lyric parsing + player-position synchronization, complete lock-screen notification validation, release signing. YouTube Data API does not provide direct playable audio streams. Do not describe this build as a finished streaming service until those providers and integrations are implemented and tested.

## Build locally
JDK 17 + Gradle 8.11.1:
```bash
gradle :app:assembleDebug
```
