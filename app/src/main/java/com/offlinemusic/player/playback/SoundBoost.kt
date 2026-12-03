package com.offlinemusic.player.playback

import android.content.Context
import android.media.audiofx.AudioEffect
import android.media.audiofx.LoudnessEnhancer
import android.util.Log
import androidx.media3.common.C
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * "Sound boost (2×)": Android's LoudnessEnhancer attached to the player's audio session.
 *
 * ExoPlayer's own volume is capped at 100 %, so extra loudness comes from this system effect:
 * +6 dB (600 mB — 100 mB is 1 dB) is twice the signal, and the effect compresses whatever
 * would leave the sample range, so already-loud songs don't crackle. The audio session only
 * exists once a track is prepared, which is why [PlayerManager] forwards the player's
 * `onAudioSessionIdChanged` here instead of attaching at construction time.
 */
// C.AUDIO_SESSION_ID_UNSET is marked @UnstableApi by Media3 (lint's UnsafeOptInUsageError).
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
object SoundBoost {
    private const val TAG = "SoundBoost"
    private const val PREFS = "sound_boost"
    private const val KEY_ENABLED = "enabled"
    private const val GAIN_MB = 600

    private var appContext: Context? = null
    private var enhancer: LoudnessEnhancer? = null
    private var sessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled

    fun init(context: Context) {
        appContext = context.applicationContext
        _enabled.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)
    }

    /** False on the few ROMs without the loudness effect — the toggle then says so. */
    fun isSupported(): Boolean = try {
        AudioEffect.queryEffects()?.any { it.type == AudioEffect.EFFECT_TYPE_LOUDNESS_ENHANCER } == true
    } catch (e: Throwable) {
        false
    }

    fun setEnabled(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, on).apply()
        _enabled.value = on
        apply()
    }

    /** The player's audio session is known (or changed) — (re)attach the effect. */
    fun onAudioSessionChanged(audioSessionId: Int) {
        sessionId = audioSessionId
        detach()
        apply()
    }

    /** The player was released; its audio session no longer exists. */
    fun onPlayerReleased() {
        sessionId = C.AUDIO_SESSION_ID_UNSET
        detach()
    }

    private fun detach() {
        enhancer?.let { runCatching { it.release() } }
        enhancer = null
    }

    private fun apply() {
        val id = sessionId
        if (id == C.AUDIO_SESSION_ID_UNSET) return
        if (!_enabled.value) {
            detach()
            return
        }
        if (enhancer != null) return
        val effect = try {
            LoudnessEnhancer(id)
        } catch (e: Throwable) {
            Log.w(TAG, "LoudnessEnhancer is not available on this device", e)
            return
        }
        enhancer = effect
        try {
            effect.setTargetGain(GAIN_MB)
            effect.setEnabled(true)
        } catch (e: Throwable) {
            Log.w(TAG, "could not enable the sound boost", e)
            detach()
        }
    }
}
