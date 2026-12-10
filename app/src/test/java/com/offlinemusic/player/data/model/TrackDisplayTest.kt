package com.offlinemusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Display clean-up: "<unknown>" artists, file extensions and ripped-video suffixes.
 *
 * Deliberately tests only the pure string helpers (the [Track] extension properties are
 * one-line delegations to them) — constructing a [Track] needs an android.net.Uri, which
 * plain JVM unit tests can't create.
 */
class TrackDisplayTest {

    @Test
    fun `unknown artist placeholders become Unknown Artist`() {
        assertEquals("Unknown Artist", displayArtist("<unknown>"))
        assertEquals("Unknown Artist", displayArtist("<UNKNOWN>"))
        assertEquals("Unknown Artist", displayArtist(""))
        assertEquals("Unknown Artist", displayArtist("   "))
        assertEquals("Unknown Artist", displayArtist("unknown"))
        assertEquals("The Beatles", displayArtist("  The Beatles  "))
        assertTrue(isUnknownArtist("<unknown>"))
        assertTrue(isUnknownArtist(""))
        assertFalse(isUnknownArtist("The Beatles"))
    }

    @Test
    fun `unknown album placeholders become Unknown Album`() {
        assertEquals("Unknown Album", displayAlbum("<unknown>"))
        assertEquals("Unknown Album", displayAlbum(""))
        assertEquals("Abbey Road", displayAlbum("Abbey Road"))
    }

    @Test
    fun `file extensions are stripped from titles`() {
        assertEquals("Song", displayTitle("Song.mp3"))
        assertEquals("Song", displayTitle("Song.FLAC"))
        assertEquals("Song", displayTitle("Song.m4a"))
        assertEquals("My Song", displayTitle("My Song.mp3"))
    }

    @Test
    fun `ripped-video suffixes are stripped but live and remastered are kept`() {
        assertEquals("Song", displayTitle("Song (Music Video)"))
        assertEquals("Song", displayTitle("Song (Official Video)"))
        assertEquals("Song", displayTitle("Song [Lyrics]"))
        assertEquals("Song", displayTitle("Song (HD)"))
        assertEquals("Song", displayTitle("Song (Official Audio)"))
        assertEquals("Song (Live)", displayTitle("Song (Live)"))
        assertEquals("Song (Remastered 2011)", displayTitle("Song (Remastered 2011)"))
    }

    @Test
    fun `blank titles fall back instead of rendering empty`() {
        assertEquals("Unknown Title", displayTitle(""))
        assertEquals("Unknown Title", displayTitle("   "))
        assertEquals("Unknown Title", displayTitle(".mp3"))
        assertEquals("Song", displayTitle("Song (Music Video)"))
    }

    @Test
    fun `lyric match finds the first containing line`() {
        val lines = listOf("first line", "singing in the rain", "last line")
        assertEquals("singing in the rain", findLyricMatch(lines, "RAIN"))
        assertEquals("first line", findLyricMatch(lines, "first"))
        assertNull(findLyricMatch(lines, "not here"))
        assertNull(findLyricMatch(lines, "  "))
        assertNull(findLyricMatch(emptyList(), "rain"))
    }
}
