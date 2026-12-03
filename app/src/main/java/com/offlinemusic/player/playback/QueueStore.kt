package com.offlinemusic.player.playback

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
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
 * Written from the player's listener on every queue/state change and every 15 s while playing
 * (position only). Read once at launch through [load], which also drops songs
 * whose file no longer exists.
 *
 * Split so the logic is plain Kotlin and unit-tested on the JVM (`QueueStoreCodecTest`):
 * [encode] / [decode] / [prune] know nothing about Android; [save] / [load] / [Saved] adapt
 * to the player, SharedPreferences, MediaStore and [Track] (which needs a content `Uri`).
 */
object QueueStore {
    private const val PREFS = "queue_state"
    private const val KEY = "queue"
    private const val VERSION = 1
    /** Never persist more than this many items (a queue of thousands would only slow launches down). */
    private const val MAX_ITEMS = 2000

    /** One queued song as stored: MediaStore id + what the UI shows for it. */
    data class Item(
        val id: Long,
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
        val albumId: Long
    )

    /** The persisted state, before any Android type comes into play. */
    data class Snapshot(
        val items: List<Item>,
        val index: Int,
        val positionMs: Long,
        val shuffle: Boolean,
        val repeatMode: Int
    )

    /** A pruned snapshot turned back into [Track]s, ready for the player. */
    data class Saved(
        val tracks: List<Track>,
        val index: Int,
        val positionMs: Long,
        val shuffle: Boolean,
        val repeatMode: Int
    )

    // ---- Android side ---------------------------------------------------------------

    /** Snapshot of [player]'s queue. Main thread only (the player must be accessed there); cheap. */
    fun save(context: Context, player: Player) {
        val editor = prefs(context).edit()
        val snapshot = snapshotOf(player)
        if (snapshot == null) editor.remove(KEY).apply() else editor.putString(KEY, encode(snapshot)).apply()
    }

    /**
     * The saved queue with songs whose file has vanished removed (index remapped accordingly),
     * or null when there is nothing usable. Off the main thread. A failing MediaStore check
     * (e.g. audio permission not granted yet) throws — callers treat that as "nothing to restore
     * for now" and keep the saved state for a later launch.
     */
    suspend fun load(context: Context): Saved? = withContext(Dispatchers.IO) {
        val raw = prefs(context).getString(KEY, null) ?: return@withContext null
        val snapshot = decode(raw) ?: return@withContext null
        val pruned = prune(snapshot, existingAudioIds(context, snapshot.items.map { it.id }))
        if (pruned == null) {
            clear(context)
            return@withContext null
        }
        Saved(
            tracks = pruned.items.map { it.toTrack() },
            index = pruned.index,
            positionMs = pruned.positionMs,
            shuffle = pruned.shuffle,
            repeatMode = pruned.repeatMode
        )
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun Item.toTrack() = Track(
        id = id,
        uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        albumId = albumId,
        // Only the song menu's "Song info" shows these; the library row has them.
        folderPath = "",
        dateAddedSec = 0L,
        mimeType = "",
        sizeBytes = 0L
    )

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

    // ---- Plain Kotlin: player ↔ snapshot ↔ JSON (unit-tested) ------------------------

    /** The player's queue as a [Snapshot], or null when nothing is queued. */
    fun snapshotOf(player: Player): Snapshot? {
        val count = player.mediaItemCount
        if (count == 0) return null
        val items = ArrayList<Item>(minOf(count, MAX_ITEMS))
        var index = player.currentMediaItemIndex
        for (i in 0 until minOf(count, MAX_ITEMS)) {
            val mediaItem = player.getMediaItemAt(i)
            val id = mediaItem.mediaId.toLongOrNull() ?: continue
            val md = mediaItem.mediaMetadata
            if (i == index) index = items.size
            items += Item(
                id = id,
                title = md.title?.toString().orEmpty(),
                artist = md.artist?.toString().orEmpty(),
                album = md.albumTitle?.toString().orEmpty(),
                durationMs = md.durationMs?.takeIf { it > 0 } ?: 0L,
                albumId = md.extras?.getLong(KEY_ALBUM_ID) ?: 0L
            )
        }
        if (items.isEmpty()) return null
        return Snapshot(
            items = items,
            index = index.coerceIn(0, items.lastIndex),
            positionMs = player.currentPosition.coerceAtLeast(0L),
            shuffle = player.shuffleModeEnabled,
            repeatMode = normaliseRepeat(player.repeatMode)
        )
    }

    fun encode(snapshot: Snapshot): String {
        val items = JSONArray()
        snapshot.items.forEach { item ->
            items.put(
                JSONObject()
                    .put("id", item.id)
                    .put("t", item.title)
                    .put("a", item.artist)
                    .put("al", item.album)
                    .put("d", item.durationMs)
                    .put("aid", item.albumId)
            )
        }
        return JSONObject()
            .put("v", VERSION)
            .put("i", snapshot.index)
            .put("p", snapshot.positionMs)
            .put("s", snapshot.shuffle)
            .put("r", snapshot.repeatMode)
            .put("ts", System.currentTimeMillis())
            .put("q", items)
            .toString()
    }

    /** Inverse of [encode]; null for anything that is not a snapshot of a known version. */
    fun decode(raw: String): Snapshot? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (root.optInt("v") != VERSION) return null
        val items = root.optJSONArray("q") ?: return null
        val list = ArrayList<Item>(items.length())
        for (i in 0 until items.length()) {
            val o = runCatching { items.getJSONObject(i) }.getOrNull() ?: continue
            list += Item(
                id = o.optLong("id", -1L),
                title = o.optString("t"),
                artist = o.optString("a"),
                album = o.optString("al"),
                durationMs = o.optLong("d").coerceAtLeast(0L),
                albumId = o.optLong("aid")
            )
        }
        list.removeAll { it.id < 0 }
        if (list.isEmpty()) return null
        return Snapshot(
            items = list,
            index = root.optInt("i").coerceIn(0, list.lastIndex),
            positionMs = root.optLong("p").coerceAtLeast(0L),
            shuffle = root.optBoolean("s"),
            repeatMode = normaliseRepeat(root.optInt("r"))
        )
    }

    /**
     * [snapshot] without the songs whose id is not in [existingIds]; the index keeps pointing at
     * the same song (or the one that took its place). Null when nothing is left.
     */
    fun prune(snapshot: Snapshot, existingIds: Set<Long>): Snapshot? {
        val currentId = snapshot.items.getOrNull(snapshot.index)?.id
        val kept = snapshot.items.filter { it.id in existingIds }
        if (kept.isEmpty()) return null
        val index = (kept.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: snapshot.index)
            .coerceIn(0, kept.lastIndex)
        return snapshot.copy(items = kept, index = index)
    }

    /** Only the two repeat modes the UI can set survive; anything else is OFF. */
    private fun normaliseRepeat(mode: Int): Int =
        if (mode == Player.REPEAT_MODE_ONE || mode == Player.REPEAT_MODE_ALL) mode else Player.REPEAT_MODE_OFF

    /** Key of the album id in [androidx.media3.common.MediaMetadata] extras (see Track.toMediaItem). */
    const val KEY_ALBUM_ID = "albumId"
}
