package com.offlinemusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Export / import of playlists: the JSON round-trips and songs are found again on another phone. */
class PlaylistBackupTest {

    private val export = listOf(
        BackupPlaylist(
            name = "Favorites", favorites = true, sort = PlaylistSort.TITLE,
            songs = listOf(BackupSong("Blinding Lights", "The Weeknd", "After Hours", 200_000L, 4_800_000L, "/storage/emulated/0/Music"))
        ),
        BackupPlaylist(
            name = "Road trip", favorites = false, sort = PlaylistSort.CUSTOM,
            songs = listOf(
                BackupSong("'Till I Collapse", "Eminem", "The Eminem Show", 297_000L, 7_100_000L, "/sdcard/Download"),
                BackupSong("Sunflower", "Post Malone", "Spider-Man", 158_000L, 3_500_000L, "/sdcard/Download")
            )
        )
    )

    @Test
    fun `encode then decode returns the same playlists`() {
        assertEquals(export, PlaylistBackup.decode(PlaylistBackup.encode(export)))
    }

    @Test
    fun `decode rejects other files`() {
        assertNull(PlaylistBackup.decode(null))
        assertNull(PlaylistBackup.decode(""))
        assertNull(PlaylistBackup.decode("not json"))
        assertNull(PlaylistBackup.decode("""{"app":"Other","v":1,"playlists":[]}"""))
        assertNull(PlaylistBackup.decode("""{"app":"Music","v":2,"playlists":[]}"""))
        assertNull(PlaylistBackup.decode("""{"app":"Music","v":1}"""))
    }

    private data class File(val id: Long, val title: String, val artist: String, val ms: Long, val bytes: Long)

    @Test
    fun `the same file wins, then tags, then title alone`() {
        val library = listOf(
            File(1, "Sunflower", "Post Malone & Swae Lee", 158_300L, 3_600_000L), // artist tag differs
            File(2, "Blinding Lights", "someone", 201_000L, 4_800_000L),          // same file size + length
            File(3, "Blinding Lights", "The Weeknd", 215_000L, 5_000_000L),       // radio edit, right tags
            File(4, "Till I Collapse", "Eminem", 297_200L, 7_100_000L)
        )
        fun find(song: BackupSong): Long? = PlaylistBackup.match(song, library, { it.title }, { it.artist }, { it.ms }, { it.bytes })?.id

        assertEquals(2L, find(export[0].songs[0]))                    // size beats tags
        assertEquals(1L, find(export[1].songs[1]))                    // tags differ → title + length
        assertEquals(4L, find(export[1].songs[0]))                    // leading quote ignored
        assertNull(find(BackupSong("Nothing here", "Nobody", "", 100_000L, 1L, "")))
    }

    @Test
    fun `file name is dated and ends in json`() {
        val name = PlaylistBackup.fileName(1_700_000_000_000L)
        assertTrue(name, Regex("Music playlists \\d{4}-\\d{2}-\\d{2}\\.json").matches(name))
    }
}
