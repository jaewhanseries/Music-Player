# Privacy policy — Music (offline music player)

Music is a free, offline music player for Android. It plays the audio files that are already on your phone. This page explains what the app can access and what leaves your device (spoiler: nothing, except what you ask for yourself — lyrics, or a download).

## What Music reads on your phone

- **Your music files** (the "Music & audio" permission): titles, artists, albums, durations and artwork, so the app can list and play them. The files stay where they are. Music changes a file only when you tap **Also update the file's tags** in *Song Info → Edit* (MP3, title / artist / album only) — and Android asks you to confirm before that happens.
- **Your own data in the app**: playlists, favourites, play history, lyrics, recent search terms, equalizer and other settings. All of it is kept in the app's private storage on your phone. Other apps cannot read it, and it is never uploaded.
- **Notifications** (the "Notifications" permission): only to show the playback controls while music plays.
- **Song info edits** you make in the app are stored in the app only; the audio file itself is not changed unless you switch on **Also update the file's tags**.
- **Downloads** you start are saved as ordinary audio files in the shared `Music/Jamendo` or `Music/Downloads` folder, so every player on the phone can see them. They are listed in the **Downloads** playlist.

## What leaves your phone

Only what you ask for, and only then:

- **Lyrics** — when lyrics are looked up, automatically when a song starts (if "Find lyrics when a song plays" is on) or when you tap "Get lyrics for all songs", the app sends the song's **title, artist and length** to **lrclib.net**, an open lyrics database, and receives the lyrics back.
- **Free music (Jamendo)** — when you search, the words you type and your own Jamendo **Client ID** go to **api.jamendo.com**; when you download a song, the file comes from Jamendo's file server.
- **Download from a link** — the link you paste (or share to Music) is requested from whatever server it points to. That server sees the request like any website visit.
- **Update check** — when Music opens (and only if *Check for updates* is on, under Settings → Privacy & about), it asks **GitHub** which version is the latest release. Nothing about you or your phone is sent — only the request itself. The notice then links to the download on GitHub.

Every request goes straight from your phone to that service; Music has no server of its own. If you switch off the update check and never use lyrics or downloads, no data is ever sent. Downloads are Wi‑Fi only unless you allow mobile data.

## What Music does not do

- No account, no sign-in, no email address, no name, no age.
- No advertising, no analytics, no crash reports sent anywhere. If the app crashes, the report stays on your phone until you copy it yourself.
- No tracking, no device identifiers, no location, no contacts, no photos, no microphone, no clipboard reading.
- No SDKs besides the libraries the app is built with (AndroidX / Jetpack, Media3, Room, Coil). None of them collect or send data; Coil loads artwork from your own phone and, for Jamendo results you asked for, from Jamendo's server.

## Deleting your data

Everything the app stores lives in the app. "Settings → Library → Clear play history" wipes the play history, "Settings → Privacy & about → Clear recent searches" forgets the search terms saved under Search, and "Settings → Privacy & about → Clear lyrics cache" forgets every stored lyric lookup. Uninstalling Music — or Android's Settings → Apps → Music → Storage → Clear storage — removes playlists, lyrics, song-info edits, settings and the saved Client ID. Your music files — including songs you downloaded — are not touched by any of this; delete those like any other file if you no longer want them.

## Changes

If this policy ever changes, the updated version ships with the app and is always available offline under Settings → Privacy policy.

Last updated: 10 December 2026 (app version 1.4).
