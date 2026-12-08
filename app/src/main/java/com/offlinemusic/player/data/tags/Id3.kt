package com.offlinemusic.player.data.tags

import java.io.ByteArrayOutputStream

/**
 * Minimal ID3v2 reader / writer (versions 2.2, 2.3, 2.4) — exactly enough to change the
 * title, artist and album of an MP3 while leaving every other frame (artwork, genre, track
 * number, lyrics…) byte-for-byte as it was. Also updates a trailing ID3v1 tag when present.
 *
 * Pure JVM (no Android types) so it is unit-tested directly; see `Id3Test`.
 * Written against the ID3v2.4 spec (id3.org): 10-byte header, synchsafe sizes in 2.4 and in
 * every header, plain sizes in 2.3, tag-level unsynchronisation in 2.2/2.3.
 */
object Id3 {

    /** Anything bigger is not a tag we want to hold in memory. */
    const val MAX_TAG_BYTES: Int = 32 * 1024 * 1024

    /** One frame, kept as the raw bytes found in the file (`data` excludes the frame header). */
    class Frame(val id: String, val flags: Int, val data: ByteArray)

    /** A parsed tag: major version (2, 3 or 4) plus its frames, in file order. */
    class Tag(val major: Int, val frames: List<Frame>) {
        val titleId: String get() = if (major == 2) "TT2" else "TIT2"
        val artistId: String get() = if (major == 2) "TP1" else "TPE1"
        val albumId: String get() = if (major == 2) "TAL" else "TALB"
        /** Comments: "COM" in v2.2 (3-letter ids), "COMM" from v2.3 on. */
        val commentId: String get() = if (major == 2) "COM" else "COMM"
    }

    /** A fresh v2.4 tag — what a file without any ID3v2 tag gets. */
    fun empty(): Tag = Tag(4, emptyList())

    /** Whether [h] (at least 10 bytes) starts an ID3v2 tag. */
    fun isTag(h: ByteArray): Boolean =
        h.size >= 10 && h[0] == 'I'.code.toByte() && h[1] == 'D'.code.toByte() && h[2] == '3'.code.toByte() && h[3] in 2..4

    /** Major version byte of a valid header (2, 3 or 4). */
    fun majorOf(h: ByteArray): Int = h[3].toInt()

    /** Tag flags byte of a valid header (bit 7 = unsynchronisation, bit 6 = extended header). */
    fun flagsOf(h: ByteArray): Int = h[5].toInt() and 0xFF

