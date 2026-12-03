package com.offlinemusic.player.playback

import android.content.Context
import android.media.audiofx.AudioEffect
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray

/** Everything the equalizer sheet shows; levels in milliBels (100 mB = 1 dB). */
data class EqualizerState(
    /** The phone's audio framework has an Equalizer effect (nearly all do). */
    val supported: Boolean = false,
    /** A track is prepared, so the effect is attached to the player's audio session. */
    val attached: Boolean = false,
    val enabled: Boolean = false,
    /** Null means the band levels are the user's own ("Custom"). */
    val presetName: String? = null,
    val presets: List<String> = emptyList(),
    /** Centre frequencies of the bands, in hertz. */
    val bandFrequenciesHz: List<Int> = emptyList(),
    val bandLevelsMb: List<Int> = emptyList(),
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500
)

/**
 * Equalizer: Android's own `android.media.audiofx.Equalizer` attached to the player's audio
 * session — the same hook the sound boost uses, no extra library. The effect only exists
 * once a track is prepared, so the stored levels are applied on [onAudioSessionChanged].
 * Settings live in SharedPreferences `equalizer` (enabled, preset, band levels) and are
 * written by [persist] — after a slider drag ends, not on every pixel of it.
 */
object SoundEqualizer {
    private const val TAG = "SoundEqualizer"
    private const val PREFS = "equalizer"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PRESET = "preset"
    private const val KEY_BANDS = "bands"
    private const val CUSTOM = "Custom"

    private var appContext: Context? = null
    private var effect: android.media.audiofx.Equalizer? = null
    private var pendingLevels: List<Int> = emptyList()
    private var pendingPreset: String? = null
    private var pendingEnabled: Boolean = false

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        pendingEnabled = prefs.getBoolean(KEY_ENABLED, false)
        pendingPreset = prefs.getString(KEY_PRESET, null)
        pendingLevels = runCatching {
            prefs.getString(KEY_BANDS, null)?.let { raw -> JSONArray(raw).let { arr -> (0 until arr.length()).map { arr.getInt(it) } } }
        }.getOrNull().orEmpty()
        _state.value = _state.value.copy(supported = isSupported(), enabled = pendingEnabled, presetName = pendingPreset)
    }

    /** False on ROMs without the effect — the sheet then says so. */
    fun isSupported(): Boolean = try {
        AudioEffect.queryEffects()?.any { it.type == AudioEffect.EFFECT_TYPE_EQUALIZER } == true
    } catch (_: Throwable) {
        false
    }

    fun onAudioSessionChanged(audioSessionId: Int) {
        detach()
        if (audioSessionId == 0) return // C.AUDIO_SESSION_ID_UNSET: no session yet
        val built = try {
            android.media.audiofx.Equalizer(/* priority = */ 0, audioSessionId)
        } catch (e: Throwable) {
            Log.w(TAG, "Equalizer is not available on this device", e)
            return
        }
        effect = built
        try {
            val bandCount = built.numberOfBands.toInt()
            val range = built.bandLevelRange
            val frequencies = (0 until bandCount).map { built.getCenterFreq(it.toShort()) / 1000 }
            val presets = (0 until built.numberOfPresets.toInt()).map { built.getPresetName(it.toShort()) }
            val presetIndex = pendingPreset?.takeIf { it != CUSTOM }?.let { presets.indexOf(it) } ?: -1
            if (presetIndex >= 0) {
                built.usePreset(presetIndex.toShort())
            } else {
                // Our own curve: apply whatever we stored, clamped to this device's range.
                pendingLevels.forEachIndexed { band, level -> if (band < bandCount) built.setBandLevel(band.toShort(), clamp(level).toShort()) }
            }
            built.enabled = pendingEnabled
            _state.value = EqualizerState(
                supported = true,
                attached = true,
                enabled = pendingEnabled,
                presetName = pendingPreset,
                presets = presets,
                bandFrequenciesHz = frequencies,
                bandLevelsMb = (0 until bandCount).map { built.getBandLevel(it.toShort()).toInt() },
                minLevelMb = clamp(range[0].toInt()),
                maxLevelMb = clamp(range[1].toInt())
            )
        } catch (e: Throwable) {
            Log.w(TAG, "could not set up the equalizer", e)
            detach()
        }
    }

    fun onPlayerReleased() = detach()

    fun setEnabled(on: Boolean) {
        pendingEnabled = on
        runCatching { effect?.enabled = on }
        _state.value = _state.value.copy(enabled = on)
        persist()
    }

    /** Live update while a slider moves; call [persist] once the drag ends. */
    fun setBandLevel(band: Int, levelMb: Int) {
        val level = clamp(levelMb)
        if (band in pendingLevels.indices) {
            pendingLevels = pendingLevels.toMutableList().also { it[band] = level }
        }
        runCatching { effect?.setBandLevel(band.toShort(), level.toShort()) }
        val live = effect?.let { runCatching { it.getBandLevel(band.toShort()).toInt() }.getOrNull() } ?: level
        _state.value = _state.value.copy(
            presetName = CUSTOM,
            bandLevelsMb = _state.value.bandLevelsMb.toMutableList().also { if (band in it.indices) it[band] = live }
        )
        pendingPreset = CUSTOM
    }

    fun applyPreset(name: String) {
        val index = _state.value.presets.indexOf(name)
        if (index < 0) return
        pendingPreset = name
        runCatching { effect?.usePreset(index.toShort()) }
        val levels = effect?.let { e -> (0 until _state.value.bandFrequenciesHz.size).map { runCatching { e.getBandLevel(it.toShort()).toInt() }.getOrDefault(0) } }
        _state.value = _state.value.copy(
            presetName = name,
            bandLevelsMb = levels ?: _state.value.bandLevelsMb
        )
        persist()
    }

    fun persist() {
        val context = appContext ?: return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, pendingEnabled)
            .putString(KEY_PRESET, pendingPreset)
            .putString(KEY_BANDS, JSONArray(pendingLevels).toString())
            .apply()
    }

    private fun detach() {
        effect?.let { runCatching { it.release() } }
        effect = null
        if (_state.value.attached) _state.value = _state.value.copy(attached = false)
    }

    private fun clamp(levelMb: Int): Int = levelMb.coerceIn(-1500, 1500)
}
