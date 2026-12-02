package com.offlinemusic.player.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.offlinemusic.player.data.model.PlaylistSort

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /**
     * Marks the single built-in **Favorites** playlist (see [FAVORITES_NAME]). It is
     * auto-created on first launch, pinned to the top of playlist lists, and can be neither
     * renamed nor deleted — songs are added/removed with the ♥ button. Added in DB v2.
     */
    val isFavorites: Boolean = false,
    /**
     * Song order of this playlist — a [PlaylistSort] stored by name. Added in DB v4; the ALTER
     * gives every existing playlist [PlaylistSort.TITLE], so they come out A→Z right after the
     * update. Their stored song positions are untouched and reappear on switching to Custom order.
     */
    @ColumnInfo(defaultValue = "TITLE")
    val sortMode: String = PlaylistSort.TITLE.stored
) {
    val sort: PlaylistSort get() = PlaylistSort.from(sortMode)

    companion object {
        const val FAVORITES_NAME = "Favorites"
    }
}
