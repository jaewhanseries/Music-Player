package com.offlinemusic.player.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One song of a backed-up playlist — enough to find the same file on another phone. */
data class BackupSong(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val folderPath: String
)

/** One playlist as exported: name, sort mode, songs in order; Favorites is flagged so an import fills the built-in one. */
data class BackupPlaylist(
    val name: String,
    val favorites: Boolean,
    val sort: PlaylistSort,
    val songs: List<BackupSong>
)

/**
 * Playlists ⇄ JSON ("Music playlists 2025-12-03.json"). Songs travel with their tags, length,
 * size and folder — not their MediaStore ids, which differ between phones — so an import can
 * match them against the files that are actually on the device (see [match]). Pure — unit-tested.
 */
object PlaylistBackup {
    const val APP = "Music"
    const val VERSION = 1
    private const val TOLERANCE_MS = 2_000L

    fun encode(playlists: List<BackupPlaylist>): String {
        val list = JSONArray()
        playlists.forEach { playlist ->
            val songs = JSONArray()
            playlist.songs.forEach { song ->
                songs.put(
                    JSONObject()
                        .put("t", song.title)
                        .put("a", song.artist)
                        .put("al", song.album)
                        .put("d", song.durationMs)
                        .put("s", song.sizeBytes)
                        .put("p", song.folderPath)
                )
            }
            list.put(
                JSONObject()
                    .put("name", playlist.name)
                    .put("favorites", playlist.favorites)
                    .put("sort", playlist.sort.stored)
                    .put("songs", songs)
            )
        }
        return JSONObject().put("app", APP).put("v", VERSION).put("playlists", list).toString(2)
    }

    /** Null when the text is not a Music export (wrong app, other version, not JSON). */
    fun decode(json: String?): List<BackupPlaylist>? {
        if (json.isNullOrBlank()) return null
        return try {
            val root = JSONObject(json)
            if (root.optString("app") != APP || root.optInt("v", 0) != VERSION) return null
            val list = root.optJSONArray("playlists") ?: return null
            (0 until list.length()).map { i ->
                val playlist = list.getJSONObject(i)
                val songs = playlist.optJSONArray("songs") ?: JSONArray()
                BackupPlaylist(
                    name = playlist.optString("name").ifBlank { "Untitled Playlist" },
                    favorites = playlist.optBoolean("favorites", false),
                    sort = PlaylistSort.from(playlist.optString("sort")),
                    songs = (0 until songs.length()).map { j ->
                        val song = songs.getJSONObject(j)
                        BackupSong(
                            title = song.optString("t"),
                            artist = song.optString("a"),
                            album = song.optString("al"),
                            durationMs = song.optLong("d", 0L),
                            sizeBytes = song.optLong("s", 0L),
                            folderPath = song.optString("p")
                        )
                    }
                )
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** Suggested file name for the system save dialog. */
    fun fileName(nowMs: Long = System.currentTimeMillis()): String =
        "Music playlists ${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))}.json"

    /**
     * The library item that is the same recording as [song], or null. Best evidence first:
     * identical size and length (the very same file), then title + artist + length, then
     * title + length (for files whose artist tag differs). The first match in a tier wins.
     */
    fun <T> match(
        song: BackupSong,
        candidates: List<T>,
        titleOf: (T) -> String,
        artistOf: (T) -> String,
        durationOf: (T) -> Long,
        sizeOf: (T) -> Long
    ): T? {
        val titleKey = PlaylistSort.matchKey(song.title)
        val sameTitle = candidates.filter { PlaylistSort.matchKey(titleOf(it)) == titleKey }
        fun sameLength(ms: Long) = kotlin.math.abs(ms - song.durationMs) <= TOLERANCE_MS
        return sameTitle.firstOrNull { sizeOf(it) == song.sizeBytes && song.sizeBytes > 0 && sameLength(durationOf(it)) }
            ?: sameTitle.firstOrNull { PlaylistSort.matchKey(artistOf(it)) == PlaylistSort.matchKey(song.artist) && sameLength(durationOf(it)) }
            ?: sameTitle.firstOrNull { sameLength(durationOf(it)) }
    }
}
