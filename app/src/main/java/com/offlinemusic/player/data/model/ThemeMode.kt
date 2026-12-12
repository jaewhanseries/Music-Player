package com.offlinemusic.player.data.model

/**
 * The user's appearance choice (Settings → Theme). [SYSTEM] follows the phone's dark mode;
 * [DARK] is the app's classic look; [LIGHT] the near-white palette. Stored as [stored].
 */
enum class ThemeMode(val stored: String, val label: String) {
    SYSTEM("SYSTEM", "Follow system"),
    DARK("DARK", "Velvet Aurora"),
    LIGHT("LIGHT", "Ceramic Mist"),
    PRISM("PRISM", "Prism Glass");

    /** Whether the dark canvas applies, given whether the system is in dark mode. */
    fun isDark(systemInDarkMode: Boolean): Boolean = when (this) {
        SYSTEM -> systemInDarkMode
        DARK, PRISM -> true
        LIGHT -> false
    }

    companion object {
        fun from(stored: String?): ThemeMode = entries.firstOrNull { it.stored == stored } ?: SYSTEM
    }
}
