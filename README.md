# SHAWN IPTV PLAYER

Native Android IPTV player built with Kotlin and Jetpack Compose, using the Xtream Codes Player API.

## Phase C — VLC-class playback (version 1.4.0)
- Premium Midnight Blue Material 3 UI remains the active design.
- LibVLC 3.7.7 is the primary playback engine.
- Existing Media3/ExoPlayer is retained as a per-stream automatic fallback and can be selected manually in Player Settings.
- Hardware decoding is requested through LibVLC's automatic device-aware decoder selection, allowing software fallback where hardware decode is unavailable.
- Playback controls include play/pause, ±10-second seek, seek bar and speed from 0.25× to 4×.
- VLC aspect modes: Fit, Fill, 16:9, 4:3 and Stretch.
- VLC embedded audio and subtitle track selection.
- Gestures: horizontal swipe to seek, left vertical swipe for brightness, right vertical swipe for volume, double-tap ±10 seconds, long-press 2×, pinch to zoom.
- VLC errors automatically switch the current playback to Media3 without changing the saved engine preference.
- Player engine choice is persisted in device preferences.
- Xtream login, encrypted playlist storage, Room catalogue, FTS search and Paging remain unchanged.

## Compatibility
- Kotlin + Jetpack Compose.
- Minimum Android API 23; compile/target SDK 35.
- Package name remains `com.shawn.iptvplayer`.
- Android TV D-pad/TV layout refinement remains a follow-up test item.
- Samsung Tizen TVs need a separate Tizen application; Android APKs do not install natively on Tizen.

## Build
GitHub Actions builds a debug APK on pushes to `main`, `phase-b/**` and `phase-c/**`. Open **Actions**, select the latest successful **Build SHAWN IPTV PLAYER APK** run, and download the APK artifact.

## Licensing
LibVLC Android bindings are distributed under LGPL 2.1; review and include the required notices and corresponding source-offer materials when distributing the app. Media and streams should be used only where authorized.
