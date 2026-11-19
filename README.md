# SHAWN IPTV PLAYER

Android IPTV player using the Xtream Codes-compatible Player API.

## Version 1.1.0
- Saves one playlist on this device using AES-GCM encryption with an Android Keystore key.
- Restores the saved playlist automatically and refreshes its catalogue on app start.
- Loads Live TV categories and channels, VOD/movie categories and movies, and series categories and series.
- Filters content by category.
- Opens live streams, movies and series episodes using Android Media3 / ExoPlayer.
- Uses high-contrast light text on the dark dashboard.

## Build and download
GitHub Actions builds a debug APK on each push to `main`. Open **Actions**, select the latest successful **Build SHAWN IPTV PLAYER APK** run, then download the `shawn-iptv-player-debug-apk` artifact.

## Notes
- Provider panels are not identical. Some providers may disable individual API actions or use non-standard stream formats. The app will show the catalogue counts returned by the provider.
- Live TV is requested through `get_live_categories` and `get_live_streams`; movies through `get_vod_categories` and `get_vod_streams`; series through `get_series_categories` and `get_series`. Series episodes are requested using `get_series_info`.
- This version stores one playlist profile locally. Use **REMOVE SAVED PLAYLIST** to delete it.
- HTTPS is recommended because HTTP connections do not protect login credentials in transit.
- Samsung Smart TVs use Tizen and require a separate Tizen build; Android APKs do not install natively on those TVs.

Use only subscriptions and media streams you are authorized to access.
