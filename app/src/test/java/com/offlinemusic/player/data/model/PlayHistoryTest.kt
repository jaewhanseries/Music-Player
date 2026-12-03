package com.offlinemusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Home's Recently played / Most played: what a play does to the history. */
class PlayHistoryTest {

    private data class Song(val id: Long, val title: String)
    private val songs = listOf(Song(1, "a"), Song(2, "b"), Song(3, "c"), Song(4, "gone from library"))

    private fun history(): PlayHistory = PlayHistory.EMPTY
        .recorded(1, 1_000L)
        .recorded(2, 2_000L)
        .recorded(1, 3_000L)
        .recorded(3, 4_000L)
        .recorded(1, 5_000L)

    @Test
    fun `counts and last-played accumulate per song`() {
        val h = history()
        assertEquals(PlayCount(3, 5_000L), h.entries[1])
        assertEquals(PlayCount(1, 4_000L), h.entries[3])
        assertEquals(3, h.entries.size)
    }

    @Test
    fun `recently played is newest first, most played is by count then recency`() {
        val h = history()
        assertEquals(listOf("a", "c", "b"), h.recentlyPlayed(songs, { it.id }).map { it.title })
        assertEquals(listOf("a", "c", "b"), h.mostPlayed(songs, { it.id }).map { it.title })
        // Only the first two, and only songs still in the library.
        assertEquals(listOf("a", "c"), h.recentlyPlayed(songs, { it.id }, limit = 2).map { it.title })
        assertEquals(3, h.mostPlayed(songs, { it.id }, limit = 10).size)
    }

    @Test
    fun `encode then decode returns the same history and rejects other input`() {
        assertEquals(history(), PlayHistory.decode(history().encode()))
        assertNull(PlayHistory.decode(null))
        assertNull(PlayHistory.decode(""))
        assertNull(PlayHistory.decode("not json"))
        assertNull(PlayHistory.decode("""{"v":2,"e":{}}"""))
        // Rows without a numeric id or a positive count are skipped rather than failing everything.
        val partial = PlayHistory.decode("""{"v":1,"e":{"7":[2,9],"x":[1,1],"8":[0,5]}}""")!!
        assertEquals(mapOf(7L to PlayCount(2, 9L)), partial.entries)
    }

    @Test
    fun `the history is capped, dropping the songs played longest ago`() {
        var h = PlayHistory.EMPTY
        for (id in 1..(PlayHistory.MAX_ENTRIES + 10)) h = h.recorded(id.toLong(), id.toLong())
        assertEquals(PlayHistory.MAX_ENTRIES, h.entries.size)
        assertTrue(h.entries.containsKey((PlayHistory.MAX_ENTRIES + 10).toLong()))
        assertTrue(!h.entries.containsKey(1L))
    }
}
