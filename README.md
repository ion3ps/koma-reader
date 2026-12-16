# Koma Reader

A native Android client (Kotlin + Jetpack Compose + Material 3) for self-hosted **Kavita** servers, optimized for foldable devices like the Samsung Galaxy Z Fold.

## Features

- **Kavita REST API Integration**: HTTPS login with automatic JWT refresh, On Deck / Continue Reading, Recently Updated & Added, Want to Read, Libraries with sorting/filtering, Collections, Reading Lists, and Global Search.
- **Foldable-First Reader**: Zero-reload fold/unfold continuity, adaptive 2-pane library/detail layouts, automatic wide-spread splitting when folded, and dual-page spreads with 1-tap spread offset when unfolded.
- **Reading Modes & Visuals**: Manga (RTL), Comic (LTR), and Webtoon (with unfolded max-width slider); Book Flip 3D, Depth Stack, Slide, Fade, and Instant transitions; GPU night/contrast/warmth/grayscale/invert filters; and auto-crop margins.
- **Offline Downloads & Sync**: Concurrent chapter downloads with WorkManager, auto-download next N chapters, auto-delete after reading, and offline progress queueing.
- **Extras**: Page bookmarks, save/share current page, configurable tap-zone layouts, volume-key navigation, and Incognito mode.

## Building

Open in Android Studio or build from the command line:

```bash
./gradlew testDebugUnitTest assembleDebug
```
