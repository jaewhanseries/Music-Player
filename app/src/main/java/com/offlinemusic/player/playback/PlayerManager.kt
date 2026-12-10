package com.offlinemusic.player.playback

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.ExoPlayer
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.widget.MusicWidget

/**
 * Single shared ExoPlayer instance.
 *
 * The UI and [PlaybackService] deliberately use the SAME player: the service creates it
 * in onCreate via [getOrCreatePlayer], and the UI can therefore control playback
 * synchronously (no MediaController round-trip needed for a local-only player).
 * MediaSessionService still owns the foreground notification / lock-screen / headset
 * controls.
 *
 * Stability notes (why things are the way they are):
 *  - The service is started with [Context.startService] (not `startForegroundService`).
 *    MediaSessionService calls `startForeground()` itself, but only while the player is
 *    `playWhenReady` AND in STATE_READY/STATE_BUFFERING. Starting it via
 *    `startForegroundService()` and then hitting an unreadable file (→ STATE_IDLE) or an
 *    empty queue means `startForeground()` is never called and Android kills the app with
 *    `ForegroundServiceDidNotStartInTimeException` after 5 seconds. A plain started service
 *    has no such deadline; the service promotes itself as soon as playback really starts.
 *  - [C.WAKE_MODE_LOCAL] holds a PARTIAL_WAKE_LOCK while local files are playing, so the
 *    CPU does not sleep and stall playback when the screen is off.
 *  - Audio focus and "becoming noisy" (headphones unplugged) are handled by ExoPlayer.
 */
// Player.Listener.onAudioSessionIdChanged is marked @UnstableApi by Media3 (lint's UnsafeOptInUsageError).
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
object PlayerManager {

    private var player: ExoPlayer? = null
    private var appContext: Context? = null

    fun getOrCreatePlayer(context: Context): ExoPlayer {
        return player ?: buildPlayer(context).also { player = it }
    }

