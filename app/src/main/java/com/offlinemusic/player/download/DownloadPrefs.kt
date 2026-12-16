package com.offlinemusic.player.download

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object DownloadPrefs {

    private const val PREFS = "download_prefs"
    private const val KEY_MOBILE_DATA = "mobile_data"

    /** Playlist every finished download is added to (created on first use). */
    const val DOWNLOADS_PLAYLIST = "Downloads"

    const val LINK_FOLDER = "Music/Downloads"

    private val _mobileData = MutableStateFlow(false)
    val mobileData: StateFlow<Boolean> = _mobileData

    /** Idempotent; run at startup. */
    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _mobileData.value = prefs.getBoolean(KEY_MOBILE_DATA, false)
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
