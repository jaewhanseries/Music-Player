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
        assertEquals("1.75× speed", PlaybackPrefs.speedLabel(1.75f))
        assertEquals("0.5", PlaybackPrefs.formatSpeed(0.5f))
        assertEquals("1.25", PlaybackPrefs.formatSpeed(1.25f))
        assertEquals("1.75", PlaybackPrefs.formatSpeed(1.75f))
        assertEquals("2", PlaybackPrefs.formatSpeed(2f))
    }

    @Test
    fun `speeds offered are Normal and 1_25x 1_5x 1_75x`() {
        assertEquals(listOf(1f, 1.25f, 1.5f, 1.75f), PlaybackPrefs.SPEEDS)
        // A speed saved by 1.2.0 that is no longer offered (0.5×, 0.75×, 2×) becomes Normal.
        assertEquals(1f, PlaybackPrefs.supportedSpeed(2f))
        assertEquals(1f, PlaybackPrefs.supportedSpeed(0.75f))
        assertEquals(1f, PlaybackPrefs.supportedSpeed(0f))
        assertEquals(1f, PlaybackPrefs.supportedSpeed(Float.NaN))
        // Offered speeds come through unchanged.
        assertEquals(1.5f, PlaybackPrefs.supportedSpeed(1.5f))
        assertEquals(1.75f, PlaybackPrefs.supportedSpeed(1.75f))
        assertEquals(1f, PlaybackPrefs.supportedSpeed(1f))
    }

    @Test
    fun `crossfade labels`() {
        assertEquals("Off", PlaybackPrefs.crossfadeLabel(0))
        assertEquals("3 seconds", PlaybackPrefs.crossfadeLabel(3_000))
        assertEquals("10 seconds", PlaybackPrefs.crossfadeLabel(10_000))
        assertEquals(listOf(0, 3_000, 5_000, 10_000), PlaybackPrefs.CROSSFADE_CHOICES_MS)
    }
}
