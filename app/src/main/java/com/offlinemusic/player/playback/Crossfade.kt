package com.offlinemusic.player.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crossfade: the last [durationMs] of a song overlap the first of the next one, with an
 * equal-power volume curve (sum of squares constant — no dip in loudness in the middle).
 *
 * ExoPlayer plays one item at a time, so the overlap needs a second, silent-by-default
 * player ([PlayerManager.fadePlayer]) that starts the *next* item while the main player is
 * still finishing the current one. When the main player then advances on its own, it is
 * seeked to where the overlap got to and takes over at full volume — the second player
 * stops. The hand-off is the same stream at the same position, so it is inaudible apart
 * from a few milliseconds. The media session, notification, queue, history and lyrics all
 * stay attached to the main player; they never see the second one.
 *
 * Opt-in (Settings → Playback → Crossfade); off by default. Everything runs on the main
 * thread like the rest of [PlayerManager]. Only the main player's `volume` is touched, and
 * only while an overlap runs — it is put back to 1 on every exit path.
 */
object Crossfade {

    private var durationMs = 0L
    private var active = false
    private var startedAt = 0L
    private var handoffPending = false
    private var fadePlayer: ExoPlayer? = null

    private val handler = Handler(Looper.getMainLooper())

    val isEnabled: Boolean get() = durationMs > 0L

    /** Remembers the chosen length; 0 turns crossfade off and ends any overlap running. */
    fun configure(context: Context, ms: Int) {
        val wasEnabled = isEnabled
        durationMs = ms.toLong().coerceAtLeast(0L)
        if (ms <= 0) {
            cancel()
            if (wasEnabled) PlayerManager.releaseFadePlayer()
        } else if (!wasEnabled) {
            // Switched on while something plays: start looking for the end of the song now.
            onPlayingChanged(PlayerManager.exoPlayerOrNull()?.isPlaying == true)
        }
    }

    /** The second player, created on first use without audio-focus handling (it must not steal focus from the main one). */
    internal fun obtainFadePlayer(context: Context, like: ExoPlayer): ExoPlayer? {
        fadePlayer?.let { return it }
        val built = runCatching {
            ExoPlayer.Builder(context.applicationContext)
                .setAudioAttributes(like.audioAttributes, /* handleAudioFocus = */ false)
                .setHandleAudioBecomingNoisy(false)
                .build()
        }.getOrNull()
        built?.volume = 0f
        fadePlayer = built
        return built
    }

    /** Frees the second player (PlaybackService.onDestroy / turning the feature off). */
    fun release() {
        cancel()
        fadePlayer?.let { runCatching { it.release() } }
        fadePlayer = null
    }

    // ---- hooks from PlayerManager's listener ------------------------------------------

    fun onPlayingChanged(isPlaying: Boolean) {
        if (!isEnabled) return
        handler.removeCallbacks(watch)
        if (isPlaying && !active) handler.postDelayed(watch, WATCH_MS)
    }

    /** The main player moved to another item: an overlap's natural end, or a skip that cuts it short. */
    fun onTransition(reason: Int) {
        if (!active) return
        val main = PlayerManager.exoPlayerOrNull()
        val fade = fadePlayer
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && main != null && fade != null && fade.isPlaying) {
            // The main player is at the start of the next song, silent (volume 0): jump it to
            // where the overlap got to; once the seek lands (onSeekFinished) it takes over.
            handler.removeCallbacks(ramp)
            handoffPending = true
            active = false
            main.seekTo(fade.currentPosition)
            handler.postDelayed({ if (handoffPending) finishHandoff() }, HANDOFF_SAFETY_MS)
        } else {
            cancel()
        }
    }

    /** Our hand-off seek landed: swap volumes and stop the second player. */
    fun onSeekFinished() {
        if (!handoffPending) return
        finishHandoff()
    }

    private fun finishHandoff() {
        handoffPending = false
        handler.removeCallbacks(ramp)
        PlayerManager.exoPlayerOrNull()?.volume = 1f
        fadePlayer?.stop()
        if (PlayerManager.exoPlayerOrNull()?.isPlaying == true) handler.postDelayed(watch, WATCH_MS)
    }

    /** Queue changed (songs added/removed/reordered): the song being faded in may no longer be next. */
    fun onTimelineChanged() {
        if (active) cancel()
    }

    /** Ends an overlap now and restores the main player's volume. */
    fun cancel() {
        handler.removeCallbacks(ramp)
        handler.removeCallbacks(watch)
        val wasRunning = active || handoffPending
        active = false
        handoffPending = false
        if (wasRunning) {
            fadePlayer?.stop()
            PlayerManager.exoPlayerOrNull()?.volume = 1f
        }
    }

    // ---- the overlap itself ------------------------------------------------------------

    private val watch: Runnable = object : Runnable {
        override fun run() {
            if (!isEnabled || active) return
            val main = PlayerManager.exoPlayerOrNull() ?: return
            if (!main.isPlaying) return // onPlayingChanged re-arms when playback resumes
            val duration = main.duration
            val remaining = duration - main.currentPosition
            if (duration > 0 && main.hasNextMediaItem() && remaining <= durationMs) {
                begin(main)
                return
            }
            handler.postDelayed(this, WATCH_MS)
        }
    }

    private fun begin(main: ExoPlayer) {
        // Player has no "next item" getter (media3 1.11), only the index.
        val nextIndex = main.nextMediaItemIndex
        if (nextIndex < 0) return
        val next: MediaItem = main.getMediaItemAt(nextIndex)
        val fade = PlayerManager.fadePlayer() ?: return
        fade.setPlaybackSpeed(main.playbackParameters.speed)
        fade.setMediaItem(next, 0L)
        fade.volume = 0f
        fade.prepare()
        fade.play()
        active = true
        startedAt = SystemClock.elapsedRealtime()
        handler.removeCallbacks(ramp)
        handler.post(ramp)
    }

    private val ramp: Runnable = object : Runnable {
        override fun run() {
            if (!active) return
            val main = PlayerManager.exoPlayerOrNull()
            val fade = fadePlayer
            if (main == null || fade == null) return cancel()
            if (!main.isPlaying) return cancel() // paused (user, call, sleep timer): no overlap to keep
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            // The end of the song should have triggered a transition by now; if the duration
            // estimate was off, do not leave the main player silent forever.
            if (elapsed > durationMs + OVERRUN_MS) return cancel()
            val t = (elapsed.toFloat() / durationMs).coerceIn(0f, 1f)
            main.volume = mainGain(t)
            fade.volume = fadeGain(t)
            handler.postDelayed(this, RAMP_MS)
        }
    }

    // ---- the curve (pure — unit-tested) ------------------------------------------------

    /** Main player's gain over the overlap, t = 0…1: 1 → 0 on a quarter cosine. */
    fun mainGain(t: Float): Float = cos((t.coerceIn(0f, 1f)) * (PI / 2.0)).toFloat()

    /** Second player's gain over the overlap, t = 0…1: 0 → 1 on a quarter sine. */
    fun fadeGain(t: Float): Float = sin((t.coerceIn(0f, 1f)) * (PI / 2.0)).toFloat()

    private const val WATCH_MS = 200L
    private const val RAMP_MS = 50L
    private const val OVERRUN_MS = 1_500L
    private const val HANDOFF_SAFETY_MS = 400L
}
