package com.offlinemusic.player.data.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The COMM frame that carries the Creative Commons credit inside downloaded songs. */
class Id3CommentTest {

    @Test
    fun `a comment round-trips through every tag version`() {
        val credit = "Downloaded from Jamendo · Lone · Licence: https://creativecommons.org/licenses/by-nc-sa/3.0/ · https://www.jamendo.com/track/9"
        for (major in 2..4) {
            val tag = Id3.withComment(Id3.Tag(major, emptyList()), credit)
            assertEquals(major, tag.major)
            val bytes = Id3.encode(tag)
            val back = Id3.parse(Id3.majorOf(bytes), Id3.flagsOf(bytes), bytes.copyOfRange(10, Id3.tagLength(bytes)))!!
            assertEquals(major, back.major)
            assertEquals(credit, Id3.comment(back))
        }
    }

    @Test
    fun `comment frames are replaced, other frames stay`() {
        val base = Id3.withText(Id3.empty(), "Title", "Artist", "Album")
        val old = Id3.withComment(base, "old note")
        val edited = Id3.withComment(old, "new note")
        assertEquals(1, edited.frames.count { it.id == edited.commentId })
        assertEquals("COMM", edited.commentId)
        assertEquals("new note", Id3.comment(edited))
        assertEquals("Title", Id3.text(edited, "TIT2"))
        assertEquals("Artist", Id3.text(edited, "TPE1"))
        assertEquals("Album", Id3.text(edited, "TALB"))
        assertEquals(4, edited.frames.size)
    }

    @Test
    fun `null comment leaves the tag untouched`() {
        val base = Id3.withText(Id3.empty(), "Title", null, null)
        assertTrue(Id3.withComment(base, null) === base)
        assertNull(Id3.comment(base))
    }

    @Test
    fun `a comment written by another program is read too`() {
        // v2.2 calls the frame "COM"; a 3-letter tag must find its comment under that name.
        val v22 = Id3.withComment(Id3.Tag(2, emptyList()), "credit")
        assertEquals("COM", v22.frames.single().id)
        assertEquals("credit", Id3.comment(v22))
        // [encoding 0][eng][description 'x'][00][latin1 text]
        val foreign = Id3.Frame("COMM", 0, byteArrayOf(0, 'e'.code.toByte(), 'n'.code.toByte(), 'g'.code.toByte(), 'x'.code.toByte(), 0) + "hello".toByteArray(Charsets.ISO_8859_1))
        assertEquals("hello", Id3.comment(Id3.Tag(3, listOf(foreign))))
        // [encoding 1][eng][BOM+description][00 00][BOM+utf16le text]
        val body = byteArrayOf(1, 'e'.code.toByte(), 'n'.code.toByte(), 'g'.code.toByte()) +
            byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "d".toByteArray(Charsets.UTF_16LE) + byteArrayOf(0, 0) +
            byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "wörld".toByteArray(Charsets.UTF_16LE)
        assertEquals("wörld", Id3.comment(Id3.Tag(3, listOf(Id3.Frame("COMM", 0, body)))))
    }
}
