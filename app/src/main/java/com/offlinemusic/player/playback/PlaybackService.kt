package com.offlinemusic.player.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.offlinemusic.player.MainActivity
import com.offlinemusic.player.playback.PlayerManager.releaseIfIdle

/**
 * Foreground media service — the one place the [MediaLibrarySession] lives, and, as a
 * [MediaLibraryService], the place external browsers (Android Auto, Wear OS, other media apps)
 * get the library tree from (see [BrowseTree]: Songs / Albums / Artists / Playlists / Folders,
 * every container playable). Registered in the manifest
 * with `foregroundServiceType="mediaPlayback"` and `exported="true"`, so the notification,
 * lock-screen, Bluetooth / headset and Android Auto controls keep working after the Activity is
 * gone, and Media3 keeps the process alive as a foreground service while something plays.
 *
 * The session is registered with the service via [addSession]. That registration is what makes
 * Media3 track the player for the notification and call `startForeground()` when playback starts
 * — it normally happens implicitly when a `MediaController` connects, which this app never does
 * (UI and player share one process). Without it the service stayed a plain background service
 * with no notification, and phones killed playback as soon as the screen went off.
 *
 * Lifecycle rules:
 *  - [onGetSession] hands the session to external controllers (headset, Android Auto, other apps);
 *    browse and search requests go to the [BrowseTree] callback it was built with.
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
class PlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private var browseTree: BrowseTree? = null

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

        val tree = BrowseTree(this)
        browseTree = tree
        val session = MediaLibrarySession.Builder(this, player, tree)
            .setSessionActivity(sessionActivity)
            .build()
        // Registers the session with the MediaSessionService: media notification + lock-screen
        // controls, and the foreground-service promotion while something is playing.
        addSession(session)
        mediaSession = session
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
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
        browseTree?.close()
        browseTree = null
        // If the service goes away while paused/idle (e.g. task swiped away) drop the
        // player too; while something is playing it is kept and re-adopted by the next
        // service instance.
        releaseIfIdle(this)
        super.onDestroy()
    }
}
