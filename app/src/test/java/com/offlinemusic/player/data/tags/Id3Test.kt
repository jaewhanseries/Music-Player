package com.offlinemusic.player.data.tags

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

/** ID3v2 in and out: changing title / artist / album must leave every other frame untouched. */
class Id3Test {

    // ---- helpers that build tags the way other programs write them ----

    private fun utf16(text: String) = byteArrayOf(1, 0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)
    private fun utf8(text: String) = byteArrayOf(3) + text.toByteArray(Charsets.UTF_8)
    private fun latin1(text: String) = byteArrayOf(0) + text.toByteArray(Charsets.ISO_8859_1)

    private fun be24(n: Int) = byteArrayOf((n shr 16).toByte(), (n shr 8).toByte(), n.toByte())
    private fun be32(n: Int) = byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte())

    /** A 2.2 frame: 3-byte id, 3-byte size. */
    private fun f22(id: String, data: ByteArray) = id.toByteArray() + be24(data.size) + data

    /** A 2.3 / 2.4 frame: 4-byte id, size (plain for 2.3, synchsafe for 2.4), 2 flag bytes. */
    private fun f2x(id: String, data: ByteArray, major: Int, flags: Int = 0): ByteArray {
        val size = if (major == 3) be32(data.size) else Id3.synchsafeBytes(data.size)
        return id.toByteArray() + size + byteArrayOf((flags shr 8).toByte(), flags.toByte()) + data
    }

    /** A complete tag: 10-byte header (size = body length, synchsafe) followed by the body. */
    private fun header(major: Int, body: ByteArray, flags: Int = 0): ByteArray =
        byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), major.toByte(), 0, flags.toByte()) +
            Id3.synchsafeBytes(body.size) + body

    private fun tag23(vararg frames: ByteArray, flags: Int = 0, padding: Int = 0): ByteArray =
        header(3, frames.concat(padding), flags)

    private fun tag24(vararg frames: ByteArray, padding: Int = 0): ByteArray = header(4, frames.concat(padding))

    private fun Array<out ByteArray>.concat(padding: Int): ByteArray {
        val out = ByteArrayOutputStream()
        forEach { out.write(it) }
        out.write(ByteArray(padding))
        return out.toByteArray()
    }

    private fun body(tag: ByteArray) = tag.copyOfRange(10, tag.size)

    // ---- tests ----

    @Test
    fun synchsafe_sizes_round_trip() {
        val bytes = Id3.synchsafeBytes(0x0FFF_FFFF) // 28 bits, the most a tag size can hold
        assertArrayEquals(byteArrayOf(0x7F, 0x7F, 0x7F, 0x7F), bytes)
        assertEquals(0x0FFF_FFFF, Id3.synchsafe(bytes, 0))
        assertArrayEquals(byteArrayOf(0x00, 0x3F, 0x7F, 0x7F), Id3.synchsafeBytes(0x0F_FF_FF)) // 20 bits set
        assertEquals(0x0F_FF_FF, Id3.synchsafe(Id3.synchsafeBytes(0x0F_FF_FF), 0))
        assertEquals(257, Id3.synchsafe(Id3.synchsafeBytes(257), 0))
        // "ID3" + size only counts 7 bits per byte: 0x80 set anywhere is not a valid size.
        assertEquals(10, Id3.tagLength(header(4, ByteArray(0))))
        assertEquals(10 + 1000, Id3.tagLength(header(3, ByteArray(1000))))
    }

    @Test
    fun reads_a_v23_tag_written_by_other_software() {
        // UTF-16 text frames with BOM, Latin-1 genre, and a picture with binary data.
        val picture = byteArrayOf(0x00, 'i'.code.toByte(), 'm'.code.toByte(), 0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x00, 0x11, 0x22)
        val tag = tag23(
            f2x("TIT2", utf16("Blinding Lights"), 3),
            f2x("TPE1", utf16("The Weeknd"), 3),
            f2x("TALB", utf16("After Hours"), 3),
            f2x("TCON", latin1("Synth-pop"), 3),
            f2x("APIC", picture, 3),
            padding = 64
        )
        assertTrue(Id3.isTag(tag))
        assertEquals(3, Id3.majorOf(tag))
        assertEquals(tag.size, Id3.tagLength(tag))

        val parsed = Id3.parse(Id3.majorOf(tag), Id3.flagsOf(tag), body(tag))
        assertNotNull(parsed)
        parsed!!
        assertEquals(listOf("TIT2", "TPE1", "TALB", "TCON", "APIC"), parsed.frames.map { it.id })
        assertEquals("Blinding Lights", Id3.text(parsed, "TIT2"))
        assertEquals("The Weeknd", Id3.text(parsed, "TPE1"))
        assertEquals("After Hours", Id3.text(parsed, "TALB"))
        assertEquals("Synth-pop", Id3.text(parsed, "TCON"))
        assertArrayEquals(picture, parsed.frames.last().data)
    }

    @Test
    fun v23_edit_keeps_other_frames_and_stays_v23() {
        val picture = ByteArray(20) { (it * 7).toByte() } // no FF 00 inside → no unsynchronisation needed
        val original = tag23(f2x("TIT2", utf16("Old title"), 3), f2x("TRCK", latin1("3/12"), 3), f2x("APIC", picture, 3))
        val tag = Id3.parse(3, 0, body(original))!!

        val edited = Id3.withText(tag, title = "New title", artist = "New artist", album = null)
        val bytes = Id3.encode(edited)

        assertEquals(3, Id3.majorOf(bytes))
        assertEquals(0, Id3.flagsOf(bytes))
        val again = Id3.parse(3, 0, body(bytes))!!
        // TALB was null → not added; TIT2/TPE1 replaced, TRCK/APIC untouched and in place.
        assertEquals(listOf("TRCK", "APIC", "TIT2", "TPE1"), again.frames.map { it.id })
        assertEquals("New title", Id3.text(again, "TIT2"))
        assertEquals("New artist", Id3.text(again, "TPE1"))
        assertNull(Id3.text(again, "TALB"))
        assertEquals("3/12", Id3.text(again, "TRCK"))
        assertArrayEquals(picture, again.frames.first { it.id == "APIC" }.data)
        // Text frames are written as UTF-16 with BOM for 2.3.
        assertArrayEquals(utf16("New title"), again.frames.first { it.id == "TIT2" }.data)
    }

    @Test
    fun v23_unsynchronisation_round_trips_binary_frames() {
        // A picture containing FF 00 makes the assembled tag need unsynchronisation (2.3: whole tag).
        val picture = byteArrayOf(0xFF.toByte(), 0x00, 0x01, 0xFF.toByte(), 0x00, 0x02, 0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        val original = tag23(f2x("APIC", picture, 3), f2x("TIT2", utf16("Pic"), 3))
        val tag = Id3.parse(3, 0, body(original))!!

        val bytes = Id3.encode(Id3.withText(tag, title = "Pic 2", artist = null, album = null))
        assertEquals(0x80, Id3.flagsOf(bytes)) // flag set → readers undo it before parsing
        val again = Id3.parse(3, Id3.flagsOf(bytes), body(bytes))!!
        assertArrayEquals(picture, again.frames.first { it.id == "APIC" }.data)
        assertEquals("Pic 2", Id3.text(again, "TIT2"))
        // Every FF 00 in the stored body is followed by another 00.
        val stored = body(bytes)
        for (i in 0 until stored.size - 1) {
            if (stored[i] == 0xFF.toByte() && stored[i + 1] == 0x00.toByte()) assertEquals(0x00, stored[i + 2].toInt())
        }
    }

    @Test
    fun v24_edit_writes_utf8_and_keeps_per_frame_unsync_frames() {
        // 2.4 frame flags: 0x0200 = unsynchronisation on that frame only, so what is on disk
        // is the unsynchronised form; we keep such frames byte-for-byte and never touch the tag flag.
        val lrcOnDisk = Id3.unsynchronise(byteArrayOf(0xFF.toByte(), 0x00, 0x00, 0xFE.toByte()), undo = false)
        val original = tag24(
            f2x("TIT2", utf8("Old"), 4),
            f2x("USLT", lrcOnDisk, 4, flags = 0x0200),
            f2x("TPE1", utf8("Someone"), 4)
        )
        val tag = Id3.parse(4, 0, body(original))!!

        val bytes = Id3.encode(Id3.withText(tag, title = "Ñandú — 日本語", artist = null, album = "Album ✅"))
        assertEquals(4, Id3.majorOf(bytes))
        assertEquals(0, Id3.flagsOf(bytes)) // 2.4 never unsynchronises the whole tag here
        val again = Id3.parse(4, 0, body(bytes))!!
        assertEquals("Ñandú — 日本語", Id3.text(again, "TIT2"))
        assertEquals("Someone", Id3.text(again, "TPE1"))
        assertEquals("Album ✅", Id3.text(again, "TALB"))
        val uslt = again.frames.first { it.id == "USLT" }
        assertEquals(0x0200, uslt.flags)
        assertArrayEquals(lrcOnDisk, uslt.data)
        assertArrayEquals(utf8("Ñandú — 日本語"), again.frames.first { it.id == "TIT2" }.data)
    }

    @Test
    fun v22_tag_keeps_its_three_letter_frame_ids() {
        val original = header(2, arrayOf(f22("TT2", utf16("Old")), f22("TP1", utf16("Who")), f22("TAL", utf16("Disc")), f22("PIC", latin1("x"))).concat(0))
        val tag = Id3.parse(2, 0, body(original))!!
        assertEquals("Old", Id3.text(tag, "TT2"))

        val bytes = Id3.encode(Id3.withText(tag, title = "New", artist = "Who 2", album = "Disc 2"))
        assertEquals(2, Id3.majorOf(bytes))
        val again = Id3.parse(2, 0, body(bytes))!!
        assertEquals(listOf("PIC", "TT2", "TP1", "TAL"), again.frames.map { it.id })
        assertEquals("New", Id3.text(again, "TT2"))
        assertEquals("Who 2", Id3.text(again, "TP1"))
        assertEquals("Disc 2", Id3.text(again, "TAL"))
        assertEquals("x", Id3.text(again, "PIC"))
    }

    @Test
    fun file_without_a_tag_gets_a_fresh_v24_tag() {
        val bytes = Id3.encode(Id3.withText(Id3.empty(), "T", "A", "B"))
        assertTrue(Id3.isTag(bytes))
        assertEquals(4, Id3.majorOf(bytes))
        val tag = Id3.parse(4, 0, body(bytes))!!
        assertEquals(listOf("TIT2", "TPE1", "TALB"), tag.frames.map { it.id })
        assertEquals("T", Id3.text(tag, "TIT2"))
        assertEquals("A", Id3.text(tag, "TPE1"))
        assertEquals("B", Id3.text(tag, "TALB"))
    }

    @Test
    fun with_text_nothing_to_change_is_a_no_op() {
        val tag = Id3.parse(3, 0, body(tag23(f2x("TIT2", utf16("Keep"), 3))))!!
        assertTrue(Id3.withText(tag, null, null, null) === tag)
    }

    @Test
    fun padding_keeps_the_tag_length_and_is_ignored_on_read() {
        val frames = arrayOf(f2x("TIT2", utf16("Pad"), 3))
        val bytes = Id3.encode(Id3.parse(3, 0, body(tag23(*frames)))!!, minBodyBytes = 500)
        assertEquals(510, bytes.size)
        val tag = Id3.parse(3, 0, body(bytes))!!
        assertEquals(1, tag.frames.size)
        assertEquals("Pad", Id3.text(tag, "TIT2"))
        // A shorter minimum than the content never truncates.
        val exact = Id3.encode(tag, minBodyBytes = 1)
        assertEquals(tag23(*frames).size, exact.size)
    }

    @Test
    fun reads_the_other_text_encodings() {
        val tag = Id3.parse(4, 0, body(tag24(f2x("TIT2", latin1("Café"), 4), f2x("TPE1", byteArrayOf(2) + "Ünïcode".toByteArray(Charsets.UTF_16BE), 4), f2x("TALB", utf16("Lö"), 4))))!!
        assertEquals("Café", Id3.text(tag, "TIT2"))
        assertEquals("Ünïcode", Id3.text(tag, "TPE1"))
        assertEquals("Lö", Id3.text(tag, "TALB"))
        // Strings are null-terminated per spec (UTF-16: "00 00", UTF-8: "00"); the terminator is not text.
        val terminated = Id3.parse(4, 0, body(tag24(f2x("TIT2", utf8("Ends") + byteArrayOf(0), 4), f2x("TPE1", utf16("Who") + byteArrayOf(0, 0), 4))))!!
        assertEquals("Ends", Id3.text(terminated, "TIT2"))
        assertEquals("Who", Id3.text(terminated, "TPE1"))
    }

    @Test
    fun skips_an_extended_header() {
        // 2.3 extended header: 4-byte size (not counting itself) + 2 flag bytes + 4-byte CRC.
        val ext = be32(6) + byteArrayOf(0, 0) + be32(0x1234)
        val body = ext + f2x("TIT2", utf16("Ext"), 3)
        val tag = Id3.parse(3, 0x40, body)!!
        assertEquals(listOf("TIT2"), tag.frames.map { it.id })
        assertEquals("Ext", Id3.text(tag, "TIT2"))
        // Re-encoding drops the extended header (and its flag).
        val bytes = Id3.encode(tag)
        assertEquals(0, Id3.flagsOf(bytes))
        assertEquals("Ext", Id3.text(Id3.parse(3, 0, body(bytes))!!, "TIT2"))
    }

    @Test
    fun refuses_what_it_does_not_understand() {
        // A frame whose size overruns the tag body.
        val bad = f2x("TIT2", utf16("X"), 3)
        val overrun = header(3, bad.copyOfRange(0, bad.size - 3))
        assertNull(Id3.parse(3, 0, body(overrun)))
        // Lower-case / non-alphanumeric frame id.
        assertNull(Id3.parse(3, 0, body(tag23(f2x("tit2", utf16("X"), 3)))))
        // Compressed 2.2 tag.
        assertNull(Id3.parse(2, 0x40, body(header(2, f22("TT2", utf16("X"))))))
        // Extended header claiming more than the body holds.
        assertNull(Id3.parse(3, 0x40, be32(500)))
        // Not a tag at all.
        assertEquals(0, Id3.tagLength("MP3 ".toByteArray() + ByteArray(6)))
        assertTrue(!Id3.isTag(ByteArray(10)))
    }

    @Test
    fun id3v1_block_is_updated_in_place() {
        val v1 = ByteArray(128)
        v1[0] = 'T'.code.toByte(); v1[1] = 'A'.code.toByte(); v1[2] = 'G'.code.toByte()
        "Old".toByteArray().copyInto(v1, 3) // title at 3, artist at 33, album at 63
        "Who".toByteArray().copyInto(v1, 33)
        v1[125] = 0x0C; v1[126] = 0x63 // genre byte stays
        assertTrue(Id3.isV1(v1))
        assertEquals("Old", Id3.v1Text(v1, 3))
        assertEquals("Who", Id3.v1Text(v1, 33))
        assertEquals("", Id3.v1Text(v1, 63))

        val updated = Id3.encodeV1(v1, "A much longer title than thirty", null, "Al")
        assertEquals(128, updated.size)
        assertEquals("A much longer title than thirt", Id3.v1Text(updated, 3))
        assertEquals("Who", Id3.v1Text(updated, 33)) // artist untouched (null = leave alone)
        assertEquals("Al", Id3.v1Text(updated, 63))
        assertEquals(0x63, updated[126].toInt())
        // Unmappable characters become '?', never an exception.
        assertEquals("??", Id3.v1Text(Id3.encodeV1(v1, "日本", null, null), 3))
        assertTrue(!Id3.isV1(ByteArray(128)))
    }

    @Test
    fun unsynchronise_undo_is_exact() {
        val original = byteArrayOf(0xFF.toByte(), 0x00, 0x01, 0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        val sync = byteArrayOf(0xFF.toByte(), 0x00, 0x00, 0x01, 0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x00)
        assertTrue(Id3.needsUnsynchronisation(original))
        assertArrayEquals(sync, Id3.unsynchronise(original, undo = false))
        assertArrayEquals(original, Id3.unsynchronise(sync))
        val clean = byteArrayOf(0x01, 0x02, 0xFE.toByte())
        assertTrue(!Id3.needsUnsynchronisation(clean))
        assertArrayEquals(clean, Id3.unsynchronise(clean))
    }
}
