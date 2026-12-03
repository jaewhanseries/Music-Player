package com.offlinemusic.player.data.model

import org.json.JSONArray
import org.json.JSONObject

/** How often a song has been played and when it last was. */
data class PlayCount(val count: Int, val lastPlayedMs: Long)

/**
 * The play history behind Home's *Recently played* and *Most played*: track id → [PlayCount].
 * A song counts once each time it actually starts producing sound (not on pause/resume).
 * Kept in SharedPreferences as JSON, capped at [MAX_ENTRIES] songs (the ones played longest
 * ago are dropped first) so the file stays small. Pure — unit-tested on plain ids.
 */
data class PlayHistory(val entries: Map<Long, PlayCount> = emptyMap()) {

    val isEmpty: Boolean get() = entries.isEmpty()

    /** One more play of [trackId] at [nowMs]. */
    fun recorded(trackId: Long, nowMs: Long): PlayHistory {
        val next = LinkedHashMap(entries)
        val previous = next[trackId]
        next[trackId] = PlayCount((previous?.count ?: 0) + 1, nowMs)
        if (next.size > MAX_ENTRIES) {
            val keep = next.entries.sortedByDescending { it.value.lastPlayedMs }.take(MAX_ENTRIES).map { it.key }.toHashSet()
            next.keys.retainAll(keep)
        }
        return PlayHistory(next)
    }

    fun cleared(): PlayHistory = PlayHistory()

    /** The [limit] most recently played of [items], newest first. */
    fun <T> recentlyPlayed(items: List<T>, idOf: (T) -> Long, limit: Int = 10): List<T> =
        items.mapNotNull { item -> entries[idOf(item)]?.let { item to it } }
            .sortedByDescending { it.second.lastPlayedMs }
            .take(limit)
            .map { it.first }

    /** The [limit] most played of [items]; ties go to the more recent one. */
    fun <T> mostPlayed(items: List<T>, idOf: (T) -> Long, limit: Int = 10): List<T> =
        items.mapNotNull { item -> entries[idOf(item)]?.let { item to it } }
            .filter { it.second.count > 0 }
            .sortedWith(compareByDescending<Pair<T, PlayCount>> { it.second.count }.thenByDescending { it.second.lastPlayedMs })
            .take(limit)
            .map { it.first }

    fun encode(): String {
        val history = JSONObject()
        entries.forEach { (id, count) -> history.put(id.toString(), JSONArray(listOf(count.count, count.lastPlayedMs))) }
        return JSONObject().put("v", 1).put("e", history).toString()
    }

    companion object {
        const val MAX_ENTRIES = 2000
        val EMPTY = PlayHistory()

        /** Null for anything that is not our format (so a corrupt file just means "no history"). */
        fun decode(json: String?): PlayHistory? {
            if (json.isNullOrBlank()) return null
            return try {
                val root = JSONObject(json)
                if (root.optInt("v", 0) != 1) return null
                val history = root.optJSONObject("e") ?: return null
                val out = LinkedHashMap<Long, PlayCount>()
                history.keys().forEach { key ->
                    val pair = history.optJSONArray(key) ?: return@forEach
                    val id = key.toLongOrNull() ?: return@forEach
                    val count = pair.optInt(0, 0)
                    val last = pair.optLong(1, 0L)
                    if (count > 0) out[id] = PlayCount(count, last)
                }
                PlayHistory(out)
            } catch (_: Throwable) {
                null
            }
        }
    }
}
