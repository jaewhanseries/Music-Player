# Music — offline Android music player (Android 17 / API 37)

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
  - Playlist view: **+ Add Songs** (batch add), **swipe-to-remove** (with Undo),
    **Play All / Shuffle**, 2×2 album-art cover grid.
  - **Playlist editor** (create & add-songs): **Select all / Deselect all** toggle,
    **“Hide songs already in other playlists”** filter, per-song badge showing how many
    playlists a song is already in, search, and auto-suggested playlist names.
  - Every action reports back via a snackbar (“Added to Workout”, “Playlist created”…).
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

1. Push this project to a GitHub repository. Every push to `main`/`master` (and every PR)
   runs the **Build APK** workflow; you can also start it manually from the **Actions** tab
   on any branch (**Run workflow**).
2. When it finishes (~3 min), open the run and download the artifact **`Music-debug.apk`**.
   It is a normal, *installable* APK (signed with the debug key, verified with `apksigner`
   during the run) — copy it to your phone and open it, or `adb install -r` it.

How the workflow (`.github/workflows/build-apk.yml`) works:

| Step | What it does |
|---|---|
| `actions/setup-java` | Temurin **JDK 21** + Gradle dependency cache |
| Set up Android SDK | Uses the **Android SDK that GitHub's ubuntu image already ships** (cmdline-tools, build-tools 37.0.0, `platforms;android-37.0`) — accepts the SDK licences and installs anything missing. No third-party SDK action is used (see *Why not `android-actions/setup-android`?* below). |
| Build | `./gradlew assembleDebug` (plus `assembleRelease` when signing secrets exist) |
| Collect and verify | `apksigner verify` on every APK — the job fails if an APK is not properly signed |
| Upload | The raw `.apk` files as artifacts (no zip) |
| Publish (tags only) | Pushing a tag such as `v1.0.0` attaches the APKs to a **GitHub Release** |

### Option B — Locally

Requirements: **JDK 17 or newer** (21 is what CI uses) and an Android SDK with
**`platforms;android-37.0`** + build-tools **37.0.0**. The Android Gradle Plugin downloads
missing SDK packages automatically once the licences have been accepted
(`yes | sdkmanager --licenses`).

```bash
chmod +x gradlew
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

> **Why `android-37.0` and not `android-37`?** From API 37 on, platform packages carry a minor
> version (`android-37.0`, `android-37.1`, …) — there is no plain `platforms;android-37`.
> AGP 9 resolves `compileSdk = 37` to `android-37.0`, so the workflow installs exactly that.
>
> **Build-toolchain note:** the Gradle wrapper is pinned to **9.9.3** (SHA-256 verified) and
> AGP 9.5 ships Kotlin support built in. This project keeps the classic Kotlin Android plugin
> via `android.builtInKotlin=false` / `android.newDsl=false` in `gradle.properties`
> (the supported opt-out for AGP 9; the migration becomes mandatory in AGP 10).

Install on a device (Android 8.0+; fully tested target is Android 17):

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then launch **Music**, grant audio permission, and your library appears automatically.

### Signed release APKs (optional)

A release build is only installable once it is signed with your own key, and the key should
never be committed. The workflow therefore builds `assembleRelease` **only when** these
repository secrets exist (**Settings → Secrets and variables → Actions**):

| Secret | Content |
|---|---|
| `OFFLINE_MUSIC_KEYSTORE_BASE64` | your `.jks`/`.keystore` file, Base64-encoded |
| `OFFLINE_MUSIC_KEYSTORE_PASSWORD` | keystore password |
| `OFFLINE_MUSIC_KEY_ALIAS` | key alias inside the keystore |
| `OFFLINE_MUSIC_KEY_PASSWORD` | password of that key |

Create a keystore once (keep it and the passwords somewhere safe — you need the *same* key
for every future update of the app):

```bash
keytool -genkeypair -v -keystore offline-music.jks -alias offline-music \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 offline-music.jks        # paste this into OFFLINE_MUSIC_KEYSTORE_BASE64
```

The same four values work locally through environment variables —
`OFFLINE_MUSIC_KEYSTORE_FILE=/path/offline-music.jks`, `OFFLINE_MUSIC_KEYSTORE_PASSWORD`,
`OFFLINE_MUSIC_KEY_ALIAS`, `OFFLINE_MUSIC_KEY_PASSWORD` — then `./gradlew assembleRelease`
produces `app/build/outputs/apk/release/app-release.apk`. Without them the release build is
*unsigned* (not installable), which is why CI skips it.

### Publishing a release

```bash
git tag v1.0.0 && git push origin v1.0.0
```

The workflow builds the APK(s) and creates a GitHub Release `v1.0.0` with the APK files attached
(re-running the tag overwrites the assets). Without signing secrets the release contains the
debug APK; with them it contains the signed release APK as well.

### Why not `android-actions/setup-android`?

The original workflow used `android-actions/setup-android@v3`, which hard-codes an old
command-line-tools build (16.0). GitHub's current `ubuntu-latest` image ships cmdline-tools **20.0**,
so the action logged *"Wrong version in preinstalled sdkmanager"*, downloaded the **older** tools,
dropped them into the newer SDK and crashed inside `sdkmanager --licenses` — before Gradle ever
ran, so no APK was produced. The runner image already contains everything the build needs, so the
workflow now uses it directly (and `sdkmanager` only installs packages that are actually missing).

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
app/src/main/res/
├── drawable/ic_launcher_background.xml   # Adaptive-icon background (deep navy)
├── mipmap-anydpi-v26/             # Adaptive launcher icon (background + foreground + monochrome layers)
├── mipmap-{mdpi…xxxhdpi}/         # Launcher artwork (foreground) + monochrome note silhouette, per density
└── values/strings.xml             # App display name ("Music")
```

## Notes & troubleshooting

- See [`docs/PLAYBACK_STABILITY.md`](docs/PLAYBACK_STABILITY.md) for the playback crash analysis and fixes.

- **Empty library?** Put audio files in `Music/` or `Download/`, then tap the refresh icon.
  Files must be recognised by MediaStore as music (`IS_MUSIC`).
- **Permission denied?** Re-open the app and tap “Grant permission”, or go to
  Settings → Apps → Music → Permissions → Music & audio.
- **Android 17 notifications:** the media notification requires `POST_NOTIFICATIONS`;
  playback itself works even if you deny it, but controls in the shade need the permission.
- **Playlists after a rescan:** playlists reference MediaStore IDs, so deleting/adding files
  never wipes them. If a file is deleted, its row simply disappears from the playlist view.
