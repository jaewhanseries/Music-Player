package com.offlinemusic.player.download

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Settings behind "Free music & downloads": the user's own Jamendo Client ID (typed on the
 * phone, kept only here — never in the repo or the APK) and whether downloads may use mobile
 * data. Process-wide, like [com.offlinemusic.player.playback.PlaybackPrefs].
 */
object DownloadPrefs {

    private const val PREFS = "download_prefs"
    private const val KEY_CLIENT_ID = "jamendo_client_id"
    private const val KEY_MOBILE_DATA = "mobile_data"

    /** Playlist every finished download is added to (created on first use). */
    const val DOWNLOADS_PLAYLIST = "Downloads"

    /** MediaStore folders, relative to the primary storage: Music/Jamendo and Music/Downloads. */
    const val JAMENDO_FOLDER = "Music/Jamendo"
    const val LINK_FOLDER = "Music/Downloads"

    private val _clientId = MutableStateFlow("")
    val clientId: StateFlow<String> = _clientId

    private val _mobileData = MutableStateFlow(false)
    val mobileData: StateFlow<Boolean> = _mobileData

    /** Idempotent; run at startup. */
    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _clientId.value = prefs.getString(KEY_CLIENT_ID, "").orEmpty().trim()
        _mobileData.value = prefs.getBoolean(KEY_MOBILE_DATA, false)
    }

    fun setClientId(context: Context, clientId: String) {
        val cleaned = clientId.trim()
        _clientId.value = cleaned
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_CLIENT_ID, cleaned).apply()
    }

    fun setMobileData(context: Context, allowed: Boolean) {
        _mobileData.value = allowed
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_MOBILE_DATA, allowed).apply()
    }

    /**
     * Saving into the shared Music folder needs MediaStore's scoped-storage way of creating
     * files (Android 10+). Older systems keep the feature hidden rather than ask for a storage
     * permission the app otherwise never needs.
     */
    fun supported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
}