    fun synchsafe(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or (b[off + 3].toInt() and 0x7F)

    fun synchsafeBytes(n: Int): ByteArray = byteArrayOf(
        ((n shr 21) and 0x7F).toByte(), ((n shr 14) and 0x7F).toByte(), ((n shr 7) and 0x7F).toByte(), (n and 0x7F).toByte()
    )

    private fun plainInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or (b[off + 3].toInt() and 0xFF)

    /** Whole-tag length (header + body) of a valid header; 0 for no tag. */
    fun tagLength(h: ByteArray): Int = if (isTag(h)) 10 + synchsafe(h, 6) else 0

    /**
     * Parses the body (everything after the 10-byte header) of a tag with the given [major]
     * version and header [flags]. Returns null for anything this writer does not fully
     * understand (compressed 2.2 tags, a frame that overruns the tag, an odd frame id): the
     * caller then leaves the file alone instead of dropping frames it could not read.
     */
    fun parse(major: Int, flags: Int, body0: ByteArray): Tag? {
        // 2.2/2.3 unsynchronisation covers the whole tag; 2.4 does it per frame (left as is).
        var body = if (major < 4 && (flags and 0x80) != 0) unsynchronise(body0) else body0
        var pos = 0
        if (major == 2 && (flags and 0x40) != 0) return null // compression — not supported
        if (major >= 3 && (flags and 0x40) != 0) {
            // Extended header: 2.4 counts itself (synchsafe), 2.3 does not (plain).
            if (body.size < 4) return null
            val ext = if (major == 4) synchsafe(body, 0) else plainInt(body, 0) + 4
            if (ext < 0 || ext > body.size) return null
            pos = ext
        }
        val idLen = if (major == 2) 3 else 4
        val headLen = if (major == 2) 6 else 10
        val frames = mutableListOf<Frame>()
        while (true) {
            if (pos >= body.size || body[pos].toInt() == 0) break // padding
            if (pos + headLen > body.size) return null
            for (i in 0 until idLen) {
                val c = body[pos + i].toInt()
                if (!((c in 'A'.code..'Z'.code) || (c in '0'.code..'9'.code))) return null
            }
            val id = String(body, pos, idLen, Charsets.ISO_8859_1)
            val size = when (major) {
                2 -> ((body[pos + 3].toInt() and 0xFF) shl 16) or ((body[pos + 4].toInt() and 0xFF) shl 8) or (body[pos + 5].toInt() and 0xFF)
                3 -> plainInt(body, pos + 4)
                else -> synchsafe(body, pos + 4)
            }
            val frameFlags = if (major == 2) 0 else (((body[pos + 8].toInt() and 0xFF) shl 8) or (body[pos + 9].toInt() and 0xFF))
            if (size <= 0 || pos + headLen + size > body.size) return null
            frames += Frame(id, frameFlags, body.copyOfRange(pos + headLen, pos + headLen + size))
            pos += headLen + size
        }
        return Tag(major, frames)
    }

    /**
     * Serialises [tag] to header + frames. When [minBodyBytes] exceeds the frames' size the
     * body is zero-padded up to it, so a tag that fits its old slot keeps the same length.
     */
    fun encode(tag: Tag, minBodyBytes: Int = 0): ByteArray {
        val out = ByteArrayOutputStream()
        for (f in tag.frames) {
            val id = f.id.toByteArray(Charsets.ISO_8859_1)
            if (tag.major == 2) {
                out.write(id, 0, 3)
                out.write((f.data.size shr 16) and 0xFF)
                out.write((f.data.size shr 8) and 0xFF)
                out.write(f.data.size and 0xFF)
            } else {
                out.write(id, 0, 4)
                val sizeBytes = if (tag.major == 3) {
                    byteArrayOf((f.data.size ushr 24).toByte(), (f.data.size ushr 16).toByte(), (f.data.size ushr 8).toByte(), f.data.size.toByte())
                } else {
                    synchsafeBytes(f.data.size)
                }
                out.write(sizeBytes, 0, 4)
                out.write((f.flags shr 8) and 0xFF)
                out.write(f.flags and 0xFF)
            }
            out.write(f.data, 0, f.data.size)
        }
        var body = out.toByteArray()
        var flags = 0
        // 2.2/2.3: unsynchronise the assembled tag if it could look like an MPEG frame sync.
        if (tag.major < 4 && needsUnsynchronisation(body)) {
            body = unsynchronise(body, undo = false)
            flags = flags or 0x80
        }
        if (body.size < minBodyBytes) body = body.copyOf(minBodyBytes)

        val header = ByteArray(10)
        header[0] = 'I'.code.toByte(); header[1] = 'D'.code.toByte(); header[2] = '3'.code.toByte()
        header[3] = tag.major.toByte(); header[4] = 0
        header[5] = flags.toByte()
        System.arraycopy(synchsafeBytes(body.size), 0, header, 6, 4)
        return header + body
    }

    /** The tag with its title / artist / album frames replaced (null = leave that frame alone). */
    fun withText(tag: Tag, title: String?, artist: String?, album: String?): Tag {
        val replace = listOfNotNull(
            title?.let { it to tag.titleId },
            artist?.let { it to tag.artistId },
            album?.let { it to tag.albumId }
        )
        if (replace.isEmpty()) return tag
        val ids = replace.map { it.second }.toSet()
        val kept = tag.frames.filter { it.id !in ids }
        return Tag(tag.major, kept + replace.map { (text, id) -> textFrame(tag, id, text) })
    }

    /** The text of the first frame with id [id], decoded by its encoding byte; null if absent. */
    fun text(tag: Tag, id: String): String? {
        val f = tag.frames.firstOrNull { it.id == id } ?: return null
        val d = f.data
        if (d.isEmpty()) return null
        return when (d[0].toInt()) {
            0 -> String(d, 1, d.size - 1, Charsets.ISO_8859_1)
            1 -> { // UTF-16 with BOM
                if (d.size < 3) return ""
                val hasBom = (d[1] == 0xFF.toByte() && d[2] == 0xFE.toByte()) || (d[1] == 0xFE.toByte() && d[2] == 0xFF.toByte())
                val bigEndian = d[1] == 0xFE.toByte() && d[2] == 0xFF.toByte()
                val start = if (hasBom) 3 else 1
                String(d, start, d.size - start, if (bigEndian) Charsets.UTF_16BE else Charsets.UTF_16LE)
            }
            2 -> if (d.size > 1) String(d, 1, d.size - 1, Charsets.UTF_16BE) else ""
            else -> if (d.size > 1) String(d, 1, d.size - 1, Charsets.UTF_8).trimEnd('\u0000') else ""
        }.trimEnd('\u0000')
    }

    /** A text frame in the tag's own version: UTF-16 with BOM for 2.2/2.3, UTF-8 for 2.4. */
    fun textFrame(tag: Tag, id: String, text: String): Frame {
        val data = if (tag.major == 4) {
            byteArrayOf(3) + text.toByteArray(Charsets.UTF_8)
        } else {
            byteArrayOf(1, 0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)
        }
        return Frame(id, 0, data)
    }

    /**
     * A "COMM" (comment) frame in the tag's own version. Downloads use it to carry the
     * Creative Commons credit: artist, licence link and the song's page — so the attribution
     * the licence asks for travels inside the file. Language "eng", empty description.
     */
    fun commentFrame(tag: Tag, text: String): Frame {
        val language = byteArrayOf('e'.code.toByte(), 'n'.code.toByte(), 'g'.code.toByte())
        return when (tag.major) {
            2, 3 -> Frame(
                tag.commentId, 0,
                byteArrayOf(1) + language + byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0, 0) +
                    byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)
            )
            else -> Frame(tag.commentId, 0, byteArrayOf(3) + language + byteArrayOf(0) + text.toByteArray(Charsets.UTF_8))
        }
    }

    /** The tag with its comment frames replaced by [comment] (null = leave comments alone). */
    fun withComment(tag: Tag, comment: String?): Tag {
        if (comment == null) return tag
        return Tag(tag.major, tag.frames.filter { it.id != tag.commentId } + commentFrame(tag, comment))
    }

    /** Text of the first COMM frame, or null when there is none / it cannot be decoded. */
    fun comment(tag: Tag): String? {
        val d = tag.frames.firstOrNull { it.id == tag.commentId }?.data ?: return null
        if (d.size < 5) return null
        fun bom(at: Int): Boolean =
            at + 1 < d.size && ((d[at] == 0xFF.toByte() && d[at + 1] == 0xFE.toByte()) || (d[at] == 0xFE.toByte() && d[at + 1] == 0xFF.toByte()))
        return when (d[0].toInt()) {
            0, 3 -> {
                // [enc][eng][description \0][text]
                val start = (4 until d.size).firstOrNull { d[it].toInt() == 0 }?.plus(1) ?: return null
                val text = String(d, start, d.size - start, if (d[0].toInt() == 3) Charsets.UTF_8 else Charsets.ISO_8859_1)
                text.trimEnd('\u0000')
            }
            1, 2 -> {
                // [enc][eng][BOM? description][00 00][BOM? text]
                var i = 4
                if (bom(i)) i += 2
                while (i + 1 < d.size && !(d[i].toInt() == 0 && d[i + 1].toInt() == 0)) i += 2
                var start = i + 2
                var bigEndian = d[0].toInt() == 2
                if (bom(start)) {
                    bigEndian = d[start] == 0xFE.toByte()
                    start += 2
                }
                if (start > d.size) return ""
                String(d, start, d.size - start, if (bigEndian) Charsets.UTF_16BE else Charsets.UTF_16LE).trimEnd('\u0000')
            }
            else -> null
        }
    }

    /** Whether [body] contains a `FF 00` sequence or ends in `FF` (an MPEG sync false positive). */
    fun needsUnsynchronisation(body: ByteArray): Boolean {
        for (i in 0 until body.size - 1) if (body[i] == 0xFF.toByte() && body[i + 1] == 0x00.toByte()) return true
        return body.isNotEmpty() && body[body.size - 1] == 0xFF.toByte()
    }

    /**
     * Unsynchronisation: inserting a zero after every `FF 00` (and after a trailing `FF`) so
     * the tag cannot be mistaken for audio; [undo] removes them again.
     */
    fun unsynchronise(bytes: ByteArray, undo: Boolean = true): ByteArray {
        val out = ByteArrayOutputStream(bytes.size + 16)
        var i = 0
        while (i < bytes.size) {
            val b = bytes[i]
            out.write(b.toInt())
            if (b == 0xFF.toByte()) {
                when {
                    undo -> if (i + 1 < bytes.size && bytes[i + 1] == 0x00.toByte()) i++ // skip the inserted zero
                    i + 1 < bytes.size && bytes[i + 1] == 0x00.toByte() -> out.write(0)
                    i + 1 == bytes.size -> out.write(0)
                }
            }
            i++
        }
        return out.toByteArray()
    }

    // ---- ID3v1 (the 128-byte "TAG" block some files still end with) ----

    fun isV1(tail: ByteArray): Boolean = tail.size == 128 && tail[0] == 'T'.code.toByte() && tail[1] == 'A'.code.toByte() && tail[2] == 'G'.code.toByte()

    /** v1 fields are 30 Latin-1 bytes, zero padded; unmappable characters become `?`. */
    fun encodeV1(existing: ByteArray, title: String?, artist: String?, album: String?): ByteArray {
        val out = existing.copyOf(128)
        fun put(offset: Int, text: String?) {
            if (text == null) return
            val field = text.toByteArray(Charsets.ISO_8859_1).copyOf(30)
            System.arraycopy(field, 0, out, offset, 30)
        }
        put(3, title); put(33, artist); put(63, album)
        return out
    }

    fun v1Text(tail: ByteArray, offset: Int): String {
        val end = (offset until offset + 30).firstOrNull { tail[it].toInt() == 0 } ?: offset + 30
        return String(tail, offset, end - offset, Charsets.ISO_8859_1).trim()
    }
}
