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
        fun byTitle(): Comparator<Track> = byTitle({ it.title }, { it.artist })

        /** The same ordering for anything that has a title and an artist (unit-tested on plain pairs). */
        fun <T> byTitle(titleOf: (T) -> String, artistOf: (T) -> String): Comparator<T> =
            compareBy({ titleKey(titleOf(it)) }, { artistOf(it).lowercase(Locale.ROOT) })

        /** Lower-cased title with leading quotes/brackets/punctuation ignored ("'Till" sorts with "Till"). */
        fun titleKey(title: String): String =
            title.lowercase(Locale.ROOT).trimStart { !it.isLetterOrDigit() }

        /**
         * Key for deciding whether two titles (or artists) name the same thing — duplicates and
         * playlist import: like [titleKey], but punctuation and spaces are ignored on both sides
         * and runs of whitespace collapse, so `"Levitating "` and `Levitating` match. Only for
         * matching, never for ordering (the Library tab keeps [titleKey]).
         */
        fun matchKey(text: String): String =
            text.lowercase(Locale.ROOT).trim { !it.isLetterOrDigit() }.replace(Regex("\\s+"), " ")
    }
}
