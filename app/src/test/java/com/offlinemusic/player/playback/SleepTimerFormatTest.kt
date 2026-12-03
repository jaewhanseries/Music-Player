package com.offlinemusic.player.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure formatting of the sleep timer (the object itself touches Android's Handler). */
class SleepTimerFormatTest {

    @Test
    fun `remaining time formats as minutes and seconds, or hours when long`() {
        assertEquals("12:34", SleepTimer.formatRemaining((12 * 60 + 34) * 1000L))
        assertEquals("0:00", SleepTimer.formatRemaining(-5_000L))
        assertEquals("1:05:00", SleepTimer.formatRemaining(65 * 60 * 1000L))
    }

    @Test
    fun `minute choices read naturally`() {
        assertEquals("5 minutes", SleepTimer.minutesLabel(5))
        assertEquals("45 minutes", SleepTimer.minutesLabel(45))
        assertEquals("1 hour", SleepTimer.minutesLabel(60))
        assertEquals("1 h 30 min", SleepTimer.minutesLabel(90))
        assertEquals("2 hours", SleepTimer.minutesLabel(120))
        assertEquals(listOf(5, 10, 15, 30, 45, 60, 90), SleepTimer.DURATIONS_MINUTES)
    }
}
