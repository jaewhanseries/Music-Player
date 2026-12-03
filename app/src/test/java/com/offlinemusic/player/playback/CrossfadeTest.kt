package com.offlinemusic.player.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The equal-power crossfade curve: full swap, constant sum of squares, monotonic. */
class CrossfadeTest {

    @Test
    fun `gains swap over the overlap`() {
        assertEquals(1f, Crossfade.mainGain(0f), 0.001f)
        assertEquals(0f, Crossfade.fadeGain(0f), 0.001f)
        assertEquals(0f, Crossfade.mainGain(1f), 0.001f)
        assertEquals(1f, Crossfade.fadeGain(1f), 0.001f)
    }

    @Test
    fun `equal power - no loudness dip in the middle, monotonic either side`() {
        var previousMain = 2f
        var previousFade = -1f
        var t = 0f
        while (t <= 1.0001f) {
            val main = Crossfade.mainGain(t)
            val fade = Crossfade.fadeGain(t)
            assertEquals(1f, main * main + fade * fade, 0.001f)
            assertTrue(main <= previousMain)
            assertTrue(fade >= previousFade)
            previousMain = main
            previousFade = fade
            t += 0.05f
        }
    }

    @Test
    fun `inputs outside 0 to 1 are clamped`() {
        assertEquals(1f, Crossfade.mainGain(-3f), 0.001f)
        assertEquals(0f, Crossfade.mainGain(7f), 0.001f)
        assertEquals(0f, Crossfade.fadeGain(-3f), 0.001f)
        assertEquals(1f, Crossfade.fadeGain(7f), 0.001f)
    }
}
