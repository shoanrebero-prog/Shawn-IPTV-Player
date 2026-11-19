# SHAWN IPTV PLAYER

Native Android IPTV player built with Kotlin and Jetpack Compose, using the Xtream Codes-compatible Player API.

## Version 1.2.0 — Phase A networking and data foundation

### Preserved
- Kotlin + Jetpack Compose / Material 3 app framework.
- Xtream Codes account authentication.
- Encrypted single-playlist storage using AES-GCM and Android Keystore.
- Existing Media3 playback helper for this phase.

### Phase A additions
- Room local catalogue database.
- External-content FTS4 index for local name/category search.
- Paging 3 for section and search result lists.
- Streaming JSON parsing into Room in batches rather than loading full VOD/Series arrays into Compose memory.
- Per-section refresh for Live TV, Movies and Series.
- Four-attempt exponential network retry for transient I/O and HTTP 429/5xx responses.
- System DNS followed by Cloudflare and Google DNS-over-HTTPS fallback, retaining HTTPS hostname verification.
- Network connectivity monitoring and automatic refresh after network reconnect.
- Per-section refresh error state that preserves the last successful snapshot.
- Debounced global search across Live TV, Movies and Series, with type filters and grouped type ordering.
- Sort options: provider order, A–Z, Z–A, recently added, rating, year and most watched.
- Category filtering.
- Safe error messages that do not print usernames, passwords or complete provider URLs.

### Data storage
- Room database: `shawn_catalog.db`
- Catalogue rows use profile, section and snapshot identifiers.
- New snapshots are only made active after a section refresh completes.
- A failed refresh removes only its partial candidate snapshot and retains the previously active content.
- Playlist credentials remain encrypted separately in Android Keystore-backed storage.

### Build
GitHub Actions builds the debug APK on each push to `main`.
1. Open the repository's **Actions** tab.
2. Open the latest successful **Build SHAWN IPTV PLAYER APK** run.
3. Download `shawn-iptv-player-debug-apk` to test the app.
4. Download `shawn-iptv-player-phase-a-source` to get the complete Phase A source bundle.

## Known Phase A limitations
- Provider APIs vary. Some panels disable particular Xtream actions or return non-standard JSON; endpoint-level errors are shown in the app.
- This app expects the standard Xtream Player API array responses for catalogue actions.
- The current Room database is an initial schema for this development build. Do not treat it as an upgrade-ready production release until a migration is added before public distribution.
- Search currently indexes item names and category names. Search history, language filters, parental controls and more advanced metadata filters are later work.
- The most-watched sort field is prepared but becomes meaningful after playback-history tracking is added.
- ExoPlayer remains the playback engine in Phase A. libVLC and the advanced player are Phase C.
- Samsung Smart TVs use Tizen and require a separate application; Android APKs do not install natively on Tizen TVs.

Use only subscriptions and media streams you are authorized to access. HTTPS is strongly recommended because HTTP does not encrypt credentials in transit.
