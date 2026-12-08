package com.offlinemusic.player.data.repository

import androidx.room.withTransaction
import com.offlinemusic.player.data.db.AppDatabase
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.db.PlaylistSongCrossRef
import com.offlinemusic.player.data.model.PlaylistSort
import com.offlinemusic.player.data.model.Track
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

    /**
     * Creates a playlist and (optionally) its initial songs. New playlists start in
     * [PlaylistSort.TITLE] order, so the initial songs are filed A→Z (see [keepAutomaticOrder]).
     * [trackOf] resolves a track id to its library row (null when unknown).
     */
    suspend fun createPlaylist(
        name: String,
        trackIds: List<Long> = emptyList(),
        trackOf: (Long) -> Track? = { null }
    ): Long {
        val trimmed = name.trim().ifBlank { "Untitled Playlist" }
        val id = dao.insert(PlaylistEntity(name = trimmed))
        addSongsToPlaylist(id, trackIds, trackOf)
        return id
    }

    /** Switches a playlist between automatic A→Z order and its custom (dragged) order. */
    suspend fun setSortMode(playlistId: Long, sort: PlaylistSort) = dao.setSortMode(playlistId, sort.stored)

    suspend fun renamePlaylist(id: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotBlank()) dao.rename(id, trimmed, System.currentTimeMillis())
    }

    suspend fun deletePlaylist(id: Long) = dao.deleteById(id)

    /**
     * Adds one song, appending at the end (position = max + 1) — or into its alphabetical slot
     * when the playlist is in Title order. No-op if already present.
     */
    suspend fun addSongToPlaylist(playlistId: Long, trackId: Long, trackOf: (Long) -> Track? = { null }) {
        val existing = dao.getTrackIdsOnce(playlistId)
        if (trackId in existing) return
        val nextPosition = (dao.getMaxPosition(playlistId) ?: -1) + 1
        dao.addSong(PlaylistSongCrossRef(playlistId, trackId, nextPosition))
        dao.touch(playlistId, System.currentTimeMillis())
        keepAutomaticOrder(playlistId, trackOf)
    }

    /** Re-inserts a previously removed song at its original position (Undo). */
    suspend fun addSongAt(playlistId: Long, trackId: Long, position: Int) {
        dao.addSong(PlaylistSongCrossRef(playlistId, trackId, position))
        dao.touch(playlistId, System.currentTimeMillis())
    }

    /**
     * Batch add preserving the order of [trackIds] (A→Z when the playlist is in Title order);
     * skips duplicates.
     */
    suspend fun addSongsToPlaylist(playlistId: Long, trackIds: List<Long>, trackOf: (Long) -> Track? = { null }) {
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
            keepAutomaticOrder(playlistId, trackOf)
        }
    }

    /**
     * Playlists in an automatic order (Title or Artist) stay sorted as they grow: after every
     * add the stored positions are rewritten in that order ([PlaylistSort.automaticOrder];
     * songs whose library row is missing keep their relative order at the end). Because the
     * order lives in the database it also holds for playback, the 2×2 cover grid, and after
     * switching the playlist to Custom order.
     */
    private suspend fun keepAutomaticOrder(playlistId: Long, trackOf: (Long) -> Track?) {
        val order = dao.getById(playlistId)?.sort?.automaticOrder() ?: return
        val ids = dao.getTrackIdsOnce(playlistId)
        val ordered = ids.mapNotNull(trackOf).sortedWith(order).map { it.id } +
            ids.filter { trackOf(it) == null }
        if (ordered == ids) return
        database.withTransaction {
            ordered.forEachIndexed { index, trackId -> dao.updatePosition(playlistId, trackId, index) }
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
