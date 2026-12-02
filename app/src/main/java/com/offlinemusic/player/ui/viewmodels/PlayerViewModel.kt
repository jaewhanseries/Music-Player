package com.offlinemusic.player.ui.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.playback.PlayerManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PlayerViewModel : ViewModel() {

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    val queue: StateFlow<List<Track>> = _queue

    private val _queueIndex = MutableStateFlow(0)
    val queueIndex: StateFlow<Int> = _queueIndex

    private var tickerJob: Job? = null
    private var listenerAttachedTo: Player? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            if (isPlaying) startTicker() else stopTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromPlayer()
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            syncFromPlayer()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleEnabled.value = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = repeatMode
        }
    }

    fun playQueue(context: Context, tracks: List<Track>, startIndex: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        _queue.value = tracks
        _queueIndex.value = startIndex.coerceIn(0, tracks.lastIndex)
        _currentTrack.value = tracks.getOrNull(_queueIndex.value)
        PlayerManager.playQueue(context, tracks, startIndex, shuffle)
        attachListener()
        syncFromPlayer()
    }

    fun playSingle(context: Context, track: Track, allTracks: List<Track>) {
        val index = allTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playQueue(context, allTracks.ifEmpty { listOf(track) }, index)
    }

    fun playNext(context: Context, track: Track) {
        val currentQueue = _queue.value.toMutableList()
        val insertAt = (_queueIndex.value + 1).coerceIn(0, currentQueue.size)
        currentQueue.add(insertAt, track)
        _queue.value = currentQueue
        PlayerManager.playNext(context, track)
    }

    fun togglePlayPause(context: Context) {
        PlayerManager.togglePlayPause(context)
        attachListener()
        syncFromPlayer()
    }

    fun seekTo(positionMs: Long) {
        PlayerManager.seekTo(positionMs)
        _positionMs.value = positionMs
    }

    fun next() {
        PlayerManager.seekToNext()
    }

    fun previous() {
        PlayerManager.seekToPrevious()
    }

    fun toggleShuffle() {
        val enabled = !_shuffleEnabled.value
        PlayerManager.setShuffle(enabled)
        _shuffleEnabled.value = enabled
    }

    fun cycleRepeat() {
        val next = when (_repeatMode.value) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        PlayerManager.setRepeatMode(next)
        _repeatMode.value = next
    }

    fun playQueueIndex(context: Context, index: Int) {
        val p = PlayerManager.playerOrNull() ?: return
        if (index in 0 until p.mediaItemCount) {
            if (p.playbackState == Player.STATE_IDLE) p.prepare()
            p.seekTo(index, 0L)
            p.play()
            _queueIndex.value = index
            _currentTrack.value = _queue.value.getOrNull(index) ?: _currentTrack.value
        }
    }

    fun attachListener() {
        val p = PlayerManager.playerOrNull() ?: return
        if (listenerAttachedTo !== p) {
            listenerAttachedTo?.removeListener(listener)
            p.addListener(listener)
            listenerAttachedTo = p
        }
        syncFromPlayer()
    }

    private fun syncFromPlayer() {
        val p = PlayerManager.playerOrNull() ?: return
        _isPlaying.value = p.isPlaying
        _positionMs.value = p.currentPosition.coerceAtLeast(0)
        _durationMs.value = p.duration.coerceAtLeast(0)
        _shuffleEnabled.value = p.shuffleModeEnabled
        _repeatMode.value = p.repeatMode
        val mediaItem = p.currentMediaItem
        val mediaId = mediaItem?.mediaId?.toLongOrNull()
        if (mediaId != null) {
            val idx = _queue.value.indexOfFirst { it.id == mediaId }
            if (idx >= 0) {
                _queueIndex.value = idx
                _currentTrack.value = _queue.value[idx]
            } else if (_currentTrack.value?.id != mediaId) {
                // Playback advanced via notification / Bluetooth / lock screen
                // and the queue is not held in memory (e.g. process recreation).
                // Rebuild a display track from the media metadata so the
                // mini-player never goes blank.
                _currentTrack.value = mediaItem?.let { placeholderTrack(it) }
            }
        }
        if (p.isPlaying) startTicker() else stopTicker()
    }

    /**
     * Minimal [Track] reconstructed from a MediaItem's metadata. Used only when
     * playback is driven from outside the app and the full library row is not
     * available in memory.
     */
    private fun placeholderTrack(mediaItem: androidx.media3.common.MediaItem): Track? {
        val id = mediaItem.mediaId.toLongOrNull() ?: return null
        val metadata = mediaItem.mediaMetadata
        val artwork = metadata.artworkUri
        return Track(
            id = id,
            uri = mediaItem.localConfiguration?.uri ?: android.net.Uri.EMPTY,
            title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Title",
            artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
            album = metadata.albumTitle?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Album",
            durationMs = PlayerManager.playerOrNull()?.duration?.coerceAtLeast(0) ?: 0L,
            albumId = artwork?.lastPathSegment?.toLongOrNull() ?: 0L,
            folderPath = "",
            dateAddedSec = 0L,
            mimeType = "",
            sizeBytes = 0L
        )
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            while (true) {
                val p = PlayerManager.playerOrNull() ?: break
                _positionMs.value = p.currentPosition.coerceAtLeast(0)
                _durationMs.value = p.duration.coerceAtLeast(0)
                delay(500)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    override fun onCleared() {
        stopTicker()
        listenerAttachedTo?.removeListener(listener)
        super.onCleared()
    }
}
