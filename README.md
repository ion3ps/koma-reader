# Koma Reader

A native Android client (Kotlin + Jetpack Compose + Material 3) for self-hosted **Kavita** servers, optimized for foldable devices like the Samsung Galaxy Z Fold.

## Download & Install

1. Go to the [**Releases**](https://github.com/ion3ps/koma-reader/releases/latest) page on your Android device.
2. Download the `.apk` file (e.g. `Koma-v1.0.0.apk`).
3. Tap the downloaded file and allow **Install unknown apps** if prompted.

## Features

- **Kavita REST API Integration**: HTTPS login with automatic JWT refresh, On Deck / Continue Reading, Recently Updated & Added, Want to Read, Libraries with sorting/filtering, Collections, Reading Lists, and Global Search.
- **Foldable-First Reader**: Zero-reload fold/unfold continuity, adaptive 2-pane library/detail layouts, automatic wide-spread splitting when folded, and dual-page spreads with 1-tap spread offset when unfolded.
- **Reading Modes & Visuals**: Manga (RTL), Comic (LTR), and Webtoon (with unfolded max-width slider); Book Flip 3D, Depth Stack, Slide, Fade, and Instant transitions; GPU night/contrast/warmth/grayscale/invert filters; and auto-crop margins.
- **Offline Downloads & Sync**: Concurrent chapter downloads with WorkManager, auto-download next N chapters, auto-delete after reading, and offline progress queueing.
- **Extras**: Page bookmarks, save/share current page, configurable tap-zone layouts, volume-key navigation, and Incognito mode.

## Building from Source

Open in Android Studio or build from the command line:

```bash
./gradlew testDebugUnitTest assembleRelease
```
