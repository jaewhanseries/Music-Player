package com.offlinemusic.player.playback

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import androidx.media3.common.C
import androidx.media3.common.Player
import com.offlinemusic.player.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Remembers the queue between process lifetimes, so the app can offer "resume where you left
 * off" after it was killed (swiped away while paused, crash, low-memory kill, reboot).
 *
 * What is stored: the queue as MediaStore track ids plus the tags the player already carries in
 * each `MediaItem` (title / artist / album / duration / album id), the current index and
 * position, shuffle and repeat mode — one JSON string in SharedPreferences (`queue_state`).
 * Nothing else: the audio files themselves are the library, so nothing is copied.
 *
 * Written from the player's listener on every queue/state change and every [SAVE_EVERY_MS] while
 * playing (position only). Read once at launch through [load], which also drops songs whose file
 * no longer exists.
 */
object QueueStore {
    private const val PREFS = "queue_state"
    private const val KEY = "queue"
    private const val VERSION = 1
    /** Never persist more than this many items (a queue of thousands would only slow launches down). */
    private const val MAX_ITEMS = 2000

    data class Saved(
        val tracks: List<Track>,
        val index: Int,
        val positionMs: Long,
        val shuffle: Boolean,
        val repeatMode: Int
    )

    /** Snapshot of [player]'s queue. Main thread only (the player must be accessed there); cheap. */
    fun save(context: Context, player: Player) {
        val count = player.mediaItemCount
        val editor = prefs(context).edit()
        if (count == 0) {
            editor.remove(KEY).apply()
            return
        }
        val items = JSONArray()
        var index = player.currentMediaItemIndex
        var kept = 0
        for (i in 0 until minOf(count, MAX_ITEMS)) {
            val item = player.getMediaItemAt(i)
            val id = item.mediaId.toLongOrNull() ?: continue
            val md = item.mediaMetadata
            items.put(
                JSONObject()
                    .put("id", id)
                    .put("t", md.title?.toString().orEmpty())
                    .put("a", md.artist?.toString().orEmpty())
                    .put("al", md.albumTitle?.toString().orEmpty())
                    .put("d", if (md.durationMs == C.TIME_UNSET) 0L else md.durationMs)
                    .put("aid", md.extras?.getLong(KEY_ALBUM_ID) ?: 0L)
            )
            if (i == index) index = kept
            kept++
        }
        val root = JSONObject()
            .put("v", VERSION)
            .put("i", index.coerceIn(0, (kept - 1).coerceAtLeast(0)))
            .put("p", player.currentPosition.coerceAtLeast(0L))
            .put("s", player.shuffleModeEnabled)
            .put("r", player.repeatMode)
            .put("ts", System.currentTimeMillis())
            .put("q", items)
        editor.putString(KEY, root.toString()).apply()
    }

    /**
     * The saved queue with songs whose file has vanished removed (index remapped accordingly),
     * or null when there is nothing usable. Off the main thread. A failing MediaStore check
     * (e.g. audio permission not granted yet) throws — callers treat that as "nothing to restore
     * for now" and keep the saved state for a later launch.
     */
    suspend fun load(context: Context): Saved? = withContext(Dispatchers.IO) {
        val raw = prefs(context).getString(KEY, null) ?: return@withContext null
        val saved = runCatching { parse(raw) }.getOrNull() ?: return@withContext null
        if (saved.tracks.isEmpty()) {
            clear(context)
            return@withContext null
        }
        val existing = existingAudioIds(context, saved.tracks.map { it.id })
        val currentId = saved.tracks.getOrNull(saved.index)?.id
        val kept = saved.tracks.filter { it.id in existing }
        if (kept.isEmpty()) {
            clear(context)
            return@withContext null
        }
        val index = (kept.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: saved.index)
            .coerceIn(0, kept.lastIndex)
        Saved(kept, index, saved.positionMs, saved.shuffle, saved.repeatMode)
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun parse(raw: String): Saved? {
        val root = JSONObject(raw)
        if (root.optInt("v") != VERSION) return null
        val items = root.optJSONArray("q") ?: return null
        val tracks = ArrayList<Track>(items.length())
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            val id = o.getLong("id")
            tracks += Track(
                id = id,
                uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                title = o.optString("t").ifBlank { "Unknown Title" },
                artist = o.optString("a").ifBlank { "Unknown Artist" },
                album = o.optString("al").ifBlank { "Unknown Album" },
                durationMs = o.optLong("d").coerceAtLeast(0L),
                albumId = o.optLong("aid"),
                // Only the song menu's "Song info" shows these; the library row has them.
                folderPath = "",
                dateAddedSec = 0L,
                mimeType = "",
                sizeBytes = 0L
            )
        }
        return Saved(
            tracks = tracks,
            index = root.optInt("i").coerceIn(0, (tracks.size - 1).coerceAtLeast(0)),
            positionMs = root.optLong("p").coerceAtLeast(0L),
            shuffle = root.optBoolean("s"),
            repeatMode = root.optInt("r").let {
                if (it == Player.REPEAT_MODE_ONE || it == Player.REPEAT_MODE_ALL) it else Player.REPEAT_MODE_OFF
            }
        )
    }

    /** Ids among [ids] that MediaStore still knows (one `IN (…)` query per 400 ids). */
    private fun existingAudioIds(context: Context, ids: List<Long>): Set<Long> {
        if (ids.isEmpty()) return emptySet()
        val resolver = context.contentResolver
        val found = HashSet<Long>(ids.size)
        for (chunk in ids.distinct().chunked(400)) {
            val cursor = resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Audio.Media._ID),
                "${MediaStore.Audio.Media._ID} IN (${chunk.joinToString(",")})",
                null,
                null
            ) ?: throw IllegalStateException("MediaStore query returned no cursor")
            cursor.use { while (it.moveToNext()) found += it.getLong(0) }
        }
        return found
    }

    /** Key of the album id in [androidx.media3.common.MediaMetadata] extras (see Track.toMediaItem). */
    const val KEY_ALBUM_ID = "albumId"
}
