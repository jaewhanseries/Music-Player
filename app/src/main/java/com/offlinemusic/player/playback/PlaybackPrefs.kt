package com.offlinemusic.player.playback

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Playback settings that belong to the player rather than to the library: speed and the
 * crossfade length. Process-wide (like [SleepTimer] and [SoundBoost]), persisted in
 * SharedPreferences `playback`, exposed as flows so Settings can show the current value.
 * The pure label helpers are unit-tested ([speedLabel], [crossfadeLabel]).
 */
object PlaybackPrefs {

    /**
     * Speeds offered in Settings → Playback speed: Normal plus 1.25× / 1.5× / 1.75×; pitch is
     * preserved (Sonic time-stretch). 1.2.0 also offered 0.5× / 0.75× / 2× — a stored value
     * that is no longer offered falls back to Normal ([supportedSpeed]).
     */
    val SPEEDS: List<Float> = listOf(1f, 1.25f, 1.5f, 1.75f)

    /** The speed to use for a stored value: itself when still offered, otherwise Normal. */
    fun supportedSpeed(stored: Float): Float = stored.takeIf { it in SPEEDS } ?: 1f

    /** Crossfade lengths offered in Settings → Crossfade; 0 = off (the default). */
    val CROSSFADE_CHOICES_MS: List<Int> = listOf(0, 3_000, 5_000, 10_000)

    private const val PREFS = "playback"
    private const val KEY_SPEED = "speed"
    private const val KEY_CROSSFADE_MS = "crossfade_ms"

    private val _speed = MutableStateFlow(1f)
    val speed: StateFlow<Float> = _speed

    private val _crossfadeMs = MutableStateFlow(0)
    val crossfadeMs: StateFlow<Int> = _crossfadeMs

    /** Reads the saved values (idempotent; also run when the player is built). */
    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _speed.value = supportedSpeed(prefs.getFloat(KEY_SPEED, 1f))
        _crossfadeMs.value = prefs.getInt(KEY_CROSSFADE_MS, 0).coerceAtLeast(0)
    }

    /** Applies [speed] to the player at once and remembers it. */
    fun setSpeed(context: Context, speed: Float) {
        _speed.value = speed
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putFloat(KEY_SPEED, speed).apply()
        PlayerManager.setPlaybackSpeed(speed)
    }

    /** Remembers the crossfade length; takes effect from the next song boundary. */
    fun setCrossfade(context: Context, ms: Int) {
        _crossfadeMs.value = ms
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_CROSSFADE_MS, ms).apply()
        Crossfade.configure(context, ms)
    }

    /** "Normal" at 1×, otherwise "1.25× speed". */
    fun speedLabel(speed: Float): String =
        if (speed == 1f) "Normal" else "${formatSpeed(speed)}× speed"

    /** "1.25" — up to two decimals, no trailing zeros. */
    fun formatSpeed(speed: Float): String {
        val rounded = kotlin.math.round(speed * 100f) / 100f
        return if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
    }

    /** "Off" / "3 seconds" / "10 seconds". */
    fun crossfadeLabel(ms: Int): String = when {
        ms <= 0 -> "Off"
        else -> "${ms / 1000} seconds"
    }
}
