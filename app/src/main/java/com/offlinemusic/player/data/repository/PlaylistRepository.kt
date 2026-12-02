package com.offlinemusic.player.data.repository

import androidx.room.withTransaction
import com.offlinemusic.player.data.db.AppDatabase
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.db.PlaylistSongCrossRef
import kotlinx.coroutines.flow.Flow

class PlaylistRepository(private val database: AppDatabase) {
    private val dao = database.playlistDao()

    fun observePlaylists(): Flow<List<PlaylistEntity>> = dao.observeAll()

    fun observeAllCrossRefs(): Flow<List<PlaylistSongCrossRef>> = dao.observeAllCrossRefs()

    fun observeTrackIds(playlistId: Long): Flow<List<Long>> = dao.observeTrackIds(playlistId)

    /** Current member ids of a playlist, for one-off checks (duplicate detection). */
    suspend fun getTrackIdsOnce(playlistId: Long): List<Long> = dao.getTrackIdsOnce(playlistId)

    /**
     * Returns the id of the built-in Favorites playlist, creating it on first use.
     * Safe to call repeatedly (every toggle goes through it).
     */
    suspend fun ensureFavoritesPlaylist(): Long {
        dao.getFavorites()?.let { return it.id }
        return dao.insert(
            PlaylistEntity(name = PlaylistEntity.FAVORITES_NAME, isFavorites = true)
        )
    }

    /** Creates a playlist and (optionally) its initial songs in the given order. */
    suspend fun createPlaylist(name: String, trackIds: List<Long> = emptyList()): Long {
        val trimmed = name.trim().ifBlank { "Untitled Playlist" }
        val id = dao.insert(PlaylistEntity(name = trimmed))
        addSongsToPlaylist(id, trackIds)
        return id
    }

    suspend fun renamePlaylist(id: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotBlank()) dao.rename(id, trimmed, System.currentTimeMillis())
    }

    suspend fun deletePlaylist(id: Long) = dao.deleteById(id)

    /** Adds one song, appending at the end (position = max + 1). No-op if already present. */
    suspend fun addSongToPlaylist(playlistId: Long, trackId: Long) {
        val existing = dao.getTrackIdsOnce(playlistId)
        if (trackId in existing) return
        val nextPosition = (dao.getMaxPosition(playlistId) ?: -1) + 1
        dao.addSong(PlaylistSongCrossRef(playlistId, trackId, nextPosition))
        dao.touch(playlistId, System.currentTimeMillis())
    }

    /** Re-inserts a previously removed song at its original position (Undo). */
    suspend fun addSongAt(playlistId: Long, trackId: Long, position: Int) {
        dao.addSong(PlaylistSongCrossRef(playlistId, trackId, position))
        dao.touch(playlistId, System.currentTimeMillis())
    }

    /** Batch add preserving the order of [trackIds]; skips duplicates. */
    suspend fun addSongsToPlaylist(playlistId: Long, trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        val existing = dao.getTrackIdsOnce(playlistId).toMutableSet()
        var nextPosition = (dao.getMaxPosition(playlistId) ?: -1) + 1
        val refs = mutableListOf<PlaylistSongCrossRef>()
        for (trackId in trackIds) {
            if (trackId in existing) continue
            refs += PlaylistSongCrossRef(playlistId, trackId, nextPosition++)
            existing += trackId
        }
        if (refs.isNotEmpty()) {
            dao.addSongs(refs)
            dao.touch(playlistId, System.currentTimeMillis())
        }
    }

    /**
     * Persists a new order for a playlist: [orderedTrackIds] in the desired order become
     * positions 0..n-1. One transaction, so a crash midway can't leave a half-reordered list.
     */
    suspend fun reorderPlaylist(playlistId: Long, orderedTrackIds: List<Long>) {
        database.withTransaction {
            orderedTrackIds.forEachIndexed { index, trackId ->
                dao.updatePosition(playlistId, trackId, index)
            }
            dao.touch(playlistId, System.currentTimeMillis())
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, trackId: Long) {
        dao.removeSong(playlistId, trackId)
        dao.touch(playlistId, System.currentTimeMillis())
    }
}
