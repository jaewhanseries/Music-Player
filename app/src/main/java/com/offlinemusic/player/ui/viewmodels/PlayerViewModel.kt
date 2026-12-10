package com.offlinemusic.player.ui.viewmodels

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.playback.PlayerManager
import com.offlinemusic.player.playback.QueueStore
import com.offlinemusic.player.ui.UiMessage
import com.offlinemusic.player.ui.pluralSongs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PlayerViewModel : ViewModel() {

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 16)
    /** Snackbar events (playback errors, "plays next", …). */
    val messages: SharedFlow<UiMessage> = _messages

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering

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

    /** Consecutive unreadable files; bounds the automatic skip loop below. */
    private var consecutiveErrors = 0

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            if (isPlaying) startTicker() else stopTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) consecutiveErrors = 0
            if (playbackState == Player.STATE_ENDED) {
                stopTicker()
                _positionMs.value = _durationMs.value
            }
            syncFromPlayer()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) consecutiveErrors = 0
            syncFromPlayer()
        }

        /** A file vanished / is unreadable / unsupported. Never let this kill playback. */
        override fun onPlayerError(error: PlaybackException) {
            handlePlaybackError()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleEnabled.value = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = repeatMode
        }
    }

    private fun handlePlaybackError() {
        consecutiveErrors++
        val p = PlayerManager.playerOrNull() ?: return
        val failedTitle = _currentTrack.value?.title ?: "this track"
        val total = p.mediaItemCount
        val nextIndex = p.nextMediaItemIndex
        if (total > 1 && nextIndex != C.INDEX_UNSET && consecutiveErrors < total) {
            // Skip the broken item and keep the queue going.
            _messages.tryEmit(UiMessage("Can't play \"$failedTitle\" — skipping", isError = true))
            p.prepare()
            p.seekTo(nextIndex, 0L)
            p.play()
        } else {
            _messages.tryEmit(
                UiMessage(
                    "Can't play \"$failedTitle\". The file may be missing, moved or unsupported.",
                    isError = true
                )
            )
            p.stop()
            stopTicker()
            _isPlaying.value = false
            _isBuffering.value = false
        }
    }

    /**
     * Launch-time: put last session's queue back (paused) so the mini-player offers the same
     * song and ▶ continues where it stopped. Does nothing while the player already has a queue
     * (music kept playing in the background while the activity was rebuilt) or nothing was saved.
     */
    fun restoreQueue(context: Context) {
        if ((PlayerManager.playerOrNull()?.mediaItemCount ?: 0) > 0) return
        viewModelScope.launch {
            // A MediaStore failure here (no audio permission yet) is "nothing to restore for now".
            val saved = runCatching { QueueStore.load(context) }.getOrNull() ?: return@launch
            if (!PlayerManager.restoreQueue(context, saved)) return@launch
            _queue.value = saved.tracks
            _queueIndex.value = saved.index
            _currentTrack.value = saved.tracks[saved.index]
            _shuffleEnabled.value = saved.shuffle
            _repeatMode.value = saved.repeatMode
            attachListener() // also syncs position / duration from the player
        }
    }

    fun playQueue(context: Context, tracks: List<Track>, startIndex: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        _queue.value = tracks
        _queueIndex.value = safeIndex
        _currentTrack.value = tracks[safeIndex]
        PlayerManager.playQueue(context, tracks, safeIndex, shuffle)
        attachListener()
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
        attachListener()
        _messages.tryEmit(UiMessage("\"${track.title}\" plays next"))
    }

    /** "Add to Queue": append at the end, leaving what plays next alone. */
    fun addToQueue(context: Context, track: Track) {
        val currentQueue = _queue.value.toMutableList()
        currentQueue.add(track)
        _queue.value = currentQueue
        PlayerManager.addToQueue(context, track)
        attachListener()
        _messages.tryEmit(UiMessage("\"${track.title}\" added to queue"))
    }

    /**
     * Removes one item from the queue. Removing the song that is playing skips to whatever
     * takes its place (the player fires a transition and [syncFromPlayer] re-syncs).
     */
    fun removeFromQueue(index: Int) {
        val queue = _queue.value
        if (index !in queue.indices) return
        val removed = queue[index]
        if (!PlayerManager.removeFromQueue(index)) return
        _queue.value = queue.toMutableList().apply { removeAt(index) }
        val current = _queueIndex.value
        when {
            index < current -> _queueIndex.value = current - 1
            index == current && _queue.value.isEmpty() -> {
                // That was the only song: nothing is loaded any more.
                _queueIndex.value = 0
                _currentTrack.value = null
                _isPlaying.value = false
                stopTicker()
            }
        }
        _messages.tryEmit(UiMessage("Removed \"${removed.title}\" from the queue"))
    }

    /**
     * Drag-reorder in the queue sheet: move one entry to another slot in both the
     * displayed queue and the player. The current song keeps playing — ExoPlayer
     * adjusts its own current index when the playing item moves.
     */
    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val queue = _queue.value
        if (fromIndex == toIndex) return
        if (fromIndex !in queue.indices || toIndex !in queue.indices) return
        if (!PlayerManager.moveMediaItem(fromIndex, toIndex)) return
        _queue.value = queue.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
        // Mirror the player's current-index adjustment on our side.
        val current = _queueIndex.value
        _queueIndex.value = when {
            fromIndex == current -> toIndex
            fromIndex < current && toIndex >= current -> current - 1
            fromIndex > current && toIndex <= current -> current + 1
            else -> current
        }
    }

    /** Clears everything after the current song, which keeps playing. */
    fun clearUpcoming() {
        val current = _queueIndex.value
        val upcoming = _queue.value.size - current - 1
        if (upcoming <= 0) return
        PlayerManager.clearUpcoming()
        _queue.value = _queue.value.take(current + 1)
        _messages.tryEmit(UiMessage("Cleared ${pluralSongs(upcoming)} from the queue"))
    }

    /** Queued copies of an edited song get the corrected names too (the current one keeps playing untouched). */
    fun refreshTrackInfo(track: Track) = PlayerManager.refreshTrackInfo(track)

    /** Song info edited in the library: keep the queue and the now-playing titles in step. */
    fun updateTrackInfo(trackId: Long, title: String, artist: String, album: String) {
        _queue.value = _queue.value.map { if (it.id == trackId) it.copy(title = title, artist = artist, album = album) else it }
        _currentTrack.value?.takeIf { it.id == trackId }?.let { _currentTrack.value = it.copy(title = title, artist = artist, album = album) }
    }

    fun togglePlayPause(context: Context) {
        // The service may have released an idle player (task swiped away while paused)
        // while this ViewModel still knows the queue — re-queue instead of doing nothing.
        if (PlayerManager.playerOrNull() == null && _queue.value.isNotEmpty()) {
            playQueue(context, _queue.value, _queueIndex.value, _shuffleEnabled.value)
            return
        }
        PlayerManager.togglePlayPause(context)
        attachListener()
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
            runCatching { listenerAttachedTo?.removeListener(listener) }
            p.addListener(listener)
            listenerAttachedTo = p
        }
        syncFromPlayer()
    }

    private fun syncFromPlayer() {
        val p = PlayerManager.playerOrNull() ?: return
        _isPlaying.value = p.isPlaying
        _isBuffering.value = p.playbackState == Player.STATE_BUFFERING && p.playWhenReady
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
    private fun placeholderTrack(mediaItem: MediaItem): Track? {
        val id = mediaItem.mediaId.toLongOrNull() ?: return null
        val metadata = mediaItem.mediaMetadata
        return Track(
            id = id,
            uri = mediaItem.localConfiguration?.uri ?: Uri.EMPTY,
            title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Title",
            artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
            album = metadata.albumTitle?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Album",
            // Both travel in the MediaItem (see Track.toMediaItem); the player's own duration
            // is only right for the item that is currently prepared.
            durationMs = metadata.durationMs?.takeIf { it > 0 }
                ?: (PlayerManager.playerOrNull()?.duration?.coerceAtLeast(0L) ?: 0L),
            albumId = metadata.extras?.getLong(QueueStore.KEY_ALBUM_ID) ?: 0L,
            folderPath = "",
            dateAddedSec = 0L,
            mimeType = "",
            sizeBytes = 0L
        )
    }

    /** Progress ticker: only runs while something is actually playing. */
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
        runCatching { listenerAttachedTo?.removeListener(listener) }
        listenerAttachedTo = null
        super.onCleared()
    }
}
