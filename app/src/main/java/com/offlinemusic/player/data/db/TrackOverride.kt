package com.offlinemusic.player.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Song info as the user corrected it in the app (Song info → Edit): stored by MediaStore id,
 * applied on top of the file's tags at scan time, never written into the audio file. A null
 * field means "use the file's tag". Room DB v5.
 */
@Entity(tableName = "track_overrides")
data class TrackOverrideEntity(
    @PrimaryKey val trackId: Long,
    val title: String?,
    val artist: String?,
    val album: String?,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface TrackOverrideDao {
    @Query("SELECT * FROM track_overrides")
    suspend fun getAllOnce(): List<TrackOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(override: TrackOverrideEntity)

    @Query("DELETE FROM track_overrides WHERE trackId = :trackId")
    suspend fun delete(trackId: Long)
}

/**
 * [items] with the user's corrections applied; null or blank fields fall back to the item's
 * own tag ([titleOf] / [artistOf] / [albumOf]). [withNames] returns a copy of the item
 * carrying the three names to show. Generic so it is unit-tested on plain records.
 */
fun <T> applyOverrides(
    items: List<T>,
    overrides: Collection<TrackOverrideEntity>,
    idOf: (T) -> Long,
    titleOf: (T) -> String,
    artistOf: (T) -> String,
    albumOf: (T) -> String,
    withNames: (T, title: String, artist: String, album: String) -> T
): List<T> {
    if (overrides.isEmpty()) return items
    val byId = overrides.associateBy { it.trackId }
    return items.map { item ->
        val edit = byId[idOf(item)] ?: return@map item
        withNames(
            item,
            edit.title?.takeIf { it.isNotBlank() } ?: titleOf(item),
            edit.artist?.takeIf { it.isNotBlank() } ?: artistOf(item),
            edit.album?.takeIf { it.isNotBlank() } ?: albumOf(item)
        )
    }
}
