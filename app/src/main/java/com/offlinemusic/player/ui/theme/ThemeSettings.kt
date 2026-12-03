package com.offlinemusic.player.ui.theme

import android.content.Context
import com.offlinemusic.player.data.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The appearance setting, as an observable [ThemeMode] so the theme switches the moment the
 * user taps an option in Settings. Persisted in the `app_settings` preferences; the default
 * is [ThemeMode.SYSTEM] (dark on phones set to dark mode — the look the app always had).
 * Load once at activity start with [load] so the very first frame is already right.
 */
object ThemeSettings {
    private const val PREFS = "app_settings"
    private const val KEY_THEME = "theme"

    private val _mode = MutableStateFlow(ThemeMode.SYSTEM)
    val mode: StateFlow<ThemeMode> = _mode

    fun load(context: Context) {
        _mode.value = read(context)
    }

    fun setMode(context: Context, mode: ThemeMode) {
        _mode.value = mode
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, mode.stored)
            .apply()
    }

    private fun read(context: Context): ThemeMode =
        ThemeMode.from(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_THEME, null)
        )
}
