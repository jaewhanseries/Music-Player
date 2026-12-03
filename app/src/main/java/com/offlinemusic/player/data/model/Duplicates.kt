package com.offlinemusic.player.data.model

/** Two files count as the same recording when their lengths differ by no more than this. */
const val DUPLICATE_TOLERANCE_MS = 2_000L

/**
 * Copies of one song: same title and artist (case and leading quotes/punctuation ignored) and
 * the same length within [DUPLICATE_TOLERANCE_MS]. [copies] is ordered by file size, largest
 * first — the one to keep. Pure — unit-tested on plain records.
 */
data class DuplicateGroup<T>(
    val title: String,
    val artist: String,
    val copies: List<T>
)

/**
 * Finds every group of two or more copies of a song in [items]. Songs are bucketed by
 * normalised title + artist, then within a bucket by length (neighbouring lengths within the
 * tolerance belong together, so a 3:00 radio edit and a 4:30 album version stay apart).
 * Groups come out A→Z by title.
 */
fun <T> findDuplicates(
    items: List<T>,
    titleOf: (T) -> String,
    artistOf: (T) -> String,
    durationOf: (T) -> Long,
    sizeOf: (T) -> Long,
    toleranceMs: Long = DUPLICATE_TOLERANCE_MS
): List<DuplicateGroup<T>> {
    val byKey = items.groupBy { PlaylistSort.matchKey(titleOf(it)) to PlaylistSort.matchKey(artistOf(it)) }
    return byKey.values
        .filter { it.size > 1 }
        .flatMap { bucket ->
            val clusters = mutableListOf<List<T>>()
            var current = mutableListOf<T>()
            for (item in bucket.sortedBy { durationOf(it) }) {
                if (current.isNotEmpty() && durationOf(item) - durationOf(current.last()) > toleranceMs) {
                    clusters += current
                    current = mutableListOf()
                }
                current += item
            }
            clusters += current
            clusters.filter { it.size > 1 }.map { copies ->
                val ordered = copies.sortedByDescending { sizeOf(it) }
                DuplicateGroup(titleOf(ordered.first()), artistOf(ordered.first()), ordered)
            }
        }
        .sortedWith(compareBy({ it.title.lowercase() }, { it.artist.lowercase() }))
}

/** Approximate audio bitrate in kbit/s from file size and length (0 when the length is unknown). */
fun bitrateKbps(sizeBytes: Long, durationMs: Long): Int =
    if (durationMs <= 0L) 0 else ((sizeBytes * 8L) / durationMs).toInt()
