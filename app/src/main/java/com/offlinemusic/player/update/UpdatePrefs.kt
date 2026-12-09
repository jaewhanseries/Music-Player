package com.offlinemusic.player.update

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** "Check for updates" (on by default) and the version the user tapped "Later" on. */
object UpdatePrefs {

    private const val PREFS = "update_prefs"
    private const val KEY_CHECK = "check_for_updates"
    private const val KEY_DISMISSED = "dismissed_version"

    private val _checkEnabled = MutableStateFlow(true)
    val checkEnabled: StateFlow<Boolean> = _checkEnabled

    private val _dismissedVersion = MutableStateFlow("")
    val dismissedVersion: StateFlow<String> = _dismissedVersion

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _checkEnabled.value = prefs.getBoolean(KEY_CHECK, true)
        _dismissedVersion.value = prefs.getString(KEY_DISMISSED, "").orEmpty()
    }

    fun setCheckEnabled(context: Context, enabled: Boolean) {
        _checkEnabled.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_CHECK, enabled).apply()
    }

    /** Hide the card for this version; the next release shows it again. */
    fun dismiss(context: Context, version: String) {
        _dismissedVersion.value = version
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_DISMISSED, version).apply()
    }
}
