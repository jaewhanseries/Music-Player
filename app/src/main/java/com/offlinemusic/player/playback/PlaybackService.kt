package com.offlinemusic.player.playback

import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Foreground media service. Registered in the manifest with
 * foregroundServiceType="mediaPlayback" and exported=true so Android 17
 * keeps playback alive when the screen locks or the app is minimised.
 * MediaSessionService handles the notification, media controls and
 * audio-focus / noisy-headset behaviour via the shared ExoPlayer.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = PlayerManager.getOrCreatePlayer(this)
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