    private fun buildPlayer(context: Context): ExoPlayer {
        appContext = context.applicationContext
        val built = ExoPlayer.Builder(context.applicationContext)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            // Keep the CPU awake for local playback (needs the WAKE_LOCK permission, which
            // the manifest declares). Without it playback can stall once the screen is off.
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()
        // Speed and crossfade are player settings (Settings → Playback), restored here so they
        // apply to a freshly built player exactly as to the one the user changed them on.
        PlaybackPrefs.load(context)
        built.setPlaybackSpeed(PlaybackPrefs.speed.value)
        Crossfade.configure(context, PlaybackPrefs.crossfadeMs.value)
        // The sound boost attaches to the audio session, which only exists once a track is
        // prepared — so listen for it rather than attaching here.
        built.addListener(object : Player.Listener {
            /** Set once the current item has been counted for the play history; reset per item. */
            private var countedCurrent = false

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                SoundBoost.onAudioSessionChanged(audioSessionId)
                SoundEqualizer.onAudioSessionChanged(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // While playing nothing else fires, so take a position snapshot now and then.
                mainHandler.removeCallbacks(periodicSave)
                if (isPlaying) mainHandler.postDelayed(periodicSave, QUEUE_SAVE_EVERY_MS)
                Crossfade.onPlayingChanged(isPlaying)
                appContext?.let { MusicWidget.update(it) }
                // A song counts as played the first moment it actually makes sound — not on
                // pause/resume, and not for a queue that was merely restored (paused) at launch.
                if (isPlaying) countPlayed(built)
            }

            /** Records the current item once per item: on its first "playing" moment. */
            fun countPlayed(p: Player) {
                if (countedCurrent || !p.isPlaying) return
                countedCurrent = true
                p.currentMediaItem?.mediaId?.toLongOrNull()?.let { PlayHistoryStore.record(it) }
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                // Queue edited (songs added / removed / reordered): an overlap may be fading
                // in a song that is no longer next; drop it and let the watch restart.
                Crossfade.onTimelineChanged()
            }

            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                // Our own hand-off seek during a crossfade has landed: swap the players over.
                if (reason == Player.DISCONTINUITY_REASON_SEEK) Crossfade.onSeekFinished()
            }

            /** One callback per state batch: the moment to remember the queue for next launch. */
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_PLAYBACK_STATE_CHANGED,
                        Player.EVENT_PLAY_WHEN_READY_CHANGED,
                        Player.EVENT_TIMELINE_CHANGED,
                        Player.EVENT_POSITION_DISCONTINUITY,
                        Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                        Player.EVENT_REPEAT_MODE_CHANGED
                    )
                ) {
                    appContext?.let { QueueStore.save(it, player) }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                countedCurrent = false
                Crossfade.onTransition(reason)
                appContext?.let { MusicWidget.update(it) }
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
                ) {
                    // Sleep timer, "end of song" mode: if the end-of-track watch somehow missed the
                    // last second, stop here instead of letting the next song play.
                    SleepTimer.onTrackTransitioned()
                    // Gapless auto-advance keeps `isPlaying` true, so onIsPlayingChanged does not
                    // fire for the next song — count it here (no-op if it is not playing yet).
                    countPlayed(built)
                }
            }
        })
        return built
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val periodicSave: Runnable = object : Runnable {
        override fun run() {
            val p = player ?: return
            val ctx = appContext ?: return
            if (p.isPlaying) {
                QueueStore.save(ctx, p)
                mainHandler.postDelayed(this, QUEUE_SAVE_EVERY_MS)
            }
        }
    }
    private const val QUEUE_SAVE_EVERY_MS = 15_000L

    fun playerOrNull(): Player? = player

    /** ExoPlayer instance (needed when reading timeline details in sync helpers). */
    fun exoPlayerOrNull(): ExoPlayer? = player

    /**
     * Puts [saved] back into the player after a fresh start: same queue, same song, same
     * position, shuffle and repeat — prepared but *paused*, so nothing plays (and no
     * notification appears) until the user taps ▶. False when the player already has a queue
     * (music kept playing in the background while the app was rebuilt) or [saved] is empty.
     */
    fun restoreQueue(context: Context, saved: QueueStore.Saved): Boolean {
        if (saved.tracks.isEmpty()) return false
        val existing = player ?: getOrCreatePlayer(context)
        if (existing.mediaItemCount > 0) return false
        appContext = context.applicationContext
        existing.setMediaItems(saved.tracks.map { it.toMediaItem() }, saved.index, saved.positionMs)
        existing.shuffleModeEnabled = saved.shuffle
        existing.repeatMode = saved.repeatMode
        existing.prepare()
        return true
    }

    /** Reads the MediaItem metadata title/artist back out of the player timeline. */
    fun mediaMetadataAt(index: Int): MediaMetadata? {
        val p = player ?: return null
        if (index < 0 || index >= p.mediaItemCount) return null
        return p.getMediaItemAt(index).mediaMetadata
    }

    /**
     * Makes sure [PlaybackService] is running so playback gets a notification / lock-screen
     * controls. We are always called from the foreground UI, so a normal `startService` is
     * allowed on every API level; the foreground fallback only matters on the off chance
     * Android considers the app backgrounded at that moment.
     */
    fun startService(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, PlaybackService::class.java)
        try {
            appContext.startService(intent)
        } catch (_: IllegalStateException) {
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    /**
     * Frees decoder / audio-thread resources once nothing is playing. Called from
     * [PlaybackService.onDestroy] (e.g. the user swiped the app away while paused) so a
     * stale player is not kept alive for the lifetime of the process.
     */
    fun releaseIfIdle(context: Context) {
        val p = player ?: return
        val busy = p.isPlaying || (p.playWhenReady && p.playbackState == Player.STATE_BUFFERING)
        if (busy) return
        // Last chance to remember the queue: nothing will fire once the player is gone.
        mainHandler.removeCallbacks(periodicSave)
        QueueStore.save(context, p)
        // Still shows the last song (paused) now that the player is about to go away.
        MusicWidget.update(context)
        player = null
        SoundBoost.onPlayerReleased()
        SoundEqualizer.onPlayerReleased()
        Crossfade.release()
        runCatching { p.release() }
    }

    /**
     * Song info edited in the library: refresh the queued copies that are not the one playing
     * (so the notification shows the corrected name when their turn comes). The current item
     * is left alone — replacing it would re-prepare the stream.
     */
    fun refreshTrackInfo(track: Track) {
        val p = player ?: return
        val current = p.currentMediaItemIndex
        for (index in 0 until p.mediaItemCount) {
            if (index != current && p.getMediaItemAt(index).mediaId == track.id.toString()) {
                runCatching { p.replaceMediaItem(index, track.toMediaItem()) }
            }
        }
    }

    /** Playback speed (pitch preserved); remembered through [PlaybackPrefs]. */
    fun setPlaybackSpeed(speed: Float) {
        player?.setPlaybackSpeed(speed.coerceIn(0.1f, 8f))
    }

    /** The silent second player a crossfade fades the next song in on (see [Crossfade]). */
    internal fun fadePlayer(): ExoPlayer? {
        val main = player ?: return null
        val context = appContext ?: return null
        return Crossfade.obtainFadePlayer(context, main)
    }

    internal fun releaseFadePlayer() = Crossfade.release()

    fun playQueue(
        context: Context,
        tracks: List<Track>,
        startIndex: Int,
        shuffle: Boolean = false
    ) {
        if (tracks.isEmpty()) return
        startService(context)
        val p = getOrCreatePlayer(context)
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        p.setMediaItems(tracks.map { it.toMediaItem() }, safeIndex, 0L)
        p.shuffleModeEnabled = shuffle
        p.prepare()
        p.play()
    }

    fun playNext(context: Context, track: Track) {
        startService(context)
        val p = getOrCreatePlayer(context)
        if (p.mediaItemCount == 0) {
            p.setMediaItem(track.toMediaItem())
            p.prepare()
            p.play()
        } else {
            // Insert right after the currently playing item.
            val current = p.currentMediaItemIndex
            val at = if (current >= 0) (current + 1).coerceAtMost(p.mediaItemCount) else p.mediaItemCount
            p.addMediaItem(at, track.toMediaItem())
        }
    }

    /** Appends [track] to the end of the queue (starts it if nothing is playing yet). */
    fun addToQueue(context: Context, track: Track) {
        startService(context)
        val p = getOrCreatePlayer(context)
        if (p.mediaItemCount == 0) {
            p.setMediaItem(track.toMediaItem())
            p.prepare()
            p.play()
        } else {
            p.addMediaItem(track.toMediaItem())
        }
    }

    /** Removes the queue item at [index]; if it was playing, ExoPlayer moves on to what takes its place. */
    fun removeFromQueue(index: Int): Boolean {
        val p = player ?: return false
        if (index !in 0 until p.mediaItemCount) return false
        p.removeMediaItem(index)
        return true
    }

    /**
     * Drag-reorder: moves one queued item to another slot. ExoPlayer updates
     * `currentMediaItemIndex` itself when the playing item is involved, so playback
     * continues on the same song without a transition.
     */
    fun moveMediaItem(fromIndex: Int, toIndex: Int): Boolean {
        val p = player ?: return false
        if (fromIndex == toIndex) return true
        if (fromIndex !in 0 until p.mediaItemCount) return false
        if (toIndex !in 0 until p.mediaItemCount) return false
        p.moveMediaItem(fromIndex, toIndex)
        return true
    }

    /** Drops every item after the current one (the current song keeps playing). Returns how many. */
    fun clearUpcoming(): Int {
        val p = player ?: return 0
        val current = p.currentMediaItemIndex
        val first = if (current >= 0) current + 1 else 0
        val removed = p.mediaItemCount - first
        if (removed > 0) p.removeMediaItems(first, p.mediaItemCount)
        return removed.coerceAtLeast(0)
    }

    fun togglePlayPause(context: Context) {
        val p = player ?: getOrCreatePlayer(context)
        if (p.isPlaying) {
            p.pause()
            return
        }
        if (p.mediaItemCount == 0) return // nothing queued — nothing to resume
        // A queue restored at launch (see restoreQueue) has no service yet — it brings the
        // notification / lock-screen controls, so make sure it is running before we play.
        startService(context)
        if (p.playbackState == Player.STATE_IDLE) {
            // After an error or stop(): re-prepare before (re)starting the current item.
            p.prepare()
        }
        p.play()
    }

    fun seekTo(positionMs: Long) {
        playerOrNull()?.seekTo(positionMs)
    }

    fun seekToNext() {
        playerOrNull()?.seekToNextMediaItem()
    }

    fun seekToPrevious() {
        playerOrNull()?.seekToPreviousMediaItem()
    }

    fun setShuffle(enabled: Boolean) {
        playerOrNull()?.shuffleModeEnabled = enabled
    }

    fun setRepeatMode(mode: Int) {
        playerOrNull()?.repeatMode = mode
    }
}

fun Track.toMediaItem(): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .apply {
            if (artworkUri != android.net.Uri.EMPTY) setArtworkUri(artworkUri)
            // Duration and album id travel with the item so QueueStore can rebuild a Track
            // from the player alone (the album id drives the album-artwork fallback).
            // (MediaMetadata.durationMs is @Nullable in media3 1.11 — unset means "unknown".)
            if (durationMs > 0) setDurationMs(durationMs)
            setExtras(android.os.Bundle().apply { putLong(QueueStore.KEY_ALBUM_ID, albumId) })
        }
        .build()
    return MediaItem.Builder()
        .setUri(uri)
        .setMediaId(id.toString())
        .setMediaMetadata(metadata)
        .build()
}
