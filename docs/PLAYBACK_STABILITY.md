# Playback stability — what crashed and how it was fixed

This note accompanies the playback refactor. It explains each failure mode that
could take the app down during playback and the change that removes it.

## 1. `ForegroundServiceDidNotStartInTimeException` (the main crash)

**Symptom:** tapping a song — or resuming after the app had been backgrounded —
killed the process with a "force stop" within about five seconds.

**Cause:** the service was started with `startForegroundService()`. On Android
12+ that imposes a hard requirement: the service **must** call
`startForeground()` within ~5 seconds, or the system kills the app.

Media3's `MediaSessionService` does not promote itself to the foreground
immediately. It only does so once a session player is `playWhenReady` **and** in
`STATE_READY` or `STATE_BUFFERING`. If the first item is unreadable (missing
file, unsupported codec, truncated download) the player goes to `STATE_IDLE`
instead and the service never becomes foreground — so the timer expires and
the app is killed. The same happened with an empty queue.

**Fix:** the service is now started with plain `startService()` and Media3 is
left to promote itself when playback is actually ready. A foreground start is
used only as a fallback if `startService()` throws `IllegalStateException`
(app in the background on Android 8+), and even then only when a track is
about to be played.

## 2. Unhandled player errors

**Symptom:** selecting a corrupt or unsupported file crashed the app.

**Cause:** `Player.Listener.onPlayerError()` was never implemented, so an
`ExoPlaybackException` surfaced as an uncaught failure with no recovery.

**Fix:** `onPlayerError` now skips to the next playable item, bounded by the
number of items in the queue so a queue made entirely of broken files cannot
loop forever. Each skip shows a snackbar ("Couldn't play *X* — skipping"). When
nothing is left to play, the player stops cleanly instead of erroring again.

## 3. Unhandled coroutine exceptions in ViewModels

**Symptom:** any Room/MediaStore failure (disk I/O error, permission revoked
mid-scan) crashed the app.

**Fix:** all ViewModel work goes through `launchSafely`, which catches the
exception and turns it into a snackbar message instead of propagating it to the
thread's uncaught-exception handler.

## 4. UI freezes on track change / large libraries

**Causes & fixes:**

- The progress ticker ran continuously and republished `positionMs` into a
  `StateFlow` read at the screen root, so every 500 ms the **entire** screen
  recomposed — including 10 000-row `LazyColumn`s. The ticker now runs only
  while playing, and `positionMs`/`durationMs` are passed down as `State<Long>`
  into the mini-player / now-playing composables only, so the root never
  invalidates.
- Playlist cover and track-count lookups were O(playlists × tracks); they are
  now built once per update with `associateBy` (O(n + m)).
- Sorting and search filtering are wrapped in `remember(keys)` so they run
  once per library change or keystroke, not per recomposition.
- Library scanning is generation-guarded: an older scan that finishes after a
  newer one is discarded, so results can never arrive out of order.

## 5. Audio focus, wake lock, and lifecycle

- Audio focus is handled by ExoPlayer (via `MediaSession`), so playback pauses
  correctly on calls and resumes afterwards.
- `setWakeMode(C.WAKE_MODE_LOCAL)` keeps the CPU awake while a local file is
  being decoded, preventing stalls when the screen is off.
- `PlaybackService.onTaskRemoved`: swiping the app away from Recents while something is
  playing leaves the foreground service alone (playback continues); while paused/idle it
  pauses and calls `stopSelf()`. `onDestroy` — the only place that releases the session —
  also drops the player through `releaseIfIdle()`, so a swipe-away while paused no longer leaks
  an `ExoPlayer` + service.
- The Activity and the ViewModels never pause or release the player in `onPause` / `onStop` /
  `DisposableEffect`; the UI observes the same process-wide player that the service's session
  wraps, so the mini-player and Now Playing are correct when the app is reopened.
- `MediaSession` uses `FLAG_IMMUTABLE` as required on Android 14+.

## 6. The "Play Next" duplicate-key crash

**Symptom:** tapping "Play next" twice on the same song, then opening the queue,
crashed the app.

**Cause:** the queue `LazyColumn` used the track id as its `key`, and the same
song can legitimately appear more than once after "Play next". Compose throws
`IllegalArgumentException: Key was already used` on duplicate keys.

**Fix:** queue rows are not keyed by track id.

## 7. Other broken links / regressions fixed

- Every playlist action (create, rename, delete, add, remove) now reports
  through a snackbar, and removals offer **Undo** (re-inserted at the original
  position).
- Back gesture now closes the queue / now-playing overlays and playlist view
  before leaving the app.
- Permission is re-checked on resume so granting it in system Settings works
  without a restart.
