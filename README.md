# SHAWN IPTV PLAYER

Android IPTV player using the Xtream Codes-compatible Player API.

## Version 1.1.1
- Encrypts one saved playlist locally with AES-GCM and an Android Keystore key.
- Restores and refreshes the saved playlist on app launch.
- Loads Live TV, VOD/movie and TV series catalogues from the provider API.
- Displays the status and item count for each catalogue API action.
- Shows provider HTTP errors, invalid JSON, API error messages and network errors instead of silently hiding all failures.
- Includes a refresh-content action and category filters.
- Plays live streams, movies and series episodes using Android Media3 / ExoPlayer.

## Backend diagnostics
After login, the dashboard shows the result for:
- `get_live_categories`
- `get_live_streams`
- `get_vod_categories`
- `get_vod_streams`
- `get_series_categories`
- `get_series`

A successful login does not guarantee that the provider has enabled every catalogue action. Use the status rows to identify the action that failed or returned no items.

## Build and download
GitHub Actions builds a debug APK on each push to `main`. Open **Actions**, choose the newest successful **Build SHAWN IPTV PLAYER APK** run, and download the `shawn-iptv-player-debug-apk` artifact.

## Notes
- This is an early IPTV player. Provider panels may use different API behaviour or stream formats.
- Live stream URLs currently use the common Xtream `/live/user/pass/id.ts` format; some providers may require a different live extension or stream path.
- This version stores one playlist profile locally. Use **REMOVE SAVED PLAYLIST** to remove it.
- Prefer HTTPS. HTTP does not encrypt playlist credentials in transit.
- Samsung Smart TVs use Tizen and require a separate Tizen app; Android APKs do not install natively on Tizen TVs.

Use only subscriptions and media streams you are authorized to access.
