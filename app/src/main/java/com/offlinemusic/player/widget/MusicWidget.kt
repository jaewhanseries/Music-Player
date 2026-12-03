package com.offlinemusic.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.provider.MediaStore
import android.widget.RemoteViews
import com.offlinemusic.player.MainActivity
import com.offlinemusic.player.R
import com.offlinemusic.player.playback.PlayerManager
import com.offlinemusic.player.playback.QueueStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Home-screen widget: artwork, title, artist and previous / play-pause / next. Plain
 * RemoteViews (no widget library). The buttons send a broadcast to [MusicWidgetProvider],
 * which drives the process-wide player directly — the same one the service and the UI use —
 * so no controller round-trip is needed. Before any player exists (fresh process) the widget
 * shows the last played song from the saved queue and its buttons open the app instead.
 * Refreshed by PlayerManager on every song / play-state change; follows the app's theme.
 */
object MusicWidget {

    const val ACTION_TOGGLE = "com.offlinemusic.player.widget.TOGGLE"
    const val ACTION_NEXT = "com.offlinemusic.player.widget.NEXT"
    const val ACTION_PREV = "com.offlinemusic.player.widget.PREV"

    private const val REQ_OPEN = 1
    private const val REQ_PREV = 2
    private const val REQ_TOGGLE = 3
    private const val REQ_NEXT = 4
    private const val FLAG = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    /** Re-renders every placed widget from the live player (main thread, cheap). */
    fun update(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, MusicWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val player = PlayerManager.playerOrNull()
        val item = player?.currentMediaItem
        val id = item?.mediaId?.toLongOrNull()
        val metadata = item?.mediaMetadata
        manager.updateAppWidget(
            ids,
            render(
                context = context,
                title = metadata?.title?.toString(),
                artist = metadata?.artist?.toString(),
                artworkId = id,
                playing = player?.isPlaying == true,
                live = player != null
            )
        )
    }

    /** Same, from the saved queue (used by the provider when no player exists yet); finishes [pendingResult]. */
    fun updateFromSaved(context: Context, pendingResult: BroadcastReceiver.PendingResult?) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            val saved = runCatching { QueueStore.load(context) }.getOrNull()
            val track = saved?.tracks?.getOrNull(saved.index)
            withContext(Dispatchers.Main) {
                runCatching {
                    val manager = AppWidgetManager.getInstance(context) ?: return@runCatching
                    val ids = manager.getAppWidgetIds(ComponentName(context, MusicWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        manager.updateAppWidget(
                            ids,
                            render(
                                context = context,
                                title = track?.title,
                                artist = track?.artist,
                                artworkId = track?.id,
                                playing = false,
                                live = PlayerManager.playerOrNull() != null
                            )
                        )
                    }
                }
                pendingResult?.finish()
            }
        }
    }

    /** A button was tapped: drive the player, or open the app when there is none. */
    fun handleAction(context: Context, action: String?) {
        val player = PlayerManager.playerOrNull()
        if (player == null) {
            runCatching { openAppIntent(context).send() }
            return
        }
        when (action) {
            ACTION_TOGGLE -> PlayerManager.togglePlayPause(context)
            ACTION_NEXT -> player.seekToNextMediaItem()
            ACTION_PREV -> player.seekToPreviousMediaItem()
        }
    }

    private fun openAppIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, REQ_OPEN,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            FLAG
        )

    private fun broadcast(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, requestCode,
            Intent(context, MusicWidgetProvider::class.java).setAction(action),
            FLAG
        )

    private fun render(context: Context, title: String?, artist: String?, artworkId: Long?, playing: Boolean, live: Boolean): RemoteViews {
        val dark = isDark(context)
        val views = RemoteViews(context.packageName, R.layout.music_widget)
        views.setInt(R.id.widget_root, "setBackgroundResource", if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light)
        val primary = if (dark) 0xFFFFFFFF.toInt() else 0xFF111111.toInt()
        val secondary = if (dark) 0xFFB3B3B3.toInt() else 0xFF5C5C5C.toInt()
        views.setTextViewText(R.id.title, title?.takeIf { it.isNotBlank() } ?: context.getString(R.string.widget_nothing_queued))
        views.setTextColor(R.id.title, primary)
        views.setTextViewText(R.id.artist, artist?.takeIf { it.isNotBlank() } ?: "")
        views.setTextColor(R.id.artist, secondary)

        val art: Uri? = artworkId?.takeIf { it != 0L }?.let {
            Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, "$it/albumart")
        }
        if (art != null) views.setImageViewUri(R.id.artwork, art) else views.setImageViewResource(R.id.artwork, noteIcon(dark))
        views.setContentDescription(R.id.artwork, context.getString(R.string.widget_artwork))

        // Two glyph sets: white on the dark widget, near-black on the light one (RemoteViews
        // cannot tint, so the drawables come in both colours).
        views.setImageViewResource(
            R.id.prev,
            if (dark) R.drawable.ic_widget_prev_on_dark else R.drawable.ic_widget_prev_on_light
        )
        views.setImageViewResource(
            R.id.next,
            if (dark) R.drawable.ic_widget_next_on_dark else R.drawable.ic_widget_next_on_light
        )
        views.setImageViewResource(
            R.id.toggle,
            when {
                playing && dark -> R.drawable.ic_widget_pause_on_dark
                playing -> R.drawable.ic_widget_pause_on_light
                dark -> R.drawable.ic_widget_play_on_dark
                else -> R.drawable.ic_widget_play_on_light
            }
        )
        views.setContentDescription(R.id.prev, context.getString(R.string.widget_previous))
        views.setContentDescription(R.id.next, context.getString(R.string.widget_next))
        views.setContentDescription(R.id.toggle, context.getString(if (playing) R.string.widget_pause else R.string.widget_play))

        val open = openAppIntent(context)
        views.setOnClickPendingIntent(R.id.widget_root, open)
        if (live) {
            views.setOnClickPendingIntent(R.id.prev, broadcast(context, ACTION_PREV, REQ_PREV))
            views.setOnClickPendingIntent(R.id.toggle, broadcast(context, ACTION_TOGGLE, REQ_TOGGLE))
            views.setOnClickPendingIntent(R.id.next, broadcast(context, ACTION_NEXT, REQ_NEXT))
        } else {
            // No player in this process yet: a tap opens the app, which restores the queue.
            views.setOnClickPendingIntent(R.id.prev, open)
            views.setOnClickPendingIntent(R.id.toggle, open)
            views.setOnClickPendingIntent(R.id.next, open)
        }
        return views
    }

    private fun noteIcon(dark: Boolean): Int =
        if (dark) R.drawable.ic_widget_note_on_dark else R.drawable.ic_widget_note_on_light

    /** The widget follows the app's theme setting (Settings → Appearance), resolved against the system's night mode. */
    private fun isDark(context: Context): Boolean {
        val stored = runCatching {
            context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).getString("theme", null)
        }.getOrNull()
        return when (stored) {
            "DARK" -> true
            "LIGHT" -> false
            else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

}

/** Receives the widget's button taps and the system's update requests. */
class MusicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        if (PlayerManager.playerOrNull() != null) {
            MusicWidget.update(context)
            pending.finish()
        } else {
            MusicWidget.updateFromSaved(context, pending)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == MusicWidget.ACTION_TOGGLE || action == MusicWidget.ACTION_NEXT || action == MusicWidget.ACTION_PREV) {
            MusicWidget.handleAction(context, action)
            MusicWidget.update(context)
            return
        }
        super.onReceive(context, intent)
    }
}
