package com.offlinemusic.player.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.offlinemusic.player.MainActivity
import com.offlinemusic.player.playback.PlayerManager.releaseIfIdle

/**
 * Foreground media service. Registered in the manifest with
 * foregroundServiceType="mediaPlayback" and exported=true so Android 17
 * keeps playback alive when the screen locks or the app is minimised.
 * MediaSessionService handles the notification, media controls and
 * audio-focus / noisy-headset behaviour via the shared ExoPlayer.
 *
 * The service is started with `startService()` (see [PlayerManager.startService]) and
 * promotes itself to the foreground through MediaSessionService as soon as the player is
 * really playing — never on a timer we don't control.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = PlayerManager.getOrCreatePlayer(this)

        // Tapping the notification / lock-screen card re-opens (not re-creates) the app.
        val sessionActivity = PendingIntent.getActivity(
            this,
            /* requestCode = */ 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        // If the service goes away while paused/idle (e.g. task swiped away) drop the
        // player too; while something is playing it is kept and re-adopted by the next
        // service instance.
        releaseIfIdle()
        super.onDestroy()
    }
}
