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
import java.text.Normalizer
import java.util.Locale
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
 * Matching tries exact metadata first, then progressively broader title/keyword searches.
 * Ripped video labels, remix/version suffixes, featured credits and "Artist - Song" titles
 * with an empty artist tag are normalized before asking. Search results are ranked by title
 * and artist agreement; duration is a preference rather than a hard rejection because edits,
 * remixes and tagged file lengths often differ from the database entry.
 */
class LyricsRepository(context: Context) {
    private val dao: LyricsDao = AppDatabase.create(context).lyricsDao()

    fun observe(trackId: Long): Flow<LyricsEntity?> = dao.observe(trackId)

    suspend fun cached(trackId: Long): LyricsEntity? = dao.get(trackId)

    suspend fun lookedUpTrackIds(): List<Long> = dao.lookedUpTrackIds()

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

        // Try alternate title spellings when tags contain video labels, track numbers or credits.
        val candidates = lyricTitleCandidates(track.title, title)
        if (artist.isNotBlank()) {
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

        // Search title variants with artist tags first, then title-only. The latter helps
        // when MediaStore has an unknown/wrong artist; it still needs a strong title match.
        val searchTitles = candidates.ifEmpty { listOf(title) }.take(MAX_TITLE_CANDIDATES)
        val queries = buildList {
            searchTitles.take(MAX_SEARCH_TITLE_VARIANTS).forEach { candidate ->
                if (artist.isNotBlank()) add(listOf(artist, candidate).joinToString(" "))
                add(candidate)
            }
        }.distinctBy(::normalizeForMatch)

        for (query in queries) {
            val requestedTitle = searchTitles.firstOrNull { normalizeForMatch(query).endsWith(normalizeForMatch(it)) }
                ?: searchTitles.first()
            val queryIncludesArtist = artist.isNotBlank() && normalizeForMatch(query) != normalizeForMatch(requestedTitle)
            when (val record = withRetry { searchRecords(query) }) {
                is Record.Found -> {
                    val best = pickBest(
                        body = record.body,
                        durationSec = durationSec,
                        requestedTitle = requestedTitle,
                        requestedArtist = if (queryIncludesArtist) artist else ""
                    )
                    if (best != null) return foundFrom(best)
                }
                Record.NotFound -> Unit
                is Record.Error -> return LyricsLookup.Unavailable(record.reason)
            }
        }
        return LyricsLookup.NotFound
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

    /** Rank results by title/artist agreement; length differences are only a soft tiebreaker. */
    private fun pickBest(
        body: String,
        durationSec: Int?,
        requestedTitle: String,
        requestedArtist: String
    ): JSONObject? {
        val array = try {
            JSONArray(body)
        } catch (e: JSONException) {
            return null
        }
        val targetTitle = normalizeForMatch(requestedTitle)
        if (targetTitle.isBlank()) return null

        return (0 until array.length())
            .mapNotNull { array.optJSONObject(it) }
            .filter { item ->
                !item.isNull("plainLyrics") || !item.isNull("syncedLyrics") || item.optBoolean("instrumental", false)
            }
            .mapNotNull { item ->
                val resultTitle = item.optString("trackName").takeIf { it.isNotBlank() && it != "null" } ?: return@mapNotNull null
                val titleScore = nameMatchScore(targetTitle, normalizeForMatch(resultTitle))
                if (titleScore < MIN_TITLE_MATCH) return@mapNotNull null

                val artistScore = if (requestedArtist.isBlank()) {
                    0f
                } else {
                    val resultArtist = item.optString("artistName")
                    nameMatchScore(normalizeForMatch(requestedArtist), normalizeForMatch(resultArtist))
                }
                if (requestedArtist.isNotBlank() && artistScore < MIN_ARTIST_MATCH) return@mapNotNull null

                val remoteDuration = item.optInt("duration", -1)
                val durationScore = if (durationSec != null && remoteDuration > 0) {
                    1f - (abs(remoteDuration - durationSec).toFloat() / maxOf(45f, durationSec * 0.2f)).coerceIn(0f, 1f)
                } else {
                    0.5f
                }
                val baseScore = if (requestedArtist.isBlank()) {
                    titleScore * 0.9f + durationScore * 0.1f
                } else {
                    titleScore * 0.76f + artistScore * 0.18f + durationScore * 0.06f
                }
                val score = baseScore + if (item.isNull("syncedLyrics")) 0f else 0.01f
                item to score
            }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    /** Remove accents and punctuation so tagging variations still compare as the same words. */
    private fun normalizeForMatch(value: String): String = Normalizer
        .normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("\\b(?:feat|featuring|ft)\\b.*$"), "")
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()

    /** Token overlap accepts harmless subtitle/credit differences without matching a lone common word. */
    private fun nameMatchScore(expected: String, actual: String): Float {
        if (expected.isBlank() || actual.isBlank()) return 0f
        if (expected == actual) return 1f
        val expectedWords = expected.split(' ').filter(String::isNotBlank).toSet()
        val actualWords = actual.split(' ').filter(String::isNotBlank).toSet()
        val shared = expectedWords.intersect(actualWords).size.toFloat()
        if (shared == 0f) return 0f
        val smaller = minOf(expectedWords.size, actualWords.size).toFloat()
        val larger = maxOf(expectedWords.size, actualWords.size).toFloat()
        val coverage = shared / smaller
        val precision = shared / larger
        if (coverage >= 0.999f && smaller >= 2f) return 0.84f + precision * 0.16f
        return (coverage * 0.65f + precision * 0.35f) * 0.8f
    }

    companion object {
        private const val BASE_URL = "https://lrclib.net"
        private const val SOURCE = "lrclib"
        private const val USER_AGENT = "Music (Android; https://github.com/jaewhanseries/Offline-music)"
        private const val TIMEOUT_MS = 10_000
        private const val OFFLINE = "offline"
        private const val MIN_TITLE_MATCH = 0.55f
        private const val MIN_ARTIST_MATCH = 0.25f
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
private val FEATURE_CREDIT = Regex("""(?i)\s*(?:\(|\[)?\s*(?:feat(?:uring)?|ft)\.?\s+.+?(?:\)|\])?\s*$""")
private const val MAX_TITLE_CANDIDATES = 4
private const val MAX_SEARCH_TITLE_VARIANTS = 2
private val TRAILING_BRACKET = Regex("""\s*[(\[]([^\)\]]+)[)\]]\s*$""")
private val VERSION_MARKER = Regex(
    """\b(?:remix(?:ed)?|edit|version|mix|live|acoustic|instrumental|karaoke|cover|demo|radio|extended|sped\s*up|slowed|nightcore|8d|reverb|remaster(?:ed)?)\b""",
    RegexOption.IGNORE_CASE
)
private val TRAILING_DASH_VERSION = Regex(
    """\s+[-–—]\s*(?:radio\s+edit|extended\s+(?:mix|version)|(?:club\s+)?mix|remix|live|acoustic|instrumental|karaoke|sped\s*up|slowed)\s*$""",
    RegexOption.IGNORE_CASE
)
private val ARTIST_TITLE_SEPARATOR = Regex("""\s+[-–—]\s+""")

/** "Song (Official Video)" → "Song"; also drops a leading "01 - " track number. */
internal fun cleanTitle(title: String): String {
    val cleaned = LEADING_TRACK_NUMBER.replace(JUNK_BRACKETS.replace(title, " "), "")
    return MULTI_SPACE.replace(cleaned, " ").trim(' ', '-', ',', '.')
}

/**
 * Candidate spellings, preserving the full tagged title and then removing credits/version
 * suffixes such as "(Flow G Remix)". The less-specific spelling is a fallback, not a rewrite.
 */
internal fun lyricTitleCandidates(vararg titles: String): List<String> = titles
    .flatMap { raw ->
        val cleaned = cleanTitle(raw)
        val withoutFeature = cleanTitle(FEATURE_CREDIT.replace(cleaned, ""))
        val withoutVersion = stripVersionSuffix(cleaned)
        listOf(
            cleaned,
            withoutFeature,
            withoutVersion,
            cleanTitle(FEATURE_CREDIT.replace(withoutVersion, ""))
        )
    }
    .filter(String::isNotBlank)
    .distinctBy { it.lowercase().replace(MULTI_SPACE, " ") }
    .take(MAX_TITLE_CANDIDATES)

private fun stripVersionSuffix(title: String): String {
    val bracket = TRAILING_BRACKET.find(title)
    if (bracket != null && VERSION_MARKER.containsMatchIn(bracket.groupValues[1])) {
        return title.substring(0, bracket.range.first).trim()
    }
    return TRAILING_DASH_VERSION.replace(title, "").trim()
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
        artist.equals("unknown", ignoreCase = true) || artist.equals("unknown artist", ignoreCase = true) ||
        artist.equals("n/a", ignoreCase = true)
    val separator = ARTIST_TITLE_SEPARATOR.find(title)
    if (separator != null) {
        val left = title.substring(0, separator.range.first).trim()
        val right = title.substring(separator.range.last + 1).trim()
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
