package com.offlinemusic.player.data.model

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore

/**
 * One audio file discovered via MediaStore.
 * [id] is MediaStore.Audio.Media._ID — stable across rescans for the same
 * file, which is what Room playlists reference.
 */
data class Track(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val albumId: Long,
    val folderPath: String,
    val dateAddedSec: Long,
    val mimeType: String,
    val sizeBytes: Long,
    /** Track number from the file's tags (0 when unknown) — used to order album tracks. */
    val trackNumber: Int = 0,
    /** MediaStore DATA column: the file's absolute path ("" when not readable); used by .m3u matching. */
    val dataPath: String = ""
) {
    /**
     * This file's OWN picture: MediaStore's per-file artwork thumbnail
     * `content://media/external/audio/media/<id>/albumart`, generated from the picture stored in
     * the file's tags (ID3 APIC / MP4 covr / FLAC PICTURE) and cached on disk by MediaStore.
     * Empty only for an unknown id.
     */
    val artworkUri: Uri
        get() = if (id != 0L) {
            ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                .buildUpon()
                .appendPath("albumart")
                .build()
        } else {
            Uri.EMPTY
        }

    /**
     * The ALBUM's picture: `content://media/external/audio/albumart/<albumId>`. MediaStore
     * answers this with the embedded picture of the *first* file it filed under that album id —
     * and it groups by album tag plus folder (or album-artist tag), so unrelated songs that share
     * a folder and an album tag all get that one picture. Used only when [artworkUri] has nothing.
     */
    val albumArtworkUri: Uri
        get() = if (albumId != 0L) {
            ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, albumId)
        } else {
            Uri.EMPTY
        }

    val durationLabel: String get() = formatDuration(durationMs)
}

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "Unknown size"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1 -> "%.2f GB".format(gb)
        mb >= 1 -> "%.1f MB".format(mb)
        kb >= 1 -> "%.0f KB".format(kb)
        else -> "$bytes B"
    }
}

/**
 * Whether the audio file at [uri] carries its own embedded picture. Null when the file could not
 * be read. Reads only the tags (no audio decoded).
 */
fun hasEmbeddedPicture(context: Context, uri: Uri): Boolean? {
    if (uri == Uri.EMPTY) return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        (retriever.embeddedPicture?.size ?: 0) > 0
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}
