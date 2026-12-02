# Offline Music Player — Android 17 (API 37)

A complete, production-ready **offline** music player in **Kotlin + Jetpack Compose (Material 3)**,
styled after YouTube Music's dark UI. It automatically scans every audio file on your phone
via `MediaStore`, plays them through a foreground `MediaSessionService` (Media3 / ExoPlayer),
and lets you build unlimited custom playlists with Room — no internet, no account, no ads.

## Features

- **Automatic library scan** — queries `MediaStore.Audio.Media` (`IS_MUSIC != 0`) for
  `.mp3 / .m4a / .flac / .wav / .ogg` in `Music/`, `Download/` and any other folder.
  Extracts title, artist, album, duration, folder path and embedded album art
  (`content://media/external/audio/albumart/<albumId>`, loaded with Coil, dark vinyl fallback).
- **Refresh / Rescan** button in the top bar — re-queries MediaStore instantly;
  playlists (stored by MediaStore track ID) are never lost.
- **Playlists (Room + Flow)** — create / rename / delete unlimited playlists;
  `PlaylistEntity` + `PlaylistSongCrossRef(position)` for custom ordering.
  - Song `⋮` menu: **Add to Playlist** (bottom sheet, multi-select checkboxes + “+ New Playlist”),
    **Play Next**, **Song Info**.
  - Playlist view: **+ Add Songs** searchable checklist (batch add), **swipe-to-remove**,
    **Play All / Shuffle**, 2×2 album-art cover grid.
- **YouTube Music dark UI** — `#030303` background, `#121212` surfaces, `#1E1E1E` sheets/mini-player,
  `#FFFFFF / #AAAAAA` text, `#FF0033` accent.
  - Bottom nav: **Home** (Recently Added, Quick Picks, Your Playlists), **Library**
    (Songs / Playlists sub-tabs, sort by Title / Artist / Recently Added), **Search** (instant filtering).
  - Persistent **mini-player** above the nav bar: artwork, marquee title, artist, play/pause, next, thin progress line.
  - Full-screen **Now Playing**: large artwork, blurred gradient backdrop, seek slider with timestamps,
    Shuffle / Previous / Play-Pause / Next / Repeat (Off → All → One), **Queue** bottom sheet.
- **Android 17 background-audio compliance** — `FOREGROUND_SERVICE`,
  `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE (maxSdk 32)`,
  `POST_NOTIFICATIONS`; `MediaSessionService` (`media3-session:1.11.1`) with
  `foregroundServiceType="mediaPlayback"`, `exported=true`. Playback survives screen lock / minimisation.
- **Permissions & adaptive layout** — clean first-launch permission screen for
  `READ_MEDIA_AUDIO` + `POST_NOTIFICATIONS` (re-checked on resume / Settings deep-link).
  `screenOrientation` is **not** locked, so the layout adapts to phones, split-screen,
  large screens and App Bubbles.

## Tech stack

| Layer | Choice |
|---|---|
| Language / UI | Kotlin 2.2.20, Jetpack Compose Material 3 (BOM 2025.09.00) |
| Build | AGP 9.5.3, Gradle 9.9.3, KSP 2.2.20-2.0.2, JDK 21 (CI: Temurin 21) |
| SDK | `compileSdk 37`, `targetSdk 37`, `minSdk 26` |
| Playback | AndroidX Media3 1.11.1 (ExoPlayer + MediaSessionService) |
| Database | Room 2.7.1 (KSP), reactive `Flow` |
| Images | Coil 2.7.0 (`AsyncImage`) |
| Coroutines | kotlinx-coroutines-android 1.10.2 |

## Build the APK

### Option A — GitHub Actions (recommended, no local Android setup)

1. Push this project to a GitHub repository.
2. Open the **Actions** tab → **Build Debug APK** → **Run workflow**
   (or just push to `main`/`master`).
3. When it finishes, download the **`app-debug`** artifact — that's your installable APK:
   `app/build/outputs/apk/debug/app-debug.apk`.

The workflow (`.github/workflows/build-apk.yml`) uses `actions/checkout@v4`,
`actions/setup-java@v4` (Temurin JDK 21), `android-actions/setup-android@v3`,
`./gradlew assembleDebug` and `actions/upload-artifact@v4`.

### Option B — Locally

Requirements: **JDK 21** and Android SDK with **platform 37** + build-tools 37
(the Android Gradle Plugin downloads any missing SDK package automatically).

```bash
chmod +x gradlew
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

> If `gradlew` / `gradle-wrapper.jar` are missing (e.g. you downloaded a ZIP without them),
> generate them once with any Gradle 9.x install: `gradle wrapper --gradle-version 9.9.3`.
> The CI workflow does this automatically if needed.
>
> **Build-toolchain note:** AGP 9.5 requires Gradle 9.6+ and ships Kotlin support built in.
> This project keeps the classic Kotlin Android plugin via
> `android.builtInKotlin=false` / `android.newDsl=false` in `gradle.properties`
> (the supported opt-out for AGP 9; it becomes mandatory to migrate in AGP 10).

Install on a device (Android 8.0+; fully tested target is Android 17):

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

Then launch **Offline Music**, grant audio permission, and your library appears automatically.

## Project structure

```
app/src/main/java/com/offlinemusic/player/
├── MainActivity.kt                  # Permissions, bottom nav, mini-player, sheets, navigation
├── MusicApplication.kt              # Application class
├── data/
│   ├── model/Track.kt               # MediaStore track model + duration/size formatting
│   ├── db/                          # PlaylistEntity, PlaylistSongCrossRef, PlaylistDao, AppDatabase
│   └── repository/                  # MusicRepository (MediaStore scan), PlaylistRepository
├── playback/
│   ├── PlaybackService.kt           # MediaSessionService (foreground mediaPlayback)
│   └── PlayerManager.kt             # Shared ExoPlayer singleton + queue helpers
└── ui/
    ├── theme/                       # YouTube Music dark colors / theme / typography / vector icons
    ├── viewmodels/                  # LibraryViewModel, PlayerViewModel
    ├── components/                  # SongRow, MiniPlayer, NowPlayingSheet, artwork, bottom sheets
    └── screens/                     # Home, Library, Search, PlaylistDetail, Permission
```

## Notes & troubleshooting

- **Empty library?** Put audio files in `Music/` or `Download/`, then tap the refresh icon.
  Files must be recognised by MediaStore as music (`IS_MUSIC`).
- **Permission denied?** Re-open the app and tap “Grant permission”, or go to
  Settings → Apps → Offline Music → Permissions → Music & audio.
- **Android 17 notifications:** the media notification requires `POST_NOTIFICATIONS`;
  playback itself works even if you deny it, but controls in the shade need the permission.
- **Playlists after a rescan:** playlists reference MediaStore IDs, so deleting/adding files
  never wipes them. If a file is deleted, its row simply disappears from the playlist view.
