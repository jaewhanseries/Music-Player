package com.offlinemusic.player.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Join row between a playlist and a MediaStore track.
 * [position] preserves the user's custom ordering inside the playlist.
 * [trackId] is MediaStore _ID (see Track.id) — no FK to a tracks table
 * because the library itself lives in MediaStore, not Room.
 */
@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("trackId")]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val trackId: Long,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis()
)
