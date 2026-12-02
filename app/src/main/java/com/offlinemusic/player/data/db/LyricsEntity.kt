package com.offlinemusic.player.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Lyrics cached for one song, keyed by its MediaStore id (the same id playlists use).
 *
 * Lyrics are looked up online once and then shown offline forever afterwards. A lookup that
 * found nothing is remembered too ([notFound]) so the app doesn't re-query the service on
 * every play; "Try again" on the lyrics screen re-checks on demand.
 */
@Entity(tableName = "lyrics")
data class LyricsEntity(
    @PrimaryKey val trackId: Long,
    /** Unsynced lyrics as plain text, or null. */
    val plainLyrics: String?,
    /** Time-synced lyrics in LRC format ("[mm:ss.xx] line"), or null. */
    val syncedLyrics: String?,
    /** The service says this song has no lyrics (instrumental). */
    val instrumental: Boolean,
    /** Looked up, but nothing matched. */
    val notFound: Boolean,
    val source: String,
    val fetchedAt: Long
)
