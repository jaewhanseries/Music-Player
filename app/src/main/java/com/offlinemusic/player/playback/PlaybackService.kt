package com.offlinemusic.player.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.offlinemusic.player.MainActivity
import com.offlinemusic.player.playback.PlayerManager.releaseIfIdle

/**
 * Foreground media service — the one place the [MediaSession] lives. Registered in the manifest
 * with `foregroundServiceType="mediaPlayback"` and `exported="true"`, so the notification,
 * lock-screen, Bluetooth / headset and Android Auto controls keep working after the Activity is
 * gone, and Media3 keeps the process alive as a foreground service while something plays.
 *
 * Lifecycle rules:
 *  - [onGetSession] hands the session to every controller (notification, lock screen, headset).
 *  - [onTaskRemoved]: swiping the app away from Recents while paused stops the service cleanly;
 *    while something is playing the foreground service stays up and playback continues.
 *  - [onDestroy] is the only place the session — and an idle player — is released. The Activity
 *    and the ViewModels never pause or release anything when the app goes to the background.
 *
 * The player itself is the process-wide [PlayerManager] instance, set up with music
 * `AudioAttributes` (audio focus handled) and "becoming noisy" (headphones unplugged → pause).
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

    /**
     * The user swiped the app away from Recents. Playing (or buffering) → do nothing: the
     * foreground service keeps the music going. Paused / idle / ended → pause and stop the
     * service; [onDestroy] then releases the session and the idle player. This spells out
     * Media3's default rule so it cannot change under us on a library upgrade.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player ?: return stopSelf()
        val playing = player.playWhenReady &&
            player.playbackState != Player.STATE_IDLE &&
            player.playbackState != Player.STATE_ENDED
        if (playing) return
        player.pause()
        stopSelf()
    }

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
