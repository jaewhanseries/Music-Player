package com.offlinemusic.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LyricsDao {
    @Query("SELECT * FROM lyrics WHERE trackId = :trackId")
    fun observe(trackId: Long): Flow<LyricsEntity?>

    @Query("SELECT * FROM lyrics WHERE trackId = :trackId")
    suspend fun get(trackId: Long): LyricsEntity?

    /** Every song that has already been looked up (found or not) — lets a batch skip them. */
    @Query("SELECT trackId FROM lyrics")
    suspend fun lookedUpTrackIds(): List<Long>

    /** Every cached row that actually carries lyric text — the "In Lyrics" search index. */
    @Query("SELECT * FROM lyrics WHERE plainLyrics IS NOT NULL OR syncedLyrics IS NOT NULL")
    suspend fun allWithText(): List<LyricsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(lyrics: LyricsEntity)

    @Query("DELETE FROM lyrics WHERE trackId = :trackId")
    suspend fun delete(trackId: Long)

    /** Settings → "Clear lyrics cache": forget every stored lookup at once. */
    @Query("DELETE FROM lyrics")
    suspend fun deleteAll()
}
