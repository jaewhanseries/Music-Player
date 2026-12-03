package com.offlinemusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** Folder grouping: what the Library → Folders tab lists, checked on plain path strings. */
class FolderTest {

    private data class Song(val title: String, val path: String)

    private fun folders(vararg songs: Song): List<Pair<String, List<String>>> =
        groupByFolder(songs.toList()) { it.path }.map { (path, songs) -> path to songs.map { it.title } }

    @Test
    fun `songs land in their folder, folders sort A to Z regardless of case`() {
        val grouped = folders(
            Song("a", "/storage/emulated/0/Music/rock"),
            Song("b", "/storage/emulated/0/Music/Jazz"),
            Song("c", "/storage/emulated/0/Music/rock"),
            Song("d", "/storage/emulated/0/Music/Acoustic")
        )
        assertEquals(
            listOf(
                "/storage/emulated/0/Music/Acoustic" to listOf("d"),
                "/storage/emulated/0/Music/Jazz" to listOf("b"),
                "/storage/emulated/0/Music/rock" to listOf("a", "c")
            ),
            grouped
        )
    }

    @Test
    fun `songs without a path go last under one Unknown folder`() {
        val grouped = folders(Song("x", ""), Song("y", "/storage/emulated/0/Music/z"), Song("w", ""))
        assertEquals(
            listOf("/storage/emulated/0/Music/z" to listOf("y"), "" to listOf("x", "w")),
            grouped
        )
        assertEquals(Folder.UNKNOWN_NAME, folderName(""))
    }

    @Test
    fun `leaf folders with the same name stay separate and keep their own songs`() {
        val grouped = folders(Song("a", "/storage/emulated/0/Rock/Best of"), Song("b", "/storage/emulated/0/Pop/Best of"))
        assertEquals(2, grouped.size)
        assertEquals(listOf("a"), grouped[0].second)
        assertEquals(listOf("b"), grouped[1].second)
    }

    @Test
    fun `folderName is the last path segment and names the storage root`() {
        assertEquals("After Hours", folderName("/storage/emulated/0/Music/The Weeknd/After Hours"))
        assertEquals("After Hours", folderName("/storage/emulated/0/Music/The Weeknd/After Hours/"))
        assertEquals("Internal storage", folderName("/storage/emulated/0"))
        assertEquals("1234-5678", folderName("/storage/1234-5678"))
        assertEquals("Music", folderName("Music"))
    }

    @Test
    fun `displayPath drops the storage prefix and is empty for the root`() {
        assertEquals("Music/The Weeknd/After Hours", displayPath("/storage/emulated/0/Music/The Weeknd/After Hours"))
        assertEquals("Music/Rock", displayPath("/storage/1234-5678/Music/Rock"))
        assertEquals("Music", displayPath("/sdcard/Music"))
        assertEquals("", displayPath("/storage/emulated/0"))
        assertEquals("", displayPath(""))
        assertEquals("/data/local/tmp", displayPath("/data/local/tmp"))
    }
}
