package com.offlinemusic.player.playback

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Sleep timer: pause after N minutes, or when the current song ends.
 *
 * Lives next to the player (process-wide), not in the Activity, so it keeps running while the
 * app is in the background — the situation it is meant for. Timed mode is a main-thread
 * Handler post. "End of song" mode watches the last seconds of the track (every 500 ms) and
 * pauses before the next one starts; if a transition still slips through, [PlayerManager]
 * reports it through [onTrackTransitioned]. Both modes fade the volume out over the last
 * [FADE_MS] before pausing, then put it back, so the next play is at normal volume. Nothing
 * is persisted: a timer belongs to this session (the process dying stops the music anyway).
 */
object SleepTimer {
    /** Choices offered by the dialog, in minutes. */
    val DURATIONS_MINUTES: List<Int> = listOf(5, 10, 15, 30, 45, 60, 90)

    private val _endsAtMs = MutableStateFlow<Long?>(null)
    /** Epoch milliseconds at which the timed mode pauses playback; null when off. */
    val endsAtMs: StateFlow<Long?> = _endsAtMs

    private val _afterCurrentTrack = MutableStateFlow(false)
    val afterCurrentTrack: StateFlow<Boolean> = _afterCurrentTrack

    private val _chosenMinutes = MutableStateFlow<Int?>(null)
    /** The length the user picked in timed mode (so the dialog can tick the same option). */
    val chosenMinutes: StateFlow<Int?> = _chosenMinutes

    val isActive: Boolean get() = _endsAtMs.value != null || _afterCurrentTrack.value

    private const val TICK_MS = 500L
    /** Pause once this little is left of the song: the usual fade-out / silence, not the music. */
    private const val END_CUTOFF_MS = 700L
    /** The volume ramps down over this long before the pause (both modes). */
    private const val FADE_MS = 4_000L
    private const val FADE_TICK_MS = 100L

    private val handler = Handler(Looper.getMainLooper())

    /** Volume the player had when our fade started; restored after the pause. */
    private var fadeStartVolume = 1f

    /** Timed mode: the deadline is close — start (and keep) fading until it passes. */
    private val fire: Runnable = object : Runnable {
        override fun run() {
            val p = PlayerManager.playerOrNull() ?: return clear()
            if (System.currentTimeMillis() >= (_endsAtMs.value ?: Long.MAX_VALUE)) {
                p.pause()
                return clear()
            }
            if (p.isPlaying) {
                val remaining = (_endsAtMs.value ?: 0L) - System.currentTimeMillis()
                p.volume = fadeStartVolume * (1f - rampFraction(remaining))
            }
            handler.postDelayed(this, FADE_TICK_MS)
        }
    }

    /** End-of-song mode: watch the track; fade over the last [FADE_MS], pause at [END_CUTOFF_MS]. */
    private val watchEnd: Runnable = object : Runnable {
        override fun run() {
            val p = PlayerManager.playerOrNull() ?: return clear()
            val duration = p.duration
            val remaining = if (duration > 0) duration - p.currentPosition else Long.MAX_VALUE
            if (!p.isPlaying) return // paused by someone else: nothing to watch
            if (remaining <= END_CUTOFF_MS) {
                p.pause()
                return clear()
            }
            p.volume = fadeStartVolume * (1f - rampFraction(remaining))
            handler.postDelayed(this, TICK_MS)
        }
    }

    /** 0 while more than [FADE_MS] is left, 1 at the deadline. */
    private fun rampFraction(remainingMs: Long): Float =
        (1f - remainingMs.toFloat() / FADE_MS).coerceIn(0f, 1f)

    fun start(minutes: Int) {
        handler.removeCallbacks(fire)
        handler.removeCallbacks(watchEnd)
        _afterCurrentTrack.value = false
        val durationMs = minutes * 60_000L
        _chosenMinutes.value = minutes
        _endsAtMs.value = System.currentTimeMillis() + durationMs
        fadeStartVolume = PlayerManager.playerOrNull()?.volume ?: 1f
        handler.postDelayed(fire, (durationMs - FADE_MS).coerceAtLeast(0L))
    }

    fun startAfterCurrentTrack() {
        handler.removeCallbacks(fire)
        handler.removeCallbacks(watchEnd)
        _endsAtMs.value = null
        _chosenMinutes.value = null
        _afterCurrentTrack.value = true
        fadeStartVolume = PlayerManager.playerOrNull()?.volume ?: 1f
        handler.postDelayed(watchEnd, TICK_MS)
    }

    fun cancel() = clear()

    /**
     * PlayerManager: the player moved on to another song by itself (auto-advance / repeat) —
     * the end-of-song watch missed it, so pause now rather than let the next one play.
     */
    fun onTrackTransitioned() {
        if (!_afterCurrentTrack.value) return
        PlayerManager.playerOrNull()?.pause()
        clear()
    }

    private fun clear() {
        handler.removeCallbacks(fire)
        handler.removeCallbacks(watchEnd)
        // Back to the volume the user's playback had before the fade (normally full).
        PlayerManager.playerOrNull()?.volume = 1f
        _endsAtMs.value = null
        _afterCurrentTrack.value = false
        _chosenMinutes.value = null
    }

    /** "12:34" / "1:05:00" for the time left; empty when nothing is left. */
    fun formatRemaining(remainingMs: Long): String {
        val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    /** Minutes choice → "5 minutes", "1 hour 30 minutes" (for the dialog). */
    fun minutesLabel(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m minutes"
            m == 0 -> if (h == 1) "1 hour" else "$h hours"
            else -> "$h h $m min"
        }
    }
}
