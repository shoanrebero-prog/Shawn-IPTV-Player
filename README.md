# SHAWN IPTV PLAYER

Native Android IPTV player built with Kotlin and Jetpack Compose, using the Xtream Codes Player API.

## Phase B — Premium UI refresh (version 1.3.0)
- Premium dark Material 3 theme and branded home hero.
- Refreshed login, bottom navigation, section cards and empty/error states.
- Adaptive poster grids for Movies and Series.
- Lazy-loaded poster and channel artwork with Coil 3.
- Edge-to-edge layout, launcher icon and splash screen.

## Phase C — VLC-class playback (version 1.4.0)
- LibVLC 3.7.7 is the preferred playback engine.
- Media3/ExoPlayer is available as an automatic fallback and manual alternative.
- VLC retries once with software decoding if the initial hardware-decoding attempt fails.
- Playback controls: play/pause, seek, ±10 seconds, speed 0.25×–4× and aspect ratio.
- Audio and subtitle track selectors where the stream exposes tracks.
- Gestures: double tap to skip, horizontal swipe to seek, vertical swipes for brightness/volume, long press for 2×.
- Picture-in-Picture action for supported Android versions.
- Preferred engine selection is remembered locally.

## Catalogue and data
- Xtream Codes login and encrypted playlist credential storage are preserved.
- Room database with FTS4 indexed search and Paging 3.
- Streaming catalogue ingestion in batches.
- Independent Live TV, Movies and Series refresh.

## Build
GitHub Actions builds a debug APK on pushes to `main`, `phase-b/**`, `phase-c/**`, and `phase-d/**`. Open **Actions**, select the latest successful **Build SHAWN IPTV PLAYER APK** run, and download the APK artifact.

## Platform notes
- Android phones, tablets and Android TV devices are supported by the Android app layout. Hardware/codec support still depends on the device and provider stream.
- Samsung Smart TVs running Tizen do not install Android APKs natively; they require a separate Tizen app.
- LibVLC is LGPL 2.1. Confirm distribution obligations and preserve the applicable license notices when shipping the app.

Use only subscriptions and media streams you are authorized to access.


## Phase C APK variants
The debug workflow emits ABI-specific APKs and a universal APK:
- `app-arm64-v8a-debug.apk` — most modern Android phones and ARM64 Android TV devices.
- `app-armeabi-v7a-debug.apk` — older 32-bit ARM Android devices.
- `app-x86-debug.apk` and `app-x86_64-debug.apk` — x86 Android devices/emulators.
- `app-universal-debug.apk` — contains all four ABIs and is significantly larger.

For a normal recent Android phone, install the ARM64 variant. Use the universal APK only when device ABI is unknown.


## Phase D — Personal library foundation (version 1.5.0, in development)
- Adds profile-scoped user media state independent of provider catalogue snapshots.
- Preserves favourites and playback progress when the Xtream catalogue is refreshed.
- Stores last-watched time, resume position, duration and play count.
- Migrates existing favourite and watch-progress flags from database version 1 without destructive migration.
- Database version 3 stores episode titles, artwork, season and stream extension with playback history.
- Saves and resumes Series episode progress independently of the active catalogue snapshot.
- Adds individual episode history removal and a clear-all playback history action.
- Adds Favourites and Continue Watching screens backed by the active catalogue snapshot.
- Adds star controls to Live TV rows and Movie/Series poster cards.
- Persists Movie and Series episode playback progress and resumes from the saved position.
- Displays the item count for the selected category rather than the entire section.
- CI build and unit-test verification must pass on the latest commit. Physical-device testing remains outstanding for VLC/Media3 playback, resume, orientation, search and database migration.
