package com.offlinemusic.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Duplicate finder: what counts as a copy, and which copy is the one to keep. */
class DuplicatesTest {

    private data class File(val name: String, val title: String, val artist: String, val ms: Long, val bytes: Long)

    private val files = listOf(
        File("a1.mp3", "Blinding Lights", "The Weeknd", 200_000L, 4_800_000L),
        File("a2.mp3", "blinding lights", "the weeknd", 200_900L, 6_400_000L),   // copy, slightly longer read
        File("a3.mp3", "Blinding Lights", "The Weeknd", 215_000L, 5_000_000L),   // radio edit: different length
        File("b1.mp3", "Sunflower", "Post Malone", 158_000L, 3_500_000L),
        File("c1.mp3", "Sunflower", "Coco", 158_000L, 3_500_000L),               // same title, other artist
        File("d1.mp3", "Levitating", "Dua Lipa", 203_000L, 4_000_000L),
        File("d2.mp3", "\"Levitating\"", "Dua Lipa", 203_500L, 2_000_000L)       // leading quote ignored
    )

    private fun groups() = findDuplicates(files, { it.title }, { it.artist }, { it.ms }, { it.bytes })

    @Test
    fun `same title, artist and length within the tolerance are copies`() {
        val groups = groups()
        // A group is named after its biggest copy, so the header shows that file's own spelling.
        assertEquals(listOf("blinding lights", "Levitating"), groups.map { it.title })
        assertEquals(listOf("a2.mp3", "a1.mp3"), groups[0].copies.map { it.name }) // largest first
        assertEquals(listOf("d1.mp3", "d2.mp3"), groups[1].copies.map { it.name })
    }

    @Test
    fun `different artist or a length outside the tolerance is not a duplicate`() {
        val names = groups().flatMap { it.copies.map { it.name } }
        assertTrue(!names.contains("a3.mp3"))
        assertTrue(!names.contains("b1.mp3"))
        assertTrue(!names.contains("c1.mp3"))
        assertEquals(4, names.size)
    }

    @Test
    fun `nothing to find in a clean library`() {
        assertEquals(0, findDuplicates(files.take(1), { it.title }, { it.artist }, { it.ms }, { it.bytes }).size)
        assertEquals(0, findDuplicates(emptyList<File>(), { it.title }, { it.artist }, { it.ms }, { it.bytes }).size)
    }

    @Test
    fun `bitrate from size and length`() {
        assertEquals(192, bitrateKbps(4_800_000L, 200_000L))
        assertEquals(0, bitrateKbps(4_800_000L, 0L))
    }
}
