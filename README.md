# SHAWN IPTV PLAYER

Android IPTV player starter using an Xtream Codes-compatible API login.

## Current build
- Dark playlist/login screen inspired by the supplied visual reference.
- Login fields for playlist name, server URL, username and password.
- Checks credentials through the provider's `player_api.php` endpoint.
- Android phone/tablet launcher plus Android TV launcher category.
- GitHub Actions builds a debug APK automatically.

## Download the APK
1. Open the repository's **Actions** tab.
2. Open **Build SHAWN IPTV PLAYER APK**.
3. Select the latest successful run.
4. Download the `shawn-iptv-player-debug-apk` artifact ZIP and extract `app-debug.apk`.

## Current scope
This is an early login/authentication prototype, not a complete IPTV product yet. Live channel and category loading, movies, series, EPG, favorites, encrypted playlist persistence and ExoPlayer playback are planned follow-on modules.

Android APKs do not run natively on Samsung Tizen televisions; Samsung Smart TV support requires a separate Tizen app.

Use only IPTV services and media you are authorized to access. Prefer HTTPS because plain HTTP can expose account credentials.