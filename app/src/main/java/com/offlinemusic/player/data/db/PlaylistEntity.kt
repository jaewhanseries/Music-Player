package com.offlinemusic.player.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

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
    val isFavorites: Boolean = false
) {
    companion object {
        const val FAVORITES_NAME = "Favorites"
    }
}
