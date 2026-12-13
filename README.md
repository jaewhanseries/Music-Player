# Music — offline Android music player

**Music** is a free, offline music player for Android. Point it at the songs already on your
phone: it builds your library automatically, keeps playing in the background with lock-screen and
headset controls, and lets you organise songs into unlimited playlists.

- **Works offline** — plays the audio files on your device. No account, no ads. Internet is
  used for one thing only, and only if you want it: looking up lyrics (see [Lyrics](#lyrics)).
- **Private** — nothing is uploaded; the library and playlists never leave your phone. The lyrics
  lookup sends just the song's title, artist and length.
- **Android 8.0+** (API 26), built for Android 17 (API 37). About 6 MB (R8-shrunk).
- **Resumes where you left off** — the queue and the position survive the app being closed or
  killed; open it and tap ▶.
- Every build is numbered: Home ⋮ shows **Music 1.50.1 (build N)**, so you can always tell which
  build is on the phone.
- **Three editorial themes** — Velvet Aurora, Ceramic Mist, and Prism Glass, plus an optional
  Follow system setting; switch instantly from Settings → *Appearance*.

Built with Kotlin + Jetpack Compose (Material 3), styled after YouTube Music's dark UI; playback
runs on AndroidX Media3 (ExoPlayer + `MediaSessionService`). The guide below covers installing
and using the app; the *[For developers](#for-developers)* section covers building the APK yourself.

## Table of contents

- [Get the app](#get-the-app)
- [How to use](#how-to-use)
- [Troubleshooting](#troubleshooting)
- [Features](#features)
- [For developers](#for-developers)
- [Project structure](#project-structure)

---

## Get the app

### 1. Download the APK

No build tools are needed — GitHub builds it for you:

1. Open **[Actions → Build APK](https://github.com/jaewhanseries/Music-Player/actions/workflows/build-apk.yml)**.
2. Click the most recent run with a green ✔ that was made on the `main` branch.
3. At the bottom of the run page, under **Artifacts**, download **`Music-debug.apk`**.

If a version has been published, the easier way is **[Releases](https://github.com/jaewhanseries/Music-Player/releases)** →
expand *Assets* → download the `.apk`. (There may be no releases yet — use Actions.)

### 2. Install on your phone

1. Copy the APK to the phone (USB cable, Drive, Send Anywhere, …).
2. Open it with your file manager (Files / My Files / File Manager).
3. If the phone says installs from this source aren't allowed, tap **Settings**, switch on
   **Allow from this source**, go back and tap **Install**.
4. If Google Play Protect warns about an *"unrecognised developer"*, choose **Install anyway** —
   the APK is simply signed with a developer key instead of a Play Store identity.
5. Open **Music**.

Prefer a cable? `adb install -r Music-debug.apk` does the same thing.

**Updating:** download the newest build and install it *over* the installed app — your library and
playlists are kept (see [Updating](#updating)). Every release is signed with the project's own key,
so this works from any version to any newer one; if Android still refuses with *"App not installed"*,
see [Troubleshooting](#troubleshooting).

### 3. First launch — permission

The app needs to read the audio files on the phone:

- Tap **Grant permission** → allow **Music & audio**.
- You are also asked about **notifications**. Allow it so playback controls appear in the
  notification shade; playback itself works even if you decline.
- Tapped *Don't allow* by mistake? Open the app again and tap **Grant permission**, or
  **Open app settings** → Permissions → Music & audio → *Allow*.

---

## How to use

### Your library

- Put songs anywhere on the phone — `Music/`, `Download/`, a memory card, any folder.
  Supported formats: **MP3, M4A/AAC, FLAC, WAV, OGG, Opus**.
- The library is scanned automatically when the app opens. Added or removed files since?
  Tap the **⟳** button at the top of the **Home** tab. Rescanning never touches your playlists.
- **Home** tab — a short overview: *Shuffle* (plays everything in random order),
  *Recently added* (newest 10 songs), *Quick picks*, and *Your playlists*.
- **Library** tab has five sub-tabs:
  - **Songs** — every song. Use the **sort** button (top right) for *Title / Artist / Recently added*.
  - **Albums** — a cover grid of every album. Tap one for its track list (in the album's real
    track order), total running time and **Play / Shuffle**. The artist name opens the artist page.
  - **Artists** — every artist with album and song counts. The artist page shows **Play / Shuffle**,
    the artist's albums (tap to open one) and all their songs.
  - **Playlists** — all playlists, plus **New Playlist**.
  - **Folders** — one row per folder on the phone (A→Z), with a cover collage, song count,
    running time and the folders above it — so `Music/Rock` and `Music/Jazz` are easy to tell
    apart. Tap one for its songs (title order) with **Play / Shuffle**. Songs whose file has no
    path sit under *Unknown folder* at the end.
- **Search** tab — type to filter songs, albums, artists and playlists as you type.
- **Settings** — Home → **⋮** → **Settings** (see [Settings](#settings)).

### Playing music

- Tap any song. It starts playing and the rest of that list becomes the queue, so the next song
  starts automatically. (From search results, the whole library is the queue.)
- **Mini-player** (above the bottom bar): artwork, title (scrolls if long), play/pause, next; a
  **LYRICS** pill appears when timed lyrics are available for the song. Tap the bar to open
  **Now Playing**.
- **Now Playing** (full screen):

  | Control | What it does |
  |---|---|
  | Slider | Drag to seek; elapsed / total time shown |
  | ⏮ / ⏭ | Previous / next song |
  | ⏯ | Play / pause |
  | Shuffle | Plays the queue in random order (tap again to turn off) |
  | Repeat | Cycles **Off → All → One** (one = repeat this song) |
  | Queue (top right) | Shows what plays next — tap any entry to jump to it, ✕ removes it, **Clear upcoming** drops everything after the current song |
  | Lyrics (top right) | Opens the lyrics screen — the line being sung is highlighted and kept centred; tap any line to jump there |
  | ⏾ Timer (top right) | **Sleep timer**: pause after **5–90 minutes**, or **End of song** (when the current song finishes). The remaining time shows on the Now Playing screen and in Settings; the icon in the title row shows a timer while one runs — tap it to change or cancel |
  | ▼ or back | Closes the screen; music keeps playing |

- **Song menu (⋮)** on any row: **Add to Playlist**, **Add to Favorites / Remove from
  Favorites**, **Play Next** (inserts the song right after the current one), **Add to Queue**
  (puts it at the end), **Go to Album**, **Go to Artist** (open that song's album or artist page
  from wherever you are — back returns you to the list), **Share** (sends the audio file to
  another app through the system share sheet), **Song Info** (title, artist, album,
  duration, folder, file size — **Edit** corrects the title / artist / album) and **Use as
  ringtone…** (see below).
- **Correcting a song's name:** **Song Info → Edit** changes the title / artist / album as
  Music shows them and uses them to find lyrics; the change is kept on the phone and can be
  undone with **Use the file's tags again**. For MP3s on Android 10+ the dialog also offers
  **Also update the file's tags**, which writes the names into the MP3's own ID3 tag (other
  players then show them too). Android asks you to allow the change to the file; a tag Music
  can't read safely is left untouched and only Music's copy changes.
- **Use as ringtone…** (song ⋮) — pick **Ringtone**, **Alarm** or **Notification sound**, then
  **Set**. Android's own dialogs do the asking: once to let Music flag the file as that kind of
  sound, and once (*Modify system settings*) to make it the default; if you decline, the
  system's sound picker opens with the song pre-selected. The audio file is never modified.
- **Home-screen widget** — long-press your home screen → **Widgets** → **Music**: artwork,
  title and artist, ⏮ / ⏯ / ⏭ that control the same player as the app. Before Music has
  started it shows the last played song and its buttons open the app. It follows the app's
  theme (Settings → Appearance).
- **Favorites (♥):** tap the heart on a song row, next to the title in Now Playing, or use
  ⋮ → *Add to Favorites*. Your liked songs live in the built-in **Favorites** playlist (top of
  *Playlists* and first tile under *Your playlists* on Home). Tap a filled heart to unlike — the
  message at the bottom offers **Undo**.
- **In the background:** playback continues with the screen off or the app minimised. Use the
  lock screen, the notification shade, or Bluetooth / headset buttons to pause, skip and seek.
  Music pauses automatically during phone calls and when headphones are unplugged, and resumes
  afterwards.
- **Sleep timer:** Now Playing → **⏾** (or Home → ⋮ → **Settings** → *Playback* → **Sleep timer**).
  Pick 5, 10, 15, 30, 45, 60 or 90 minutes, or **End of song** to pause as the current song
  finishes. Music simply pauses and the timer clears itself, so the next play is a normal one;
  changing songs does not reset a minute timer.
- **Equalizer:** Home → ⋮ → **Settings** → *Playback* → **Equalizer**. Uses the equalizer that
  comes with your phone's audio system: an on/off switch, a **Preset** menu (the names come from
  the phone — *Flat*, *Bass boost*, *Rock*… plus **Custom**) and a slider per band (as many as
  the phone's equalizer has) whose values you can drag while a song plays. Changes apply to Music only and are saved when you close the
  sheet; *Not supported on this phone* means the phone's audio system has no equalizer.
- **Recently played / Most played:** the Home tab lists the last songs you played and the ones
  you play most (counted once per play, up to the last 2,000 plays). The sections appear once
  there is something to show; Home → ⋮ → **Settings** → *Library* → **Clear play history** wipes
  them (songs and playlists are untouched).
- **Hide short clips:** Home → ⋮ → **Settings** → *Library* → **Hide short clips** hides songs
  shorter than 60 seconds from every list (playlists keep them; they are just not listed). The
  row shows how many are hidden — switch it off to get them back.
- **Find duplicates:** Home → ⋮ → **Settings** → *Library* → **Find duplicates**. Groups songs
  that share a title and artist and are within 2 seconds of each other in length; each group
  lists its copies (folder · size · length · kbit/s) with the biggest file marked **Best
  quality**. The bin on a row moves that file to the system trash — Android asks you to confirm,
  and the file can be restored from the system trash for 30 days. Music never deletes a file on
  its own (Android 8–10 don't offer the trash dialog, so the bin is hidden there).
- **Export / Import playlists:** Home → ⋮ → **Settings** → *Library*. **Export playlists** saves
  every playlist (including Favorites) as one `Music playlists <date>.json` file wherever you
  choose (system file picker); **Import playlists** reads such a file back — on this phone or a
  new one. Songs are matched to the files on the phone by size and length first, then by title,
  artist and length, then by title and length; same-named playlists are merged, and the message
  at the bottom says how many songs were added and how many were not found on this phone.
- **Keep music playing (card on Home):** if something on the phone is likely to stop background
  playback — notifications for Music are off, or the app is under battery optimisation — Home
  shows a short card with **Allow** / **Unrestrict** buttons that open the matching settings
  screen, plus the exact steps for Samsung, Xiaomi, vivo, OPPO and Huawei. **Not now** hides the
  card for a week. No card means nothing needs changing.
- **Sound boost (2×):** Home → **⋮** → **Sound boost (2×)** makes quiet songs about twice as
  loud (+6 dB) on top of the phone's own volume. It stays on until you tap it again and is
  remembered after a restart; if the phone doesn't provide the effect the entry reads *not
  supported on this phone*. Heavily compressed songs can distort at full volume — turn the phone
  down a notch then.
- **If Music ever closes by itself:** start it again — it shows *Music closed unexpectedly* with
  the exact point where it happened. **Copy & close** puts the report on the clipboard so you can
  paste it into a bug report. Nothing is sent anywhere on its own.

### Playlists

**Create a playlist** — Home → *New Playlist* tile, or Library → Playlists → **New Playlist**.
In the editor you can:

- type a name (suggestions such as *My Playlist 2* are offered),
- search your songs,
- **Select all / Deselect all** with one button,
- switch on **Hide songs already in playlists** to see only songs that aren't in any playlist yet —
  songs that *are* in other playlists carry a small badge with the number of playlists they're in,
- tap **Create playlist · N songs**.

**Add one song** — tap ⋮ on a song → **Add to Playlist**. Tick one or more playlists (a playlist
that already contains the song is pre-ticked — untick to remove it from that playlist), or tap
**+ New Playlist** (the song comes along pre-selected).

**Add many songs** — open a playlist → **Add songs**, or Library → Playlists → ⋮ → **Add songs**.
The same editor appears; songs already in that playlist are marked *Added*. Tap **Add N songs**.

**Playlist screen** — 2×2 artwork cover, song count and total running time, **Play**, **Shuffle**
and **Add songs**. Swipe a song to the left to remove it; the message at the bottom offers **Undo**.

**Sort** — tap **Sort: Title ▾** under the buttons. *Title* keeps the playlist **automatically
A→Z** by song name; *Artist* keeps it **A→Z by artist** (the same artist's songs A→Z by title).
In both, songs added later land in their slot, so the list stays sorted as it grows. *Custom
order* is your own order — **touch & hold a song and drag** to move it; the new order is saved.
(Switching back to *Title* or *Artist* never loses the custom order.) Playlists created before
this setting start in *Title* order.

**Rename or delete** — Library → Playlists → ⋮. Deleting a playlist only removes the list — your
music files stay untouched.

Every action confirms itself with a short message at the bottom of the screen
(*"Added to Workout"*, *"Playlist created"*, …).

### Lyrics

Lyrics come from [LRCLIB](https://lrclib.net), a free community database, and are **saved on your
phone** — once found, they display with no connection at all. Internet is used for nothing else —
except for the two things you start yourself: *Free music* and *Download from a link* (next section).

- **While playing:** tap **Lyrics** (top right of Now Playing) or the **LYRICS** pill on the
  mini-player (shown when timed lyrics exist). The line being sung is highlighted and kept centred;
  **tap any line** to jump to that point. Songs with only plain lyrics show as scrolling text.
- **When they are fetched:** with *Find lyrics when a song plays* on (the default), a song that
  starts without lyrics is looked up quietly in the background. To do the whole library at once,
  use Home → **⋮** → **Get lyrics for all songs**: it works through every song not yet looked up,
  shows progress, can be cancelled, and running it again continues where it stopped.
- **Mobile data:** background lookups wait for Wi‑Fi by default. Tick **Lyrics over mobile data**
  (same menu) to allow them on any connection. *Find lyrics* / *Try again* on the lyrics screen
  always use whatever connection you have.
- **No lyrics found** means the database has nothing that matches — rarer tracks, live or remix
  versions, files with garbled tags. **Try again** re-checks later (the database grows every day).
  **Instrumental** means the song has no lyrics by design.
- Good tags help: the lookup uses title, artist and length. "Artist - Song" titles with an empty
  artist tag are understood, as is junk like "(Official Video)" or "[Lyrics]".

### Free music & downloads

Home → **⋮** → **Free music & downloads** (also under Settings → Library). Two ways to add songs,
both saved as **normal audio files** every player on the phone can see — and listed in the
**Downloads** playlist. Each download shows progress, can be cancelled, and runs one at a time.

- **Free music (Jamendo)** — search [Jamendo](https://www.jamendo.com), a library of half a
  million songs by independent artists published under **Creative Commons** licences (free to
  download and share with credit). Search by **Title**, **Artist** or **Genre**; each result
  shows the cover, title, artist, length and the licence badge (e.g. *CC BY-NC-SA*). Tap
  **Download** to keep it (saved to `Music/Jamendo`). Only songs the artist allows can be
  downloaded — for the others, **Open** goes to the song's page on jamendo.com. The credit the
  licence asks for (artist · licence link · song page) is written into the file's tags, so it
  travels with the song.
- **One-time setup:** Jamendo's API needs a free **Client ID** per app. Register at
  [devportal.jamendo.com](https://devportal.jamendo.com/) (about five minutes, no cost), create an
  application (any name, *Non-commercial*, platform *Mobile Android*), copy the **Client ID** and
  paste it under *Free music & downloads* (or Settings). It is kept on your phone only — the app
  ships without one, and the Client Secret is never needed.
- **Download from a link** — paste a **direct link to an audio file** (`mp3`, `m4a`, `flac`, `ogg`,
  `wav`, …) and tap **Download**; saved to `Music/Downloads`. A link that opens a web page (a
  streaming site, a YouTube page) is refused with a hint. You can also **share** such a link from
  your browser to **Music** — the screen opens with it pre-filled. You are responsible for having
  the right to download what a link points to.
- **Mobile data:** downloads are **Wi‑Fi only** by default; switch on *Download over mobile data*
  to allow any connection.
- **Needs Android 10 or newer** (saving into the shared Music folder). On older versions the
  screen explains it and nothing else changes.

### Settings

Home → **⋮** → **Settings** opens one page with every switch. Each takes effect immediately —
there is nothing to save.

| Section | What you can change |
|---|---|
| **Appearance** | **Follow system**, **Velvet Aurora** (deep ink), **Ceramic Mist** (warm light), and **Prism Glass** (smoky slate). The whole app, including the status bar, switches at once. |
| **Playback** | **Sound boost (2×)** — see above. **Equalizer** — see above (shows *Off*, the preset name or *Not supported on this phone*). **Playback speed** — *Normal*, 1.25×, 1.5× or 1.75× (pitch stays the same; remembered). **Crossfade** — *Off* (default), 3, 5 or 10 seconds: the next song starts while the current one fades out. **Sleep timer** — see above (shows the remaining time while one runs). **Keep music playing in the background** — the same check as the Home card: a green tick when notifications and battery settings are fine, otherwise the **Allow / Unrestrict** buttons and your phone brand's steps. |
| **Lyrics** | **Find lyrics when a song plays**, **Lyrics over mobile data**, and **Get lyrics for all songs** with progress and **Cancel**. |
| **Library** | **Hide short clips** — see above. **Free music & downloads** — see above. **Find duplicates**, **Export playlists**, **Import playlists**, **Export as .m3u**, **Import .m3u** — see above. **Clear play history** — empties *Recently played* / *Most played*. **Rescan library** — re-reads the songs on the phone (same as **⟳** on Home); shows how many songs the library has. |
| **Privacy & about** | **Check for updates** — when Music opens, asks GitHub which version is latest; a small card on Home offers the download when there is a newer one. **What Music can access** (the honest list: music files, title / artist / length sent to lrclib.net only when you ask for lyrics, search words sent to Jamendo only when you use *Free music*, and one request to GitHub for the update check), **Privacy policy** and **Terms of service** — the full texts, readable in the app. |
| footer | The build number (**Music 1.50.1 (build N)**) and a reminder that songs never leave the phone. |

The Home **⋮** menu keeps its quick entries (*Get lyrics for all songs*, *Find lyrics when a
song plays*, *Lyrics over mobile data*, *Sound boost (2×)* and the build number) — they are the
same switches, shown in both places.

### Quick reference

| I want to… | Do this |
|---|---|
| Play everything at random | Home → **Shuffle** |
| Jump to a song that plays later | Now Playing → **Queue** → tap it |
| Queue a song right after this one | Song ⋮ → **Play Next** |
| Queue a song to play last | Song ⋮ → **Add to Queue** |
| Jump to a song's album or artist | Song ⋮ → **Go to Album** / **Go to Artist** |
| Send a song to another app | Song ⋮ → **Share** |
| Browse by folder | Library → **Folders** → tap a folder |
| Change the app's look | Home → **⋮** → **Settings** → **Appearance** → choose a theme |
| Change any setting | Home → **⋮** → **Settings** |
| Like a song | Tap the **♥** on its row (or next to the title in Now Playing) |
| See my liked songs | Library → **Playlists** → **Favorites** (also the first tile on Home) |
| Keep a playlist sorted A→Z (by song or by artist) / use my own order | Open the playlist → **Sort: Title ▾** → *Title* / *Artist* / *Custom order* |
| Unlike a song | Tap the filled ♥ again — **Undo** is offered if it was a mistake |
| Make a new playlist from scratch | Home → *New Playlist* tile (or Library → Playlists → **New Playlist**) |
| Put a song in a playlist | Song ⋮ → **Add to Playlist** |
| Put many songs in a playlist | Playlist → **Add songs** → **Select all** or pick individually |
| See only songs not yet in any playlist | In the editor, switch on **Hide songs already in playlists** |
| Play an album from its first track | Library → **Albums** → tap the cover → **Play** |
| See everything by one artist | Library → **Artists** → tap the name (or tap the artist on any album page) |
| Find a specific album or artist fast | **Search** tab → start typing; Albums and Artists get their own sections |
| Take a song out of a playlist | Open the playlist → swipe the song left (or ⋮ → Add to Playlist → untick) |
| Undo a removal | Tap **Undo** in the message at the bottom |
| Change the order of songs in a playlist | Open the playlist → **touch & hold** a song → drag it up/down → release |
| Drop a song from what plays next | Now Playing → **Queue** → ✕ on the song (or **Clear upcoming** for all of them) |
| See the lyrics of the current song | Now Playing → **Lyrics** (or the **LYRICS** pill on the mini-player) |
| Jump to a line of the lyrics | Tap that line |
| Get lyrics for my whole library | Home → **⋮** → **Get lyrics for all songs** |
| Keep lyrics downloads off mobile data | Home → **⋮** → leave **Lyrics over mobile data** unticked |
| Make the music louder | Home → **⋮** → **Sound boost (2×)** (tap again to turn off) |
| Stop the phone from pausing Music in the background | Home → **Keep music playing** card → **Unrestrict** / **Allow** (or see [Troubleshooting](#troubleshooting)) |
| Report a crash | Relaunch Music → **Copy & close** in the *Music closed unexpectedly* dialog → paste it into the bug report |
| See a song's file details | Song ⋮ → **Song Info** (also says whether the file carries its own picture) |
| Pick up new files I just copied | Home → **⟳** |
| Stop the music | Pause from the notification shade or lock screen |
| Stop the music by itself later | Now Playing → **⏾** → pick a time or **End of song** (also Home → ⋮ → **Settings** → *Playback*) |
| Cancel the sleep timer | Now Playing → **⏾** → **Turn off** (the icon in the title row shows a timer while one runs) |
| Change how the music sounds | Home → ⋮ → **Settings** → *Playback* → **Equalizer** → preset or drag the sliders |
| Hide ringtones and short clips | Home → ⋮ → **Settings** → *Library* → **Hide short clips** |
| Find the same song twice | Home → ⋮ → **Settings** → *Library* → **Find duplicates** → bin on the copy you don't want (Android asks you to confirm) |
| Move my playlists to another phone | **Settings** → *Library* → **Export playlists** → save the file; on the other phone **Import playlists** |
| Use my playlists in another music app | **Settings** → *Library* → **Export as .m3u** (one `.m3u8` file, every playlist as a section) — **Import .m3u** reads such files back |
| Speed a song up | Home → ⋮ → **Settings** → *Playback* → **Playback speed** (1.25× / 1.5× / 1.75×) |
| Blend one song into the next | Home → ⋮ → **Settings** → *Playback* → **Crossfade** → 3, 5 or 10 seconds |
| Make a song my ringtone or alarm | Song ⋮ → **Use as ringtone…** → pick the kind → **Set** |
| Control Music from the home screen | Add the **Music** widget (long-press home screen → **Widgets**) |
| Fix a misspelled title / artist / album | Song ⋮ → **Song Info** → **Edit** (MP3: switch on **Also update the file's tags** to change the file too) |
| Read the privacy policy or terms | Home → ⋮ → **Settings** → *Privacy & about* |
| See what I played recently / most | Home tab → *Recently played* / *Most played* (once there is history) |

---

## Troubleshooting

- **Empty library / some songs are missing.** Files must be recognised by Android as music: the
  app lists `.mp3 .m4a .aac .flac .wav .ogg .opus` files that Android's media store marks as
  music — ringtones, voice memos and recordings are skipped on purpose. Copy the files to
  `Music/`, wait a few seconds for Android to index them, then tap **⟳** on Home.
- **Music closes unexpectedly while playing.** Start the app again: it shows *Music closed
  unexpectedly* with the app version, Android version, phone model and the stack trace of the
  crash. **Copy & close** puts the report on the clipboard — paste it into a GitHub issue (or a
  chat) so it can be fixed; nothing is uploaded on its own. If it keeps happening, note which
  song(s) and file format(s), and whether it also happens in airplane mode.
- **"App not installed as package conflicts with an existing package" when updating.** The
  installed copy is signed with a different key than the download — only possible for a copy installed
  from a build that predates the project's own signing key. Export the playlists (**Settings →
  Export playlists**), uninstall, install the new version and import them again; from then on updates
  install in place (see [Signed release APKs](#signed-release-apks-optional)).
- **"Install blocked" / "Not allowed to install unknown apps".** Tap **Settings** in the dialog and
  allow installs from the app you used to open the APK (file manager / browser), then retry.
- **No media controls in the notification shade / lock screen.** Notifications are off for Music.
  On Android 13+ the app asks once at launch (new installs: together with the music-files
  permission); otherwise Home → the *Keep music playing* card → **Allow** — that opens the system
  dialog while Android still shows it, or Settings → Apps → Music → Notifications afterwards.
- **Music stops when the screen is off (some phones).** The phone's battery saver is killing the
  app. Home shows a *Keep music playing in the background* card when it detects this — tap
  **Unrestrict** (or do it manually: Settings → Apps → Music → Battery → **Unrestricted**; Samsung:
  *Disabled* / *No restrictions*; Xiaomi: *No restrictions* + "Start in background"; vivo/OPPO/realme:
  allow *Background* and *High background power consumption*; Motorola: also keep Settings → Battery →
  **Battery Saver** off). Then remove Music from any "deep-sleep" list. Swiping Music away from
  Recents is fine while something plays — the foreground service keeps running; it stops itself
  only when you swipe it away while paused.
- **"Sound boost — not supported on this phone".** The phone's audio framework doesn't provide
  Android's loudness effect (some custom ROMs). The entry is disabled; there is nothing to set.
- **Sound boost sounds harsh or distorted.** Lower the phone's volume one or two steps — the
  effect adds about 6 dB, and heavily compressed tracks can clip at maximum volume — or switch
  the boost off (Home → ⋮).
- **Music pauses when another app plays a sound.** That's Android audio focus — playback resumes
  when the other app is done. Phone calls behave the same way.
- **All songs show the same picture.** Fixed: the app now shows the picture embedded in each
  file itself. It used to show the *album* picture, which Android serves as the picture of the
  first file it filed under that album — and it lumps songs together by album tag + folder (or
  album-artist tag), so unrelated downloads in one folder with the same album tag all wore one
  picture. Songs without their own embedded picture still show the album's picture (or the note
  if there is none) — **Song ⋮ → Song Info** tells you which case a file is in; a tag editor
  (e.g. *Star Music Tag Editor*, *Autotagger*) can embed a picture into files that lack one.
- **A song disappeared from a playlist.** The file was moved or deleted; playlists reference the
  files on your phone. Copy the file back and rescan, or add a different song.
- **Playlists didn't come over to my new phone / after a reinstall.** Playlists reference your
  phone's own song IDs, which every device assigns afresh, so Android's cloud backup cannot carry
  them in a usable form — the app therefore keeps them out of the backup (settings are still
  backed up). A proper export/import file is on the roadmap; until then, playlists live and die
  with the install.
- **"No lyrics found" / wrong lyrics.** The lookup needs decent tags (title, artist) and matches
  on the song's length within a few seconds; rarer tracks, live or remix versions and garbled tags
  often have no match. Tap **Try again** later. If a file is tagged so badly that it matches a
  different song, there is no manual edit yet.
- **Where are playlists stored? Can I back them up?** Only on the phone, inside the app's private
  data. Uninstalling the app (or clearing its storage) deletes them. There is no export yet.
- **A song won't play and "Can't play … — skipping" appears.** The file is corrupt or uses a codec
  the phone doesn't support. The app skips to the next song automatically.

---

## Features

- **Free music & downloads** — search Jamendo (Creative Commons songs by independent artists)
  by title / artist / genre, download what the artist allows with the licence credit written into
  the file's tags, or download a song from a direct link (pasted or shared from the browser).
  Saved through MediaStore into `Music/Jamendo` / `Music/Downloads`, so they are ordinary files;
  progress + cancel, one at a time, Wi‑Fi only unless allowed, filed under the **Downloads**
  playlist. Own Jamendo Client ID entered once in Settings (never bundled). No new library —
  `HttpURLConnection` and the platform's `org.json`.
- **Automatic library scan** — queries `MediaStore.Audio.Media` (`IS_MUSIC != 0`) for
  `.mp3 / .m4a / .aac / .flac / .wav / .ogg / .opus` in every folder. Extracts title, artist,
  album, duration, folder path, size and artwork — each file's **own embedded picture**
  (MediaStore's per-file artwork thumbnail, `audio/media/<id>/albumart`, loaded with Coil), the
  album's picture as fallback, a dark vinyl note otherwise.
- **Favorites (♥)** — one tap on any song row, in Now Playing or the ⋮ menu. Favorites is a
  built-in playlist pinned to the top of *Playlists* and *Home*, with Play/Shuffle like any other
  playlist; unliking offers **Undo**. Favorites never counts toward the "already in playlists" badge.
- **Albums & Artists browsing** — derived from the scanned tracks (no extra database): album grid
  with covers, album pages in track order (MediaStore track numbers), artist pages with albums +
  songs, compilations grouped as *Various Artists*. Also searchable.
- **Folders view** — the same tracks grouped by their MediaStore parent path (`data/model/Folder`,
  pure and unit-tested): folders A→Z, songs by title, storage prefix stripped for display
  (`Music/The Weeknd/After Hours`), path-less songs last under *Unknown folder*. A fifth Library
  tab on a scrollable tab row; the folder page offers Play / Shuffle and the full ⋮ menu.
- **Song menu** — Add to Playlist, Favorites, Play Next, Add to Queue, Go to Album, Go to Artist,
  Share (MediaStore content URI + `FLAG_GRANT_READ_URI_PERMISSION` through the system share
  sheet), Song Info (with Edit), Use as ringtone…. Go to Album / Artist open the existing pages on top of any list; the
  back gesture pops one level at a time.
- **Playback speed and crossfade** (`playback/PlaybackPrefs`, `playback/Crossfade`) — speed
  1.25×–1.75× through `ExoPlayer.setPlaybackSpeed` (pitch unchanged, remembered; a stored
  speed that is no longer offered falls back to Normal); optional 3 / 5 /
  10 s crossfade: a second ExoPlayer (no audio focus, volume 0) starts the next item during
  the last N seconds and equal-power gains move between the two; the main player then seeks
  to the fade position and continues alone. `PlaybackPrefsTest` / `CrossfadeTest`.
- **Sleep timer fade-out** — both timer modes fade the volume to zero over the last 4 seconds
  before pausing, so the song doesn't cut off.
- **Use as ringtone / alarm / notification** (`ringtone/RingtoneSetter`) — public APIs only:
  `MediaStore.createWriteRequest` consent on Android 11+, the file's MediaStore row flagged
  `IS_RINGTONE` / `IS_ALARM` / `IS_NOTIFICATION`, `RingtoneManager.setActualDefaultRingtoneUri`
  when *Modify system settings* is allowed (`WRITE_SETTINGS` declared, checked — never
  requested at runtime), otherwise the system ringtone picker with the song pre-selected.
- **Home-screen widget** (`widget/MusicWidget`, `res/layout/music_widget.xml`) — plain
  `RemoteViews` (no widget library): artwork, title / artist, previous / play-pause / next;
  buttons arrive as broadcasts and drive the process-wide player; refreshed by `PlayerManager`
  on every song and play-state change; two glyph sets and backgrounds for the dark / light theme.
- **Song-info edits and tag editing** (`data/db/TrackOverride`, `data/tags/Id3`,
  `data/tags/TagEditor`) — Song Info → Edit stores corrected names in Room (DB v5,
  `track_overrides`) and applies them over every list; **Also update the file's tags** writes
  them into the MP3's ID3v2.2/2.3/2.4 tag (only the title / artist / album frames are
  replaced, everything else is kept byte-for-byte, ID3v1 updated when present, compressed or
  damaged tags refused) after the system's `createWriteRequest` / `RecoverableSecurityException`
  consent, then asks MediaStore to re-read the file. `TrackOverrideTest`, `Id3Test`.
- **M3U playlists** (`data/model/M3U`) — Settings → Library **Export as .m3u** writes one
  `.m3u8` with a `#PLAYLIST:` section per playlist and `#EXTINF` lines; **Import .m3u** reads
  `.m3u` / `.m3u8` from other apps (BOM, back-slashes, Windows drive letters and
  `content://media` paths accepted) and matches songs by content id, path, file name + length,
  then title + artist. `M3UTest`.
- **Privacy policy, terms of service and the data-access list** (`res/raw/*.md`, Settings →
  *Privacy & about*) — plain-language texts rendered in the app by `LegalDialog`; "What Music
  can access" states exactly what the app reads and the single network call it makes.
- **Accessibility** — every icon-only control has a content description (favourite, ⋮,
  play / pause, queue remove, clear search…), decorative icons are hidden from TalkBack, switch
  rows expose on/off state, and section and sheet titles are headings so TalkBack can jump
  between them; the palette meets WCAG AA contrast in both themes.
- **Rescan** from the Home tab — re-queries MediaStore instantly; playlists (stored by MediaStore
  track ID) are never lost. A scan never blocks the UI: the previous library stays visible and a
  thin indicator shows progress.
- **Queue editing** — remove any upcoming song, or clear everything after the current one.
- **Lyrics (LRCLIB, cached offline)** — looked up once per song by title + artist + length, stored
  in Room (DB v3), shown in sync with playback (current line highlighted, tap-to-seek). Auto-fetch
  on play plus a cancellable whole-library batch (one request at a time, honours `Retry-After`),
  Wi‑Fi-only by default; "not found" is remembered so it isn't re-queried on every play.
- **Playback** — shared ExoPlayer inside a `MediaSessionService`: background playback, lock-screen
  / notification / Bluetooth-headset controls, audio focus (pauses on calls), pause on headphone
  unplug, wake lock for local decoding, ±10 s seeks. Broken files are skipped automatically.
  `onTaskRemoved` keeps the foreground service while playing and stops it cleanly when paused; the
  service also answers the legacy `android.media.browse.MediaBrowserService` action; the
  notification permission (Android 13+) is requested together with `READ_MEDIA_AUDIO` on first
  launch and once at launch for installs that granted music access earlier. The service is a
  `MediaLibraryService` with a browse tree (`playback/BrowseTree`: root → Songs / Albums /
  Artists / Playlists / Folders, every container playable and searchable), so Android Auto,
  Wear OS and other media apps can browse and start the library; song ids are the MediaStore ids
  the app itself queues, so the mini-player and Now Playing show whatever a browser started.
- **Crash reporter (offline)** — an uncaught exception is written to app storage with the app /
  Android / device info and the stack trace (`diagnostics/CrashLog`, chained to the previous
  handler); the next launch shows it in a dialog with **Copy & close** and then deletes it.
  Nothing is uploaded.
- **Sound boost (2×)** — optional +6 dB via Android's `LoudnessEnhancer` attached to the player's
  audio session (`playback/SoundBoost`), toggled from Home ⋮, remembered in SharedPreferences,
  re-attached on every audio-session change and released with the player; *not supported on this
  phone* when the ROM lacks the effect (`AudioEffect.queryEffects`).
- **Background-playback check** — `playback/BackgroundPlayback` evaluates the notification
  permission and `PowerManager.isIgnoringBatteryOptimizations`; a Home card with **Allow** /
  **Unrestrict** (`ACTION_APP_NOTIFICATION_SETTINGS` / `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`,
  falling back to the app-details page) and brand-specific steps; *Not now* hides it for 7 days.
- **Playlists (Room + Flow)** — unlimited playlists; `PlaylistEntity` + `PlaylistSongCrossRef(position)`
  for custom ordering; the built-in Favorites playlist is flagged in Room (DB v2 with a migration).
  Create / rename / delete, duplicate names rejected, drag-to-reorder (persisted atomically), batch-add with **Select all / Deselect all**,
  **"Hide songs already in other playlists"** filter and per-song playlist-count badge, add a single
  song from its ⋮ menu, swipe-to-remove with **Undo**, 2×2 artwork covers. Every action reports back
  through a snackbar.
- **YouTube Music-style dark UI, plus a light theme** — `#030303` canvas, `#121212` surfaces,
  `#1E1E1E` inputs/chips, `#262626` menus, `#FFFFFF / #B3B3B3 / #8A8A8A` text tiers, `#FF0033`
  accent; the light palette (`#F7F7F7` canvas, white surfaces, `#111111 / #5C5C5C / #767676`
  text, same accent) is the same roles mapped through `YtmPalette` → `MaterialTheme.colorScheme`.
  Every colour in the app is read through the `Ytm*` composable accessors, so one setting
  (`app_settings/theme`, `ui/theme/ThemeSettings`) re-themes everything, the window background
  and the status-bar icons included. Material 3 typography and shapes, 48 dp touch targets,
  skeleton loading, crossfade screen transitions, full-screen Now Playing with blurred artwork
  backdrop and scrubber.
- **Settings screen** — `ui/screens/SettingsScreen`: theme, sound boost, equalizer, sleep
  timer, playback speed, crossfade, background-playback status (reusing `BackgroundPlaybackCard`),
  lyrics switches and batch progress, hide short clips, find duplicates, playlist export / import
  (.json and .m3u), clear play history, rescan, privacy policy / terms / data-access list,
  build number. Reached from Home ⋮; pushed like the other pages with its own back
  handling.
- **Sleep timer** (`playback/SleepTimer`) — process-wide; 5–90 minute timers via a main-thread
  `Handler`, and an *End of song* mode that polls the player every 500 ms and pauses when the
  current song has ≤ 0.7 s left (with a transition fallback); both fade out over the last
  4 seconds; remaining time shown in Settings and on Now Playing; `SleepTimerFormatTest`
  covers the label.
- **Equalizer** (`playback/SoundEqualizer`) — Android's built-in `android.media.audiofx.Equalizer`
  attached to the player's audio session id, like Sound boost; presets and band count come from
  the device, levels are persisted to SharedPreferences when the sheet closes, *not supported*
  when the ROM has no effect.
- **Hide short clips** (`data/model/ShortClips`) — a pure filter (default under 60 s) applied in
  `LibraryViewModel.publish()`; the switch lives in Settings → Library and shows the hidden count.
- **Recently played / Most played** (`data/model/PlayHistory`, `playback/PlayHistoryStore`) —
  the first *playing* event of a queued song is recorded in a capped (2,000) JSON history in
  SharedPreferences; Home shows the two sections only when non-empty; Settings → Library has
  **Clear play history**. Unit-tested (`PlayHistoryTest`).
- **Duplicate finder** (`data/model/Duplicates`, `ui/screens/DuplicatesScreen`) — same
  normalised title + artist and length within ±2 s; copies sorted largest file first with size,
  kbit/s and folder; the biggest is badged **Best quality**. Removal goes through Android's
  `MediaStore.createTrashRequest` — the system confirmation dialog — so the app never deletes a
  file itself (hidden on Android 8–10, which lack that API). `DuplicatesTest` covers grouping.
- **Playlist backup** (`data/model/PlaylistBackup`) — every playlist (Favorites included) as one
  JSON file (`{"app":"Music","v":1,…}`, name, Favorites flag, sort mode, per-song title / artist /
  album / duration / size / path); import matches by size + length, then title + artist + length,
  then title + length, merges into same-named playlists and reports added / not-found counts.
  `PlaylistBackupTest` covers round-trip and matching tiers.
- **Navigation** — bottom bar with **Home / Library / Search**; back gesture closes overlays
  (queue, Now Playing, playlist) before leaving the app.
- **Android 17 (API 37) compliance** — `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `READ_MEDIA_AUDIO`,
  `READ_EXTERNAL_STORAGE (maxSdk 32)`, `POST_NOTIFICATIONS`, `WAKE_LOCK`,
  `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (for the battery dialog only); `MediaSessionService`
  with `foregroundServiceType="mediaPlayback"`, immutable `MediaSession`.
- **Adaptive launcher icon** — artwork in the 72 dp safe zone, per-density mipmaps, monochrome
  layer for themed icons (Android 13+).
- **Permissions & adaptive layout** — first-launch permission screen (re-checked on resume,
  Settings deep-link); orientation is not locked, so the layout adapts to phones, split-screen,
  foldables and large screens.

## For developers

### Tech stack

| Layer | Choice |
|---|---|
| Language / UI | Kotlin 2.2.20, Jetpack Compose Material 3 (BOM 2025.09.00) |
| Build | AGP 9.5.3, Gradle 9.9.3, KSP 2.2.20-2.0.2, JDK 21 (CI: Temurin 21); R8 shrinking on both build types |
| Tests | JUnit 4 + kotlin-test (JVM unit tests, `app/src/test`), Android Lint, emulator smoke test (CI) |
| SDK | `compileSdk 37`, `targetSdk 37`, `minSdk 26` |
| Playback | AndroidX Media3 1.11.1 (ExoPlayer + MediaSessionService) |
| Database | Room 2.7.1 (KSP), reactive `Flow` |
| Images | Coil 2.7.0 (`AsyncImage`) |
| Coroutines | kotlinx-coroutines-android 1.10.2 |

### Background playback — how it fits together

| Piece | Where | Role |
|---|---|---|
| `PlaybackService : MediaSessionService` | `playback/PlaybackService.kt` | Owns the `MediaSession` and **registers it with `addSession()`** — that registration is what makes Media3 post the media notification and run the service as a **foreground service** (`foregroundServiceType="mediaPlayback"`) while a song plays, which is what survives the screen turning off and the app being swiped between. (It normally happens implicitly when a `MediaController` connects — none does here, see below — so before this call the service never became foreground and phones killed playback in the background.) `onGetSession` serves external controllers (headset / Android Auto / other apps); `onTaskRemoved` keeps the service while playing and `stopSelf()`s when paused; `onDestroy` is the only place the session (and an idle player) is released. |
| Shared `ExoPlayer` | `playback/PlayerManager.kt` | One process-wide player with `AudioAttributes(USAGE_MEDIA, AUDIO_CONTENT_TYPE_MUSIC)`, `handleAudioFocus = true` (pauses on calls, resumes after), `setHandleAudioBecomingNoisy(true)` (headphones unplugged → pause) and `setWakeMode(WAKE_MODE_LOCAL)` (CPU stays awake for decoding). The service creates it in `onCreate`; the UI drives the *same* instance, so there is no controller round-trip for a local-only player and the mini-player / Now Playing are always in sync when the app is reopened. |
| Service start | `PlayerManager.startService` | Plain `startService()` from the foreground UI; Media3 promotes the service itself once the player is really playing (a `startForegroundService()` start would kill the app if the first file is unreadable — see `docs/PLAYBACK_STABILITY.md` §1). |
| UI lifecycle | `MainActivity`, `MusicApp.kt`, ViewModels | Nothing pauses or releases the player in `onPause`/`onStop`/`DisposableEffect`; the Activity only observes state. |
| Manifest | `AndroidManifest.xml` | `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `WAKE_LOCK`, `READ_MEDIA_AUDIO`; the service is `exported="true"` with the `androidx.media3.session.MediaSessionService` and `android.media.browse.MediaBrowserService` actions. |
| Permissions | `MusicApp.kt`, `playback/BackgroundPlayback.kt` | First launch asks for `READ_MEDIA_AUDIO` **and** `POST_NOTIFICATIONS` (Android 13+) together; installs that granted music access earlier get the notification prompt once at launch; the *Keep music playing* card covers the rest (settings deep links, battery optimisation). |

Why not a `MediaController` between the UI and the service? It would only add an asynchronous
hop: both live in the same process, the session's player *is* the UI's player, and the
reliability of background playback comes from the foreground service + wake lock, not from the
controller. (A `MediaController` is what other apps / the system use to reach the session.)

### Smoke test (emulator)

A second workflow, **Smoke test (emulator)**, runs on pull requests that touch the app: it
builds the debug APK, boots Android 14, 15 and 16 emulators, installs the build *over the
previous release* (so the database migration runs on real data), indexes a generated audio file,
taps it to play, opens Now Playing and the lyrics screen, runs the library-wide lyrics lookup,
toggles the sound boost, presses Home and turns the screen off for 30 s (the media session must
still report *playing*, the service *foreground* and the media notification present), revokes the
notification permission to check the one-time prompt, forces a crash and checks that the
crash-report dialog appears on the next launch, and fails — with the crash trace in the run
summary — if the app crashed at any point. It also runs on
every push to `arena/**` branches and manually (*Run workflow*).

### Build the APK — Option A: GitHub Actions (no local Android setup)

Every push to `main` (and every pull request) runs the **Build APK** workflow; you can also start
it manually from the **Actions** tab on any branch (**Run workflow**). When it finishes (~3 min),
open the run and download **`Music-debug.apk`** — a normal, *installable* APK (signed with the
debug key, verified with `apksigner` during the run).

How the workflow (`.github/workflows/build-apk.yml`) works:

| Step | What it does |
|---|---|
| `actions/setup-java` | Temurin **JDK 21** + Gradle dependency cache |
| Set up Android SDK | Uses the **Android SDK that GitHub's ubuntu image already ships** (cmdline-tools, build-tools 37.0.0, `platforms;android-37.0`) — accepts the SDK licences and installs anything missing. No third-party SDK action is used (see *Why not `android-actions/setup-android`?* below). |
| Stable debug signing key | Caches `~/.android/debug.keystore` so every build is signed with the **same** debug key and installs over older builds |
| Configure release signing | Only when `OFFLINE_MUSIC_KEYSTORE_*` secrets exist |
| Build | `./gradlew assembleDebug` (plus `assembleRelease` when signing secrets exist) |
| Collect and verify | `apksigner verify` on every APK — the job fails if an APK is not properly signed |
| Upload | The raw `.apk` files as artifacts (no zip) |
| Publish (tags only) | Pushing a tag such as `v1.0.0` attaches the APKs to a **GitHub Release** |

### Tests and lint

A third workflow, **CI checks** (`.github/workflows/ci-checks.yml`), runs on every push and pull
request and takes about two minutes:

- **Unit tests** — `./gradlew :app:testDebugUnitTest`: JVM tests for the app's pure logic (LRC
  parsing, title clean-up for the lyrics lookup, the playlist sort key, the queue-store codec,
  duration/size labels, folders, duplicates, play history, playlist backup, .m3u import /
  export, playback preferences, the crossfade curve, song-info overrides, the ID3 reader /
  writer, the legal texts — 76 tests at the last count). Failing tests appear as inline
  annotations; the HTML report is uploaded as the `unit-test-report` artifact.
- **Android Lint** — `./gradlew :app:lintDebug`: fails on error-severity findings only; the
  report (HTML + XML) is uploaded as `lint-report`.

Locally the same commands work. Both the debug and the release APK are **shrunk with R8**
(`isMinifyEnabled` + `isShrinkResources`, app-specific keep rules in `app/proguard-rules.pro`);
the debug build additionally uses `-dontobfuscate` (`app/proguard-rules-debug.pro`) so crash
stack traces stay readable.

### Build the APK — Option B: locally

Requirements: **JDK 17 or newer** (21 is what CI uses) and an Android SDK with
**`platforms;android-37.0`** + build-tools **37.0.0**. The Android Gradle Plugin downloads
missing SDK packages automatically once the licences have been accepted
(`yes | sdkmanager --licenses`).

```bash
chmod +x gradlew
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> **Why `android-37.0` and not `android-37`?** From API 37 on, platform packages carry a minor
> version (`android-37.0`, `android-37.1`, …) — there is no plain `platforms;android-37`.
> AGP 9 resolves `compileSdk = 37` to `android-37.0`, so the workflow installs exactly that.
>
> **Build-toolchain note:** the Gradle wrapper is pinned to **9.9.3** (SHA-256 verified) and
> AGP 9.5 ships Kotlin support built in. This project keeps the classic Kotlin Android plugin
> via `android.builtInKotlin=false` / `android.newDsl=false` in `gradle.properties`
> (the supported opt-out for AGP 9; the migration becomes mandatory in AGP 10).

### Signed release APKs (optional)

Every APK users install must carry the **same** signing key, or Android refuses to install a new
version over the installed one — and the key should never be committed. The workflow therefore signs
the published `Music-debug.apk` (and additionally builds `assembleRelease`) **only when** these
repository secrets exist (**Settings → Secrets and variables → Actions**); a tag without them builds,
but publishes no release (the run shows a warning):

| Secret | Content |
|---|---|
| `OFFLINE_MUSIC_KEYSTORE_BASE64` | your `.jks`/`.keystore` file, Base64-encoded |
| `OFFLINE_MUSIC_KEYSTORE_PASSWORD` | keystore password |
| `OFFLINE_MUSIC_KEY_ALIAS` | key alias inside the keystore |
| `OFFLINE_MUSIC_KEY_PASSWORD` | password of that key |

Create a keystore once (keep it and the passwords somewhere safe — you need the *same* key
for every future update of the app):

```bash
keytool -genkeypair -v -keystore music.jks -alias music \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 music.jks        # paste this into OFFLINE_MUSIC_KEYSTORE_BASE64
```

On a phone without a PC, the same `keytool` command runs in the [Termux](https://f-droid.org/en/packages/com.termux/)
app (`pkg install openjdk-17`); `base64 -w0 music.jks` prints the value for the first secret. Keep a copy of
`music.jks` and the password somewhere safe — without them no future version can install over the current one.
The same four values work locally through environment variables —
`OFFLINE_MUSIC_KEYSTORE_FILE=/path/music.jks`, `OFFLINE_MUSIC_KEYSTORE_PASSWORD`,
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
├── MainActivity.kt                  # Single-activity host (ViewModels, Compose root)
├── MusicApplication.kt              # Application class
├── data/
│   ├── model/Track.kt               # MediaStore track model + duration/size formatting
│   ├── model/Album.kt               # Album / Artist, derived from tracks (no Room table)
│   ├── db/                          # PlaylistEntity (+Favorites flag), PlaylistSongCrossRef, PlaylistDao, LyricsEntity/LyricsDao, TrackOverride, AppDatabase (v5, migrations)
│   ├── lyrics/                      # LyricsRepository: LRCLIB client, LRC parser, title clean-up
│   ├── model/M3U.kt, PlaylistBackup.kt, Duplicates.kt, PlayHistory.kt, ShortClips.kt, Folder.kt, PlaylistSort.kt
│   ├── repository/                  # MusicRepository (MediaStore scan), PlaylistRepository
│   └── tags/                        # Id3 (ID3v2 reader/writer, pure Kotlin), TagEditor (file write + consent)
├── playback/
│   ├── PlaybackService.kt           # MediaSessionService (foreground mediaPlayback)
│   ├── PlayerManager.kt             # Shared ExoPlayer singleton + queue helpers
│   ├── PlaybackPrefs.kt, Crossfade.kt, SleepTimer.kt, SoundBoost.kt, SoundEqualizer.kt
│   └── QueueStore.kt, PlayHistoryStore.kt, BrowseTree.kt, BackgroundPlayback.kt
├── ringtone/RingtoneSetter.kt       # Use as ringtone / alarm / notification (system dialogs only)
├── widget/MusicWidget.kt            # Home-screen widget (RemoteViews) + its provider
└── ui/
    ├── MusicApp.kt                  # Navigation, snackbar host, sheets & dialogs wiring
    ├── theme/                       # Dark palette / typography / shapes / vector icons
    ├── viewmodels/                  # LibraryViewModel, PlayerViewModel, LyricsViewModel
    ├── components/                  # SongRow, MiniPlayer, NowPlayingSheet, LyricsScreen, PlaylistEditorSheet, dialogs…
    └── screens/                     # Home, Library, Search, PlaylistDetail, Albums/Artists, Permission
app/src/main/res/
├── drawable/ic_launcher_background.xml   # Adaptive-icon background (deep navy)
├── mipmap-anydpi-v26/             # Adaptive launcher icon (background + foreground + monochrome layers)
├── mipmap-{mdpi…xxxhdpi}/         # Launcher artwork (foreground) + monochrome note silhouette, per density
├── layout/music_widget.xml        # Home-screen widget layout
├── xml/music_widget_info.xml      # Widget provider info
├── raw/privacy_policy.md, terms_of_service.md   # Shown in Settings → Privacy & about
└── values/strings.xml             # App display name ("Music") + widget strings
docs/PLAYBACK_STABILITY.md         # What caused the playback crashes and how each was fixed
```

## Notes for developers

- Playback crash analysis and fixes: [`docs/PLAYBACK_STABILITY.md`](docs/PLAYBACK_STABILITY.md).
- Playlists reference MediaStore IDs: deleting or adding files never wipes them; a deleted file
  simply disappears from the playlist view.
- Repository layout: the application id is `com.offlinemusic.player`; the display name is
  `Music` (`res/values/strings.xml`).
