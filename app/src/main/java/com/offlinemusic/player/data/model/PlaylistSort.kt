package com.offlinemusic.player.data.model

import java.util.Locale

/**
 * How a playlist orders its songs — stored per playlist in `playlists.sortMode`.
 *
 * - [TITLE]: automatic. The playlist is always A→Z by title; a song added later lands in its
 *   alphabetical slot, so the list stays sorted as it grows (dragging is off).
 * - [CUSTOM]: the user's own order, changed by touch-and-hold dragging.
 */
enum class PlaylistSort(val stored: String, val label: String) {
    TITLE("TITLE", "Title"),
    CUSTOM("CUSTOM", "Custom order");

    companion object {
        fun from(stored: String?): PlaylistSort = entries.firstOrNull { it.stored == stored } ?: TITLE

        /** Case-insensitive title, artist as the tie-break. */
        fun byTitle(): Comparator<Track> =
            compareBy({ titleKey(it.title) }, { it.artist.lowercase(Locale.ROOT) })

        /** Lower-cased title with leading quotes/brackets/punctuation ignored ("'Till" sorts with "Till"). */
        fun titleKey(title: String): String =
            title.lowercase(Locale.ROOT).trimStart { !it.isLetterOrDigit() }
    }
}
