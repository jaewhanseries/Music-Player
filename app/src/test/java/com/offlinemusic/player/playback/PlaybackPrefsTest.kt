package com.offlinemusic.player.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/** Settings → Playback labels for speed and crossfade length. */
class PlaybackPrefsTest {

    @Test
    fun `speed labels drop trailing zeros and say Normal at 1x`() {
        assertEquals("Normal", PlaybackPrefs.speedLabel(1f))
        assertEquals("1.25× speed", PlaybackPrefs.speedLabel(1.25f))
        assertEquals("1.5× speed", PlaybackPrefs.speedLabel(1.5f))
        assertEquals("2× speed", PlaybackPrefs.speedLabel(2f))
        assertEquals("0.75× speed", PlaybackPrefs.speedLabel(0.75f))
        assertEquals("0.5", PlaybackPrefs.formatSpeed(0.5f))
        assertEquals("1.25", PlaybackPrefs.formatSpeed(1.25f))
        assertEquals("2", PlaybackPrefs.formatSpeed(2f))
    }

    @Test
    fun `crossfade labels`() {
        assertEquals("Off", PlaybackPrefs.crossfadeLabel(0))
        assertEquals("3 seconds", PlaybackPrefs.crossfadeLabel(3_000))
        assertEquals("10 seconds", PlaybackPrefs.crossfadeLabel(10_000))
        assertEquals(listOf(0, 3_000, 5_000, 10_000), PlaybackPrefs.CROSSFADE_CHOICES_MS)
        assertEquals(listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f), PlaybackPrefs.SPEEDS)
    }
}
