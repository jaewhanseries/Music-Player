package com.offlinemusic.player.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Song info corrected in the app is layered over the file's tags; null / blank fields keep the tag. */
class TrackOverrideTest {

    private data class Song(val id: Long, val title: String, val artist: String, val album: String)

    private fun apply(songs: List<Song>, edits: List<TrackOverrideEntity>) =
        applyOverrides(songs, edits, { it.id }, { it.title }, { it.artist }, { it.album }) { s, title, artist, album ->
            s.copy(title = title, artist = artist, album = album)
        }

    @Test
    fun `edits replace only the fields that were filled in`() {
        val songs = listOf(Song(1, "Track01", "<unknown>", "<unknown>"), Song(2, "Fine", "A", "B"))
        val edited = apply(
            songs,
            listOf(
                TrackOverrideEntity(1, title = "Blinding Lights", artist = "The Weeknd", album = null),
                TrackOverrideEntity(2, title = " ", artist = null, album = null)
            )
        )
        assertEquals(Song(1, "Blinding Lights", "The Weeknd", "<unknown>"), edited[0]) // null album → the file's tag
        assertEquals(Song(2, "Fine", "A", "B"), edited[1])                               // blank → the file's tag
    }

    @Test
    fun `no edits means the very same list`() {
        val songs = listOf(Song(1, "A", "x", "y"))
        assertSame(songs, apply(songs, emptyList()))
    }
}
