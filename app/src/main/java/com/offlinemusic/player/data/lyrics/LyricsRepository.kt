package com.offlinemusic.player.data.lyrics

import android.content.Context
import com.offlinemusic.player.data.db.AppDatabase
import com.offlinemusic.player.data.db.LyricsDao
import com.offlinemusic.player.data.db.LyricsEntity
import com.offlinemusic.player.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

/** One timed line of synced lyrics. */
data class LyricLine(val timeMs: Long, val text: String)

/** Outcome of asking the lyrics service about one song. */
sealed interface LyricsLookup {
    class Found(val plainLyrics: String?, val syncedLyrics: String?, val instrumental: Boolean) : LyricsLookup
    object NotFound : LyricsLookup
    /** The service couldn't be reached (offline, timeout, busy). Nothing is cached, so a later attempt tries again. */
    class Unavailable(val reason: String) : LyricsLookup
}

/** The cached row (if any) together with how it was obtained. */
class LyricsResult(val entity: LyricsEntity?, val lookup: LyricsLookup)

/** Raw HTTP-level outcome of one request. */
private sealed interface Record {
    class Found(val body: String) : Record
    object NotFound : Record
    class Error(val reason: String, val retryAfterSec: Int?) : Record
}

private class Response(val code: Int, val body: String, val retryAfterSec: Int?)

/**
 * Lyrics for the library: looked up once on LRCLIB (https://lrclib.net — free, no key, no
 * account) and stored in Room, after which they display with no connection at all.
 *
 * Matching follows the service's own advice: the exact lookup with artist, album and
 * duration first (it only accepts a match within ±2 s of the file's length), then a keyword
 * search from which the hit closest in length wins. Titles from ripped videos
 * ("Song (Official Video)") and "Artist - Song" titles with an empty artist tag are
 * normalised before asking.
 */
class LyricsRepository(context: Context) {
    private val dao: LyricsDao = AppDatabase.create(context).lyricsDao()

    fun observe(trackId: Long): Flow<LyricsEntity?> = dao.observe(trackId)

    suspend fun cached(trackId: Long): LyricsEntity? = dao.get(trackId)

    suspend fun lookedUpTrackIds(): List<Long> = dao.lookedUpTrackIds()

    /**
     * Every cached lyric as parsed lines, keyed by track id — the in-memory index the
     * smart search's "In Lyrics" filter matches phrases against. Synced lyrics win over
     * plain text (same precedence the lyrics screen uses); songs with no text are absent.
     */
    /** Settings → "Clear lyrics cache": wipes every stored lookup (found or not). */
    suspend fun clearCache() = dao.deleteAll()

