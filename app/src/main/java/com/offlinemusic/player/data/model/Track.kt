package com.offlinemusic.player.data.model

import android.content.ContentUris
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
    val trackNumber: Int = 0
) {
    /** content://media/external/audio/albumart/<albumId> — empty when unknown. */
    val artworkUri: Uri
        get() = if (albumId != 0L) {
            // MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI already ends in
            // "/audio/albums", so this yields
            // content://media/external/audio/albumart/<albumId> once Coil asks
            // the album provider for the art of that album id.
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
