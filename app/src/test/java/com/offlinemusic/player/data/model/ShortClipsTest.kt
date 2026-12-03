package com.offlinemusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Settings → Library → Hide short clips: the 60 s cut-off, checked on plain pairs. */
class ShortClipsTest {

    private data class Song(val title: String, val durationMs: Long)
    private val songs = listOf(
        Song("Ringtone", 28_000L),
        Song("Blinding Lights", 200_000L),
        Song("Voice memo", 59_999L),
        Song("Exactly a minute", 60_000L)
    )

    @Test
    fun `songs under 60 seconds are hidden, exactly 60 seconds stays`() {
        val visible = withoutShortClips(songs, SHORT_CLIP_MS) { it.durationMs }
        assertEquals(listOf("Blinding Lights", "Exactly a minute"), visible.map { it.title })
        assertEquals(2, shortClipCount(songs, SHORT_CLIP_MS) { it.durationMs })
    }

    @Test
    fun `threshold 0 returns the same list untouched`() {
        assertSame(songs, withoutShortClips(songs, 0L) { it.durationMs })
        assertEquals(0, shortClipCount(songs, 0L) { it.durationMs })
    }
}
