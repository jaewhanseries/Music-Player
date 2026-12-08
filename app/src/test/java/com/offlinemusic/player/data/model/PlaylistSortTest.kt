package com.offlinemusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** Playlist "Title" order: the same key the Library tab uses, checked on plain pairs. */
class PlaylistSortTest {

    private data class Song(val title: String, val artist: String)

    private fun sorted(vararg songs: Song) =
        songs.toList().sortedWith(PlaylistSort.byTitle({ it.title }, { it.artist }))

    @Test
    fun `matchKey ignores punctuation on both sides and extra spaces`() {
        assertEquals("till i collapse", PlaylistSort.matchKey("'Till I Collapse!'"))
        assertEquals("levitating", PlaylistSort.matchKey("\"Levitating\""))
        assertEquals("sunflower post malone", PlaylistSort.matchKey("Sunflower   Post  Malone"))
        assertEquals(PlaylistSort.titleKey("Plain Title"), PlaylistSort.matchKey("Plain Title"))
    }

    @Test
    fun `titleKey is lower-case and ignores leading quotes and brackets`() {
        assertEquals("till i collapse", PlaylistSort.titleKey("'Till I Collapse"))
        assertEquals("till i collapse", PlaylistSort.titleKey("\"Till I Collapse")) // only LEADING quotes are ignored
        assertEquals("song)", PlaylistSort.titleKey("(Song)")) // only LEADING punctuation is ignored
        assertEquals("9 to 5", PlaylistSort.titleKey("9 to 5"))
        assertEquals("été", PlaylistSort.titleKey("ÉTÉ"))
    }

    @Test
    fun `order ignores case`() {
        assertEquals(
            listOf("apple", "Banana", "cherry"),
            sorted(Song("cherry", "x"), Song("Banana", "y"), Song("apple", "z")).map { it.title }
        )
    }

    @Test
    fun `songs with the same title are ordered by artist`() {
        assertEquals(
            listOf("a", "B", "C"), // artists compared lower-cased, returned as written
            sorted(Song("Hit", "C"), Song("Hit", "a"), Song("hit", "B")).map { it.artist }
        )
    }

    @Test
    fun `leading quotes do not push a song to the top`() {
        val order = sorted(Song("'Till", "x"), Song("Till", "y"), Song("Zebra", "z")).map { it.title }
        assertEquals(listOf("'Till", "Till", "Zebra"), order) // ties keep their input order
    }

    @Test
    fun `the comparator does not depend on the device locale`() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR")) // Turkish lower-cases "I" to "ı"
            assertEquals("i", PlaylistSort.titleKey("I")) // ROOT rules: "i"
            assertEquals("istanbul", PlaylistSort.titleKey("ISTANBUL"))
            assertEquals(
                listOf("I", "İ"),
                listOf(Song("İ", "a"), Song("I", "b")).sortedWith(PlaylistSort.byTitle({ it.title }, { it.artist })).map { it.title }
            )
        } finally {
            Locale.setDefault(saved)
        }
    }

    // ---- Artist order: the same idea, keyed on the artist -------------------------------

    private fun sortedByArtist(vararg songs: Song) =
        songs.toList().sortedWith(PlaylistSort.byArtist({ it.artist }, { it.title }))

    @Test
    fun `artist order puts the artists A to Z and their songs A to Z`() {
        assertEquals(
            listOf("Mango", "Apple", "Zebra"),
            sortedByArtist(Song("Zebra", "B"), Song("Apple", "B"), Song("Mango", "A")).map { it.title }
        )
    }

    @Test
    fun `artist order ignores case and leading punctuation in the artist name`() {
        // "the beatles" and "The Beatles" are the same key, so the title decides.
        assertEquals(
            listOf("x", "y"),
            sortedByArtist(Song("y", "The Beatles"), Song("x", "the beatles")).map { it.title }
        )
        assertEquals(
            listOf("first", "second"),
            sortedByArtist(Song("second", "'Til Tuesday"), Song("first", "Til Tuesday")).map { it.title }
        )
    }

    @Test
    fun `title and artist are automatic orders, custom order is not`() {
        assertTrue(PlaylistSort.TITLE.isAutomatic)
        assertTrue(PlaylistSort.ARTIST.isAutomatic)
        assertFalse(PlaylistSort.CUSTOM.isAutomatic)
        assertNotNull(PlaylistSort.TITLE.automaticOrder())
        assertNotNull(PlaylistSort.ARTIST.automaticOrder())
        assertNull(PlaylistSort.CUSTOM.automaticOrder())
        assertEquals("ARTIST", PlaylistSort.ARTIST.stored)
        assertEquals(PlaylistSort.ARTIST, PlaylistSort.from("ARTIST"))
    }

    @Test
    fun `every stored value maps back to its sort`() {
        PlaylistSort.entries.forEach { assertEquals(it, PlaylistSort.from(it.stored)) }
        assertEquals(PlaylistSort.TITLE, PlaylistSort.from(null))
        assertEquals(PlaylistSort.TITLE, PlaylistSort.from("nonsense"))
    }
}
