package com.offlinemusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** .m3u playlists in and out: the format other music apps read and write. */
class M3UTest {

    private data class Song(val id: Long, val path: String, val title: String, val artist: String, val ms: Long)

    private val library = listOf(
        Song(11, "/storage/emulated/0/Music/The Weeknd/Blinding Lights.mp3", "Blinding Lights", "The Weeknd", 200_000L),
        Song(12, "/storage/emulated/0/Download/sunflower.mp3", "Sunflower", "Post Malone", 158_000L),
        Song(13, "/storage/emulated/0/Music/Dua Lipa/Levitating.flac", "Levitating", "Dua Lipa", 203_000L)
    )

    private fun match(song: M3USong) =
        M3U.match(song, library, { it.id }, { it.path }, { it.title }, { it.artist }, { it.ms })?.id

    @Test
    fun `reads EXTINF lines, PLAYLIST sections and plain lists`() {
        val text = """
            #EXTM3U
            #PLAYLIST:Road trip
            #EXTINF:200,The Weeknd - Blinding Lights
            /storage/emulated/0/Music/The Weeknd/Blinding Lights.mp3
            #EXTINF:-1
            /storage/emulated/0/Download/sunflower.mp3

            #PLAYLIST:Chill
            #EXTINF:203,Dua Lipa - Levitating
            Music/Dua Lipa/Levitating.flac
        """.trimIndent()
        val lists = M3U.decode(text, "fallback")
        assertEquals(listOf("Road trip", "Chill"), lists.map { it.name })
        assertEquals(M3USong("/storage/emulated/0/Music/The Weeknd/Blinding Lights.mp3", "Blinding Lights", "The Weeknd", 200), lists[0].songs[0])
        assertEquals(null, lists[0].songs[1].title)
        assertEquals(null, lists[0].songs[1].durationSec)
        assertEquals("Music/Dua Lipa/Levitating.flac", lists[1].songs[0].path)

        val plain = M3U.decode("/a/b.mp3\n#EXTM3U\nc.mp3\n", "My list")
        assertEquals(listOf("My list"), plain.map { it.name })
        assertEquals(2, plain[0].songs.size)
        assertEquals("c.mp3", plain[0].songs[1].path)
    }

    @Test
    fun `encode then decode round-trips every playlist and song`() {
        val songs = listOf(
            M3USong("/music/a.mp3", "Song A", "Artist A", 100),
            M3USong("/music/b.mp3", "Song B", "Unknown Artist", null)
        )
        val text = M3U.encode(listOf("Road trip" to songs, "Favorites" to songs.take(1)))
        val back = M3U.decode(text, "x")
        assertEquals(listOf("Road trip", "Favorites"), back.map { it.name })
        assertEquals(listOf("/music/a.mp3", "/music/b.mp3"), back[0].songs.map { it.path })
        assertEquals("Artist A - Song A", back[0].songs[0].artist + " - " + back[0].songs[0].title)
        assertEquals(100, back[0].songs[0].durationSec)
        assertEquals("Artist A", back[1].songs[0].artist)
        assertNull(back[0].songs[1].artist) // "Unknown Artist" is not written
        assertEquals("Song B", back[0].songs[1].title)
        assertTrue(text.startsWith("#EXTM3U\n#PLAYLIST:Road trip\n"))
        assertNull(back[0].songs[1].durationSec) // unknown length written as -1
    }

    @Test
    fun `matching prefers the exact path, then file name with length, then tags`() {
        assertEquals(11L, match(M3USong("/storage/emulated/0/Music/The Weeknd/Blinding Lights.mp3")))
        assertEquals(11L, match(M3USong("/sdcard/Music/The Weeknd/Blinding Lights.mp3")))           // alias of the same storage
        assertEquals(11L, match(M3USong("C:\\Music\\The Weeknd\\Blinding Lights.mp3")))             // back-slashes, no storage root → by file name
        assertEquals(12L, match(M3USong("/storage/emulated/0/Download/sunflower.mp3", durationSec = 158)))
        assertEquals(13L, match(M3USong("../Nowhere/track01.flac", "Levitating", "Dua Lipa", 203)))   // wrong file, right tags + length
        assertEquals(12L, match(M3USong("/x/y/sunflower.mp3")))
        assertNull(match(M3USong("/x/y/unknown.mp3", "Nothing", "Nobody", 10)))
        assertEquals(12L, match(M3USong("content://media/external/audio/media/12")))                 // a MediaStore URI names the song outright
    }

    @Test
    fun `paths normalise across storage aliases and dot segments`() {
        assertEquals("music/a.mp3", M3U.normalizePath("/storage/emulated/0/Music/A.mp3"))
        assertEquals("music/a.mp3", M3U.normalizePath("/sdcard/music/./b/../a.mp3"))
        assertEquals("music/a.mp3", M3U.normalizePath("C:\\Music\\a.mp3"))
        assertEquals("/", M3U.normalizePath("/storage/emulated/0"))
        assertEquals("music/a.mp3", M3U.normalizePath("/storage/emulated/0/Music/A.mp3/"))
        // Keeps the file's own casing: this is also the title used when an entry has none.
        assertEquals("A.mp3", M3U.fileNameOf("C:\\Music\\Sub\\A.mp3/"))
    }
}
