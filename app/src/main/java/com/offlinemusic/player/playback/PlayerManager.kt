package com.offlinemusic.player.playback

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.offlinemusic.player.data.model.Track

/**
 * Single shared ExoPlayer instance.
 *
 * The UI and [PlaybackService] deliberately use the SAME player:
 * the service creates it in onCreate via [getOrCreatePlayer], and the UI
 * can therefore control playback synchronously (no MediaController
 * round-trip needed for a local-only player). MediaSessionService still
 * owns the foreground notification / lock-screen / headset controls.
 */
object PlayerManager {

    private var player: ExoPlayer? = null

    fun getOrCreatePlayer(context: Context): ExoPlayer {
        return player ?: ExoPlayer.Builder(context.applicationContext)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true // handle audio focus
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { player = it }
    }

    fun playerOrNull(): Player? = player

    /** ExoPlayer instance (needed when reading timeline details in sync helpers). */
    fun exoPlayerOrNull(): ExoPlayer? = player

    /** Reads the MediaItem metadata title/artist back out of the player timeline. */
    fun mediaMetadataAt(index: Int): MediaMetadata? {
        val p = player ?: return null
        if (index < 0 || index >= p.mediaItemCount) return null
        return p.getMediaItemAt(index).mediaMetadata
    }

    fun startService(context: Context) {
        val intent = Intent(context.applicationContext, PlaybackService::class.java)
        ContextCompat.startForegroundService(context.applicationContext, intent)
    }

    fun playQueue(
        context: Context,
        tracks: List<Track>,
        startIndex: Int,
        shuffle: Boolean = false
    ) {
        if (tracks.isEmpty()) return
        startService(context)
        val p = getOrCreatePlayer(context)
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        p.setMediaItems(tracks.map { it.toMediaItem() }, safeIndex, 0L)
        p.shuffleModeEnabled = shuffle
        p.prepare()
        p.play()
    }

    fun playNext(context: Context, track: Track) {
        startService(context)
        val p = getOrCreatePlayer(context)
        if (p.mediaItemCount == 0) {
            p.setMediaItem(track.toMediaItem())
            p.prepare()
            p.play()
        } else {
            // Insert right after the currently playing item.
            val current = p.currentMediaItemIndex
            val at = if (current >= 0) (current + 1).coerceAtMost(p.mediaItemCount) else p.mediaItemCount
            p.addMediaItem(at, track.toMediaItem())
        }
    }

    fun togglePlayPause(context: Context) {
        val p = playerOrNull() ?: run {
            startService(context)
            getOrCreatePlayer(context)
        }
        if (p.isPlaying) p.pause() else p.play()
    }

    fun seekTo(positionMs: Long) {
        playerOrNull()?.seekTo(positionMs)
    }

    fun seekToNext() {
        playerOrNull()?.seekToNextMediaItem()
    }

    fun seekToPrevious() {
        playerOrNull()?.seekToPreviousMediaItem()
    }

    fun setShuffle(enabled: Boolean) {
        playerOrNull()?.shuffleModeEnabled = enabled
    }

    fun setRepeatMode(mode: Int) {
        playerOrNull()?.repeatMode = mode
    }

    fun stopAndRelease(context: Context) {
        playerOrNull()?.stop()
        playerOrNull()?.clearMediaItems()
        // Service is stopped by MediaSessionService when playback ends;
        // callers that need a hard stop can stop the service explicitly.
        context.applicationContext.stopService(
            Intent(context.applicationContext, PlaybackService::class.java)
        )
    }
}

fun Track.toMediaItem(): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .apply {
            if (artworkUri != android.net.Uri.EMPTY) setArtworkUri(artworkUri)
        }
        .build()
    return MediaItem.Builder()
        .setUri(uri)
        .setMediaId(id.toString())
        .setMediaMetadata(metadata)
        .build()
}
