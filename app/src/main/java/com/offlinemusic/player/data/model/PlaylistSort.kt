package com.offlinemusic.player.data.model

import java.util.Locale

/**
 * How a playlist orders its songs — stored per playlist in `playlists.sortMode`.
 *
 * - [TITLE]: automatic. The playlist is always A→Z by title; a song added later lands in its
 *   alphabetical slot, so the list stays sorted as it grows (dragging is off).
 * - [ARTIST]: automatic too, but A→Z by artist; songs of the same artist are A→Z by title.
 * - [CUSTOM]: the user's own order, changed by touch-and-hold dragging.
 */
enum class PlaylistSort(val stored: String, val label: String) {
    TITLE("TITLE", "Title"),
    ARTIST("ARTIST", "Artist"),
    CUSTOM("CUSTOM", "Custom order");

    /** Whether the playlist keeps an automatic order ([TITLE] / [ARTIST]) rather than the user's own. */
    val isAutomatic: Boolean get() = this != CUSTOM

    /** The automatic order this sort stands for, or null for [CUSTOM] (the stored positions count). */
    fun automaticOrder(): Comparator<Track>? = when (this) {
        TITLE -> byTitle()
        ARTIST -> byArtist()
        CUSTOM -> null
    }

    companion object {
        fun from(stored: String?): PlaylistSort = entries.firstOrNull { it.stored == stored } ?: TITLE

        /** Case-insensitive title, artist as the tie-break. */
        fun byTitle(): Comparator<Track> = byTitle({ it.title }, { it.artist })

        /** The same ordering for anything that has a title and an artist (unit-tested on plain pairs). */
        fun <T> byTitle(titleOf: (T) -> String, artistOf: (T) -> String): Comparator<T> =
            compareBy({ titleKey(titleOf(it)) }, { artistOf(it).lowercase(Locale.ROOT) })

        /** Artist A→Z with the same key as titles (case and leading punctuation ignored), then title. */
        fun byArtist(): Comparator<Track> = byArtist({ it.artist }, { it.title })

        /** The same ordering for anything that has an artist and a title (unit-tested on plain pairs). */
        fun <T> byArtist(artistOf: (T) -> String, titleOf: (T) -> String): Comparator<T> =
            compareBy({ titleKey(artistOf(it)) }, { titleKey(titleOf(it)) })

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
