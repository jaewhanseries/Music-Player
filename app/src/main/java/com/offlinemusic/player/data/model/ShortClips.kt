package com.offlinemusic.player.data.model

/** Anything shorter than this is a "short clip" (Settings → Library → Hide short clips). */
const val SHORT_CLIP_MS = 60_000L

/**
 * Drops every item shorter than [minDurationMs]; the list itself when [minDurationMs] is 0.
 * Pure — unit-tested on plain pairs.
 */
fun <T> withoutShortClips(items: List<T>, minDurationMs: Long, durationOf: (T) -> Long): List<T> =
    if (minDurationMs <= 0L) items else items.filter { durationOf(it) >= minDurationMs }

/** How many of [items] are shorter than [minDurationMs]. */
fun <T> shortClipCount(items: List<T>, minDurationMs: Long, durationOf: (T) -> Long): Int =
    if (minDurationMs <= 0L) 0 else items.count { durationOf(it) < minDurationMs }
