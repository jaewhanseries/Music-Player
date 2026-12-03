package com.offlinemusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings → Theme: how the stored choice maps onto dark / light. */
class ThemeModeTest {

    @Test
    fun `stored names round-trip and anything else falls back to Follow system`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.from("SYSTEM"))
        assertEquals(ThemeMode.DARK, ThemeMode.from("DARK"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.from("LIGHT"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.from(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.from("night"))
    }

    @Test
    fun `Follow system tracks the phone, Dark and Light ignore it`() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemInDarkMode = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemInDarkMode = false))
        assertTrue(ThemeMode.DARK.isDark(systemInDarkMode = false))
        assertFalse(ThemeMode.LIGHT.isDark(systemInDarkMode = true))
    }
}
