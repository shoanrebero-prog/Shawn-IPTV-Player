# SHAWN IPTV PLAYER

Native Android IPTV player built with Kotlin and Jetpack Compose, using the Xtream Codes Player API.

## Phase B UI refresh — version 1.3.0
- Refreshed dark Material 3 theme and branded home hero.
- Redesigned login panel and playlist entry fields.
- Material icon navigation and clearer action controls.
- Adaptive poster grid for movies and series.
- Lazy-loaded posters and channel artwork with Coil 3.
- Edge-to-edge system bars with safe drawing and IME insets.
- Branded adaptive launcher icon and splash screen.
- Kept the existing encrypted playlist store and Room-backed Xtream catalogue.

## Catalogue and data
- Room database with FTS4 indexed search and Paging 3.
- Streaming catalogue ingestion in batches.
- Independent Live TV, Movies and Series section refresh.
- Per-section status and retry support.

## Build
GitHub Actions builds a debug APK on pushes to `main` and `phase-b/**`. Open **Actions**, select the latest successful **Build SHAWN IPTV PLAYER APK** run, and download the APK artifact.

## Notes
- Phase B is a UI and artwork stage. The advanced libVLC player and gesture controls remain planned for Phase C.
- Coil uses the provider's supplied image URLs; providers without artwork will show a local placeholder.
- Samsung Smart TVs use Tizen and require a separate Tizen application. Android APKs do not install natively on Tizen TVs.

Use only subscriptions and media streams you are authorized to access.
