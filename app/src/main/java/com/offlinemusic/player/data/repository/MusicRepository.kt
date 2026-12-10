package com.offlinemusic.player.data.repository

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.offlinemusic.player.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Automatic local music scanner.
 *
 * Queries MediaStore.Audio.Media.EXTERNAL_CONTENT_URI with IS_MUSIC != 0,
 * which surfaces .mp3 / .m4a / .flac / .wav / .ogg (and .opus/.aac) files
 * from Music/, Download/ and every other folder on the device — no manual
 * folder picking needed. Re-running [loadTracks] is a rescan: new files
 * appear, deleted files disappear, Room playlists are untouched because
 * they only store MediaStore track IDs.
 */
class MusicRepository(private val context: Context) {

    private val supportedExtensions = setOf(
        ".mp3", ".m4a", ".flac", ".wav", ".ogg", ".opus", ".aac"
    )

    suspend fun loadTracks(): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.TRACK
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        context.contentResolver.query(collection, projection, selection, null, sortOrder)
            ?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val relativePathCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val dataPath = if (!cursor.isNull(dataCol)) cursor.getString(dataCol) ?: "" else ""
                    // Extension guard so ringtones / voice memos with IS_MUSIC=1
                    // but unsupported containers are skipped.
                    val lowerPath = dataPath.lowercase()
                    val hasSupportedExt = supportedExtensions.any { lowerPath.endsWith(it) }
                    if (!hasSupportedExt && dataPath.isNotEmpty()) continue

                    val folder = when {
                        dataPath.isNotEmpty() -> dataPath.substringBeforeLast('/', "")
                        !cursor.isNull(relativePathCol) -> cursor.getString(relativePathCol) ?: ""
                        else -> ""
                    }
                    val uri = ContentUris.withAppendedId(collection, id)
                    // MediaStore reports a missing tag as the literal string "<unknown>"
                    // (not null/blank), so a plain isNotBlank check lets it straight into
                    // the lists. Normalise it here, at the source, to the friendly fallback.
                    fun cleanTag(value: String?, fallback: String): String {
                        val v = value?.trim().orEmpty()
                        return if (v.isEmpty() || v.equals("<unknown>", ignoreCase = true)) fallback else v
                    }
                    tracks += Track(
                        id = id,
                        uri = uri,
                        title = cleanTag(
                            cursor.getString(titleCol)
                                ?: cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)),
                            "Unknown Title"
                        ),
                        artist = cleanTag(cursor.getString(artistCol), "Unknown Artist"),
                        album = cleanTag(cursor.getString(albumCol), "Unknown Album"),
                        durationMs = cursor.getLong(durationCol),
                        albumId = cursor.getLong(albumIdCol),
                        folderPath = folder,
                        dateAddedSec = cursor.getLong(dateAddedCol),
                        mimeType = cursor.getString(mimeCol) ?: "",
                        sizeBytes = cursor.getLong(sizeCol),
                        // Tags store "disc * 1000 + track"; keep just the track number.
                        trackNumber = (if (cursor.isNull(trackCol)) 0 else cursor.getInt(trackCol)) % 1000,
                        dataPath = dataPath
                    )
                }
            }
        tracks
    }
}
