package com.offlinemusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** The labels shown in song rows / song info. */
class FormatTest {

    @Test
    fun `durations`() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:00", formatDuration(-5))
        assertEquals("0:09", formatDuration(9_999))
        assertEquals("1:05", formatDuration(65_000))
        assertEquals("10:00", formatDuration(600_000))
        assertEquals("1:00:00", formatDuration(3_600_000))
        assertEquals("1:02:03", formatDuration(3_723_000))
    }

    @Test
    fun `sizes`() {
        assertEquals("Unknown size", formatSize(0))
        assertEquals("512 B", formatSize(512))
        assertEquals("4 KB", formatSize(4_096))
        assertEquals("1.5 MB", formatSize(1_572_864))
        assertEquals("2.00 GB", formatSize(2L * 1024 * 1024 * 1024))
    }
}
