package com.offlinemusic.player.data.model

import android.net.Uri

/**
 * One album, derived from the scanned tracks (grouped by MediaStore `ALBUM_ID`) — no Room
 * table needed, the library lives in MediaStore. [tracks] is already in album order.
 */
data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val tracks: List<Track>
) {
    /** A track to take the cover art from (prefers one that actually has art); null when empty. */
    val coverTrack: Track? get() = tracks.firstOrNull { it.artworkUri != Uri.EMPTY } ?: tracks.firstOrNull()

    val durationMs: Long get() = tracks.sumOf { it.durationMs }

    val isVariousArtists: Boolean get() = artist == VARIOUS_ARTISTS

    companion object {
        const val VARIOUS_ARTISTS = "Various Artists"

        /** Groups [tracks] (all sharing one album id) into an [Album], in track order. */
        fun from(id: Long, tracks: List<Track>, artistOverride: String? = null): Album {
            val ordered = tracks.sortedWith(compareBy({ it.trackNumber }, { it.title.lowercase() }))
            val distinctArtists = tracks.map { it.artist }.distinct()
            return Album(
                id = id,
                title = tracks.first().album,
                artist = artistOverride ?: if (distinctArtists.size == 1) distinctArtists.first() else VARIOUS_ARTISTS,
                tracks = ordered
            )
        }
    }
}

/** One artist: every track carrying that artist tag, plus the albums they come from. */
data class Artist(
    val name: String,
    val tracks: List<Track>,
    val albums: List<Album>
) {
    val coverTrack: Track? get() = albums.firstNotNullOfOrNull { it.coverTrack }

    val durationMs: Long get() = tracks.sumOf { it.durationMs }
}
