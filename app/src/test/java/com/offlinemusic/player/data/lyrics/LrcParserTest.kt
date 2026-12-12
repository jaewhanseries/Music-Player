package com.offlinemusic.player.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** LRC parsing and the title clean-up used before asking LRCLIB. */
class LrcParserTest {

    @Test
    fun `plain minute-second lines are parsed in order`() {
        val lines = parseLrc("[00:01]Hello\n[00:12]World\n")
        assertEquals(listOf(LyricLine(1_000, "Hello"), LyricLine(12_000, "World")), lines)
    }

    @Test
    fun `fraction lengths of 1, 2 and 3 digits all resolve to milliseconds`() {
        val lines = parseLrc("[00:01.5]a\n[00:02.25]b\n[00:03.125]c\n")
        assertEquals(listOf(1_500L, 2_250L, 3_125L), lines.map { it.timeMs })
    }

    @Test
    fun `lines are sorted by time whatever the file order`() {
        val lines = parseLrc("[01:00]late\n[00:10]early\n[00:30]middle\n")
        assertEquals(listOf("early", "middle", "late"), lines.map { it.text })
    }

    @Test
    fun `one text with several timestamps becomes several lines`() {
        val lines = parseLrc("[00:05][00:25] chorus \n")
        assertEquals(listOf(LyricLine(5_000, "chorus"), LyricLine(25_000, "chorus")), lines)
    }

    @Test
    fun `metadata tags and empty lines are dropped`() {
        val lines = parseLrc("[ar:Artist]\n[ti:Title]\n[00:05]\n\n[00:09]   \n[00:20]real\n")
        assertEquals(listOf(LyricLine(20_000, "real")), lines)
    }

    @Test
    fun `minutes may exceed two digits and a dot may separate the fraction`() {
        val lines = parseLrc("[100:05]a\n[00:07:5]b\n")
        assertEquals(listOf(7_500L, 6_005_000L), lines.map { it.timeMs }) // sorted by time
    }

    @Test
    fun `plain lyrics keep their non-empty trimmed lines`() {
        assertEquals(listOf("a", "b", "c"), plainLines("  a \n b\n\n\nc\n"))
    }

    @Test
    fun `lyrics title candidates retry without featured credits`() {
        assertEquals(
            listOf("Song (feat. Guest Artist)", "Song"),
            lyricTitleCandidates("Song (feat. Guest Artist)")
        )
        assertEquals(
            listOf("Song"),
            lyricTitleCandidates("01 - Song [Official Audio]")
        )
    }

    @Test
    fun `lyrics title candidates retry remix and version suffixes without losing the original`() {
        assertEquals(
            listOf("Akala Ko Nung Una (Flow G Remix)", "Akala Ko Nung Una"),
            lyricTitleCandidates("Akala Ko Nung Una (Flow G Remix)")
        )
        assertEquals(
            listOf("Song - Radio Edit", "Song"),
            lyricTitleCandidates("Song - Radio Edit")
        )
    }

    @Test
    fun `cleanTitle strips video junk and leading track numbers`() {
        assertEquals("Song", cleanTitle("Song (Official Video)"))
        assertEquals("Song", cleanTitle("Song [Lyric Video]"))
        assertEquals("Song", cleanTitle("Song (Remastered 2011)"))
        assertEquals("Song", cleanTitle("01 - Song"))
        assertEquals("Song", cleanTitle("02. Song"))
        assertEquals("Song (Live)", cleanTitle("Song (Live)")) // not in the junk list: kept
        assertTrue(cleanTitle("  Song  ").equals("Song"))
    }
}