    suspend fun cachedLinesById(): Map<Long, List<String>> = withContext(Dispatchers.IO) {
        dao.allWithText().mapNotNull { entity ->
            val lines = entity.syncedLyrics?.let { runCatching { parseLrc(it) }.getOrNull() }
                ?.map { it.text }
                ?.filter { it.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
                ?: entity.plainLyrics?.let { plainLines(it) }
                ?: return@mapNotNull null
            entity.trackId to lines
        }.toMap()
    }

    /**
     * Cached lyrics for [track], or a fresh lookup when there are none (or [force]).
     * Only definite answers are stored: a song the service doesn't know is remembered as
     * "not found" so it isn't asked for again on every play, while a failed connection
     * stores nothing so the next attempt simply tries again.
     */
    suspend fun getOrFetch(track: Track, force: Boolean = false): LyricsResult {
        val cached = if (force) null else dao.get(track.id)
        if (cached != null) {
            val lookup = if (cached.notFound) {
                LyricsLookup.NotFound
            } else {
                LyricsLookup.Found(cached.plainLyrics, cached.syncedLyrics, cached.instrumental)
            }
            return LyricsResult(cached, lookup)
        }

        val lookup = withContext(Dispatchers.IO) { lookup(track) }
        val entity = when (lookup) {
            is LyricsLookup.Found -> LyricsEntity(
                trackId = track.id,
                plainLyrics = lookup.plainLyrics,
                syncedLyrics = lookup.syncedLyrics,
                instrumental = lookup.instrumental,
                notFound = false,
                source = SOURCE,
                fetchedAt = System.currentTimeMillis()
            )
            LyricsLookup.NotFound -> LyricsEntity(
                trackId = track.id,
                plainLyrics = null,
                syncedLyrics = null,
                instrumental = false,
                notFound = true,
                source = SOURCE,
                fetchedAt = System.currentTimeMillis()
            )
            is LyricsLookup.Unavailable -> null
        }
        if (entity != null) dao.upsert(entity)
        return LyricsResult(entity, lookup)
    }

    // ---- lookup -----------------------------------------------------------------

    private suspend fun lookup(track: Track): LyricsLookup {
        val (artist, title) = splitArtistTitle(track)
        val durationSec = (track.durationMs / 1000).toInt().takeIf { it in 1..3600 }
        val album = track.album.trim().takeIf { it.isNotEmpty() && !it.startsWith("<unknown") }

        if (artist.isNotBlank()) {
            // Exact lookup with the cleaned title, then with the raw one.
            val candidates = linkedSetOf(cleanTitle(title), title).filter { it.isNotBlank() }
            for (candidate in candidates) {
                when (val record = withRetry { getRecord(artist, candidate, album, durationSec) }) {
                    is Record.Found -> {
                        val json = parseObject(record.body) ?: return LyricsLookup.Unavailable("unexpected response")
                        return foundFrom(json)
                    }
                    Record.NotFound -> Unit
                    is Record.Error -> return LyricsLookup.Unavailable(record.reason)
                }
            }
        }

        // Fallback: keyword search; the hit closest in length to the file wins.
        val query = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ")
        return when (val record = withRetry { searchRecords(query) }) {
            is Record.Found -> {
                val best = pickBest(record.body, durationSec) ?: return LyricsLookup.NotFound
                foundFrom(best)
            }
            Record.NotFound -> LyricsLookup.NotFound
            is Record.Error -> LyricsLookup.Unavailable(record.reason)
        }
    }

    private fun getRecord(artist: String, title: String, album: String?, durationSec: Int?): Record {
        val params = buildString {
            append("track_name=").append(encode(title))
            append("&artist_name=").append(encode(artist))
            if (album != null) append("&album_name=").append(encode(album))
            if (durationSec != null) append("&duration=").append(durationSec)
        }
        val response = httpGet("$BASE_URL/api/get?$params") ?: return Record.Error(OFFLINE, null)
        return when (response.code) {
            404 -> Record.NotFound
            429, 503 -> Record.Error("rate limited", response.retryAfterSec)
            in 200..299 -> Record.Found(response.body)
            else -> Record.Error("HTTP ${response.code}", null)
        }
    }

    private fun searchRecords(query: String): Record {
        val response = httpGet("$BASE_URL/api/search?q=${encode(query)}") ?: return Record.Error(OFFLINE, null)
        return when (response.code) {
            429, 503 -> Record.Error("rate limited", response.retryAfterSec)
            in 200..299 -> Record.Found(response.body)
            else -> Record.Error("HTTP ${response.code}", null)
        }
    }

    /** Honours the service's Retry-After once on 429/503; every other outcome is returned as is. */
    private suspend fun withRetry(request: () -> Record): Record {
        val first = request()
        val retryAfter = (first as? Record.Error)?.retryAfterSec ?: return first
        if (retryAfter !in 0..MAX_RETRY_AFTER_SEC) return first
        delay(retryAfter * 1_000L + 400L)
        return request()
    }

    /** One GET; null when the service can't be reached at all (offline, timeout, DNS). */
    private fun httpGet(url: String): Response? {
        var connection: HttpURLConnection? = null
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            connection = conn
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            Response(code, body, conn.getHeaderField("Retry-After")?.trim()?.toIntOrNull())
        } catch (e: Exception) {
            // Offline, timeout, DNS, a bad URL or a non-HTTP connection: all mean "unavailable".
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseObject(body: String): JSONObject? = try {
        JSONObject(body)
    } catch (e: JSONException) {
        null
    }

    private fun foundFrom(json: JSONObject): LyricsLookup {
        val plain = lyricField(json, "plainLyrics")
        val synced = lyricField(json, "syncedLyrics")
        val instrumental = json.optBoolean("instrumental", false) || (plain == null && synced == null)
        return LyricsLookup.Found(plain, synced, instrumental)
    }

    /** optString() renders a JSON null as the text "null", so nulls are checked explicitly. */
    private fun lyricField(json: JSONObject, name: String): String? =
        if (json.isNull(name)) null else json.optString(name).trim().ifBlank { null }

    /** From search results (closest first in length, timed lyrics preferred), or null if none is close enough. */
    private fun pickBest(body: String, durationSec: Int?): JSONObject? {
        val array = try {
            JSONArray(body)
        } catch (e: JSONException) {
            return null
        }
        val candidates = (0 until array.length())
            .mapNotNull { array.optJSONObject(it) }
            .filter { !it.isNull("plainLyrics") || !it.isNull("syncedLyrics") }
            .filter { item ->
                val remote = item.optInt("duration", -1)
                durationSec == null || remote <= 0 || abs(remote - durationSec) <= MAX_DURATION_DELTA_SEC
            }
        return candidates.minWithOrNull(
            compareBy<JSONObject> { item ->
                val remote = item.optInt("duration", -1)
                if (durationSec != null && remote > 0) abs(remote - durationSec) else 0
            }.thenBy { if (it.isNull("syncedLyrics")) 1 else 0 }
        )
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    companion object {
        private const val BASE_URL = "https://lrclib.net"
        private const val SOURCE = "lrclib"
        private const val USER_AGENT = "Music (Android; https://github.com/jaewhanseries/Offline-music)"
        private const val TIMEOUT_MS = 10_000
        private const val OFFLINE = "offline"
        private const val MAX_DURATION_DELTA_SEC = 5
        private const val MAX_RETRY_AFTER_SEC = 30
    }
}

// ---- title normalisation --------------------------------------------------------

/** Bracketed junk from ripped videos: "(Official Video)", "[Lyrics]", "(Remastered 2011)", "(HD)"… */
private val JUNK_BRACKETS = Regex(
    """\s*[(\[][^\])]*\b(official|lyrics?|videos?|audios?|visuali[sz]er|hd|hq|4k|mv|m/v|music video|lyric video|remaster(?:ed)?(?:\s*\d{4})?)\b[^\])]*[)\]]""",
    RegexOption.IGNORE_CASE
)
private val LEADING_TRACK_NUMBER = Regex("""^\s*\d{1,3}\s*[.\-)]\s*""")
private val MULTI_SPACE = Regex("""\s{2,}""")

/** "Song (Official Video)" → "Song"; also drops a leading "01 - " track number. */
internal fun cleanTitle(title: String): String {
    val cleaned = LEADING_TRACK_NUMBER.replace(JUNK_BRACKETS.replace(title, " "), "")
    return MULTI_SPACE.replace(cleaned, " ").trim(' ', '-', ',', '.')
}

/**
 * Artist and title to search for. Files ripped as "Artist - Song" with an empty artist tag
 * are split; a title that repeats the artist ("Artist - Song" with artist "Artist") loses
 * the prefix.
 */
internal fun splitArtistTitle(track: Track): Pair<String, String> {
    val rawArtist = track.artist.trim()
    var artist = rawArtist
    var title = cleanTitle(track.title.trim())
    val artistUnknown = artist.isEmpty() || artist.equals("<unknown>", ignoreCase = true) ||
        artist.equals("unknown", ignoreCase = true) || artist.equals("unknown artist", ignoreCase = true)
    val dash = title.indexOf(" - ")
    if (dash > 0) {
        val left = title.substring(0, dash).trim()
        val right = title.substring(dash + 3).trim()
        if (right.isNotEmpty()) {
            if (artistUnknown) {
                artist = left
                title = right
            } else if (left.equals(artist, ignoreCase = true)) {
                title = right
            }
        }
    }
    return artist to title
}

// ---- LRC -----------------------------------------------------------------------

private val LRC_TIMESTAMP = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

/**
 * Parses LRC text into timed lines sorted by time. Lines carrying only a timestamp (used
 * for gaps) are dropped. "[mm:ss]", "[mm:ss.x]", "[mm:ss.xx]" and "[mm:ss.xxx]" all work.
 */
fun parseLrc(raw: String): List<LyricLine> {
    val result = mutableListOf<LyricLine>()
    for (line in raw.lines()) {
        val stamps = LRC_TIMESTAMP.findAll(line).toList()
        if (stamps.isEmpty()) continue
        val text = line.substring(stamps.last().range.last + 1).trim()
        if (text.isEmpty()) continue
        for (stamp in stamps) {
            val minutes = stamp.groupValues[1].toLongOrNull() ?: continue
            val seconds = stamp.groupValues[2].toLongOrNull() ?: continue
            val fraction = stamp.groupValues[3]
            val millis = when (fraction.length) {
                1 -> fraction.toInt() * 100
                2 -> fraction.toInt() * 10
                3 -> fraction.toInt()
                else -> 0
            }
            result += LyricLine(minutes * 60_000 + seconds * 1_000 + millis, text)
        }
    }
    return result.sortedBy { it.timeMs }
}

/** Non-empty lines of unsynced lyrics. */
fun plainLines(raw: String): List<String> = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
