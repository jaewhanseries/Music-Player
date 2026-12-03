package com.offlinemusic.player.data.model

/** One line of an .m3u file: a path plus whatever `#EXTINF` said about it. */
data class M3USong(
    val path: String,
    val title: String? = null,
    val artist: String? = null,
    val durationSec: Int? = null
)

/** One playlist inside an .m3u file (plain files hold a single, unnamed one). */
data class M3UPlaylist(val name: String?, val songs: List<M3USong>)

/**
 * .m3u / .m3u8 playlist files — the format every music app can read and write, so playlists
 * move between Music and other players in both directions.
 *
 * Reading accepts plain path lists, `#EXTINF:<seconds>,<Artist - Title>` lines, Windows
 * back-slashes, relative paths and `content://media/.../<id>` URIs; several playlists in one
 * file are marked with `#PLAYLIST:<name>` (the Windows Media Player extension). Writing uses
 * exactly those three constructs, UTF-8. Pure — unit-tested.
 */
object M3U {

    // ---- Reading -----------------------------------------------------------------------

    /** Parses [text]; songs before any `#PLAYLIST:` line belong to a playlist named [fallbackName]. */
    fun decode(text: String, fallbackName: String): List<M3UPlaylist> {
        val playlists = mutableListOf<M3UPlaylist>()
        var current: MutableList<M3USong>? = null
        var pendingTitle: String? = null
        var pendingArtist: String? = null
        var pendingDuration: Int? = null
        var sawPlaylistHeader = false

        fun ensureCurrent(): MutableList<M3USong> {
            current?.let { return it }
            return mutableListOf<M3USong>().also { songs ->
                current = songs
                playlists += M3UPlaylist(if (sawPlaylistHeader) "" else fallbackName, songs)
            }
        }

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim().trimStart('\uFEFF')
            if (line.isEmpty()) continue
            if (line.startsWith("#")) {
                when {
                    line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                        val name = line.substringAfter(":").trim()
                        val songs = mutableListOf<M3USong>()
                        playlists += M3UPlaylist(name.ifEmpty { null }, songs)
                        current = songs
                        sawPlaylistHeader = true
                    }
                    line.startsWith("#EXTINF:", ignoreCase = true) -> {
                        val body = line.substringAfter(":")
                        val durationText = body.substringBefore(",").substringBefore(" ").trim()
                        pendingDuration = durationText.toIntOrNull()?.takeIf { it >= 0 }
                        val label = body.substringAfter(",", "").trim()
                        val split = label.indexOf(" - ")
                        if (split > 0) {
                            pendingArtist = label.substring(0, split).trim().ifEmpty { null }
                            pendingTitle = label.substring(split + 3).trim().ifEmpty { null }
                        } else {
                            pendingTitle = label.ifEmpty { null }
                        }
                    }
                    // #EXTM3U, #EXTALB, #EXTGRP … carry nothing we need.
                }
                continue
            }
            ensureCurrent() += M3USong(
                path = line,
                title = pendingTitle,
                artist = pendingArtist,
                durationSec = pendingDuration
            )
            pendingTitle = null
            pendingArtist = null
            pendingDuration = null
        }
        return playlists.filter { it.songs.isNotEmpty() }
    }

    // ---- Writing -----------------------------------------------------------------------

    /** Every playlist in one file, each introduced by `#PLAYLIST:<name>`, songs as `#EXTINF` + path. */
    fun encode(playlists: List<Pair<String, List<Track>>>): String {
        val out = StringBuilder("#EXTM3U\n")
        for ((name, songs) in playlists) {
            out.append("#PLAYLIST:").append(name.replace('\n', ' ')).append('\n')
            for (track in songs) {
                val artist = track.artist.takeIf { it.isNotBlank() && it != "Unknown Artist" }
                val title = track.title.ifBlank { fileNameOf(track.dataPath) }
                val label = if (artist != null) "$artist - $title" else title
                val seconds = if (track.durationMs > 0) (track.durationMs / 1000L).toString() else "-1"
                out.append("#EXTINF:").append(seconds).append(',').append(label.replace('\n', ' ')).append('\n')
                out.append(track.dataPath.ifBlank { track.folderPath.ifBlank { title } }).append('\n')
            }
        }
        return out.toString()
    }

    /** Suggested file name for the system save dialog. */
    fun fileName(nowMs: Long = System.currentTimeMillis()): String {
        val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(nowMs))
        return "Music playlists $date.m3u8"
    }

    // ---- Matching an entry to a song on this phone --------------------------------------

    /**
     * The library item an .m3u line refers to, or null. Best evidence first: the very same
     * path (or `content://…/<id>`), then file name + length, then a unique file name, then
     * the `#EXTINF` title (with artist, with length, then alone when unique).
     */
    fun <T> match(
        song: M3USong,
        items: List<T>,
        idOf: (T) -> Long,
        pathOf: (T) -> String,
        titleOf: (T) -> String,
        artistOf: (T) -> String,
        durationMsOf: (T) -> Long
    ): T? {
        if (items.isEmpty()) return null
        contentId(song.path)?.let { id -> items.firstOrNull { idOf(it) == id }?.let { return it } }
        val wanted = normalizePath(song.path)
        if (wanted.isNotEmpty()) items.firstOrNull { normalizePath(pathOf(it)) == wanted }?.let { return it }
        val wantedName = PlaylistSort.matchKey(fileNameOf(song.path))
        if (wantedName.isNotEmpty()) {
            val sameName = items.filter { PlaylistSort.matchKey(fileNameOf(pathOf(it))) == wantedName }
            val wantedSec = song.durationSec
            if (wantedSec != null && wantedSec >= 0) {
                sameName.firstOrNull { kotlin.math.abs(durationMsOf(it) / 1000L - wantedSec) <= LENGTH_TOLERANCE_SEC }?.let { return it }
            }
            if (sameName.size == 1) return sameName[0]
        }
        val title = song.title?.let { PlaylistSort.matchKey(it) }?.takeIf { it.isNotEmpty() } ?: return null
        val artist = song.artist?.let { PlaylistSort.matchKey(it) }?.takeIf { it.isNotEmpty() }
        val byTitle = items.filter { PlaylistSort.matchKey(titleOf(it)) == title }
        if (artist != null) {
            byTitle.firstOrNull { PlaylistSort.matchKey(artistOf(it)) == artist && sameLength(song, durationMsOf(it)) }?.let { return it }
        }
        byTitle.firstOrNull { sameLength(song, durationMsOf(it)) }?.let { return it }
        return byTitle.singleOrNull()
    }

    private fun sameLength(song: M3USong, durationMs: Long): Boolean =
        song.durationSec == null || kotlin.math.abs(durationMs / 1000L - song.durationSec) <= LENGTH_TOLERANCE_SEC

    /** `…/123` of a `content://media/...` URI, else null. */
    fun contentId(path: String): Long? =
        path.takeIf { it.startsWith("content://", ignoreCase = true) }?.substringAfterLast('/')?.toLongOrNull()

    fun fileNameOf(path: String): String =
        path.replace('\\', '/').trimEnd('/').substringAfterLast('/')

    /**
     * Comparable form of a path: forward slashes, lower-case, and the usual aliases of the
     * main storage (`/storage/emulated/0`, `/sdcard`, `/storage/self/primary`) stripped, so
     * the same file written by different apps compares equal.
     */
    fun normalizePath(path: String): String {
        var p = path.replace('\\', '/').trim().trimEnd('/').lowercase()
        if (p.length >= 2 && p[1] == ':') p = p.substring(2) // "c:/music/a.mp3" (a playlist from a Windows PC)
        for (prefix in listOf("/storage/emulated/0", "/storage/self/primary", "/sdcard", "/mnt/sdcard")) {
            if (p == prefix) return "/"
            if (p.startsWith("$prefix/")) {
                p = p.removePrefix(prefix)
                break
            }
        }
        // Collapse "./" and "folder/../" so a relative entry still compares with an absolute one.
        val parts = mutableListOf<String>()
        for (part in p.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts += part
            }
        }
        return parts.joinToString("/")
    }

    private const val LENGTH_TOLERANCE_SEC = 3L
}
