package com.offlinemusic.player.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.offlinemusic.player.data.db.AppDatabase
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.db.PlaylistSongCrossRef
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.repository.MusicRepository
import com.offlinemusic.player.data.repository.PlaylistRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val musicRepository = MusicRepository(application)
    private val database = AppDatabase.create(application)
    val playlistRepository = PlaylistRepository(database.playlistDao())

    private val _tracks = MutableStateFlow<List<Track>>(emptyList())
    val tracks: StateFlow<List<Track>> = _tracks

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    val playlists: StateFlow<List<PlaylistEntity>> =
        playlistRepository.observePlaylists()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val crossRefs: StateFlow<List<PlaylistSongCrossRef>> =
        playlistRepository.observeAllCrossRefs()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** First 4 tracks of each playlist, for the 2x2 cover grid. */
    val playlistCovers: StateFlow<Map<Long, List<Track>>> =
        combine(tracks, crossRefs) { trackList, refs ->
            refs.groupBy { it.playlistId }
                .mapValues { (_, list) ->
                    list.sortedBy { it.position }
                        .mapNotNull { ref -> trackList.find { it.id == ref.trackId } }
                        .take(4)
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Ordered tracks for one playlist (empty while the library is still scanning). */
    fun playlistTracks(playlistId: Long): List<Track> {
        val ids = crossRefs.value
            .filter { it.playlistId == playlistId }
            .sortedBy { it.position }
            .map { it.trackId }
        val byId = tracks.value.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    fun playlistSongCount(playlistId: Long): Int =
        crossRefs.value.count { it.playlistId == playlistId }

    fun playlistIdsForTrack(trackId: Long): Set<Long> =
        crossRefs.value.filter { it.trackId == trackId }.map { it.playlistId }.toSet()

    fun refreshLibrary() {
        viewModelScope.launch {
            _isScanning.value = true
            try {
                _tracks.value = musicRepository.loadTracks()
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun createPlaylist(name: String, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = playlistRepository.createPlaylist(name)
            onCreated(id)
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        viewModelScope.launch { playlistRepository.renamePlaylist(id, name) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { playlistRepository.deletePlaylist(id) }
    }

    fun addToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { playlistRepository.addSongToPlaylist(playlistId, trackId) }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: List<Long>) {
        viewModelScope.launch { playlistRepository.addSongsToPlaylist(playlistId, trackIds) }
    }

    fun removeFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { playlistRepository.removeSongFromPlaylist(playlistId, trackId) }
    }
}
