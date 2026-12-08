package com.offlinemusic.player.download

import org.json.JSONException
import org.json.JSONObject
import java.net.URLEncoder

/**
 * One result from Jamendo's `/v3.0/tracks` search: an independent artist's song published
 * under a Creative Commons licence. [downloadUrl] is empty when the artist did not allow
 * downloads — those results can only be opened on jamendo.com.
 */
data class JamendoTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Int,
    val imageUrl: String,
    val downloadUrl: String,
    val downloadAllowed: Boolean,
    val licenseUrl: String,
    val pageUrl: String
) {
    /** "CC BY-NC-SA" for a creativecommons.org licence link; "Licence" otherwise. */
    val licenseName: String get() = Jamendo.licenseName(licenseUrl)
}

/** What the search words are matched against. */
enum class SearchScope(val label: String) {
    TITLE("Title"), ARTIST("Artist"), GENRE("Genre");

    /** The API parameter matching this scope, with the (already encoded) query. */
    fun parameter(encodedQuery: String): String = when (this) {
        TITLE -> "namesearch=$encodedQuery"
        ARTIST -> "artist_name=$encodedQuery"
        GENRE -> "fuzzy_tags=$encodedQuery"
    }
}

/** Outcome of a search: the matches, or a sentence the user can act on. */
sealed interface JamendoSearch {
    data class Found(val tracks: List<JamendoTrack>) : JamendoSearch
    data class Failed(val reason: String) : JamendoSearch
}

/**
 * Jamendo API v3.0 (https://developer.jamendo.com/v3.0/tracks): request building and response
 * parsing, pure JVM so it is unit-tested ([JamendoTest]). The HTTP call itself is
 * [JamendoApi]. Only songs the artist marked downloadable are ever downloaded.
 */
object Jamendo {

    const val BASE_URL = "https://api.jamendo.com/v3.0/tracks/"
    /** Where a free Client ID comes from (shown as a link when none is set). */
    const val DEVELOPER_PORTAL = "https://devportal.jamendo.com/"
    const val RESULTS = 30

    private val LICENSE = Regex("creativecommons\\.org/licenses/([a-z-]+)/", RegexOption.IGNORE_CASE)

    /**
     * The search request: songs and album tracks whose [SearchScope] field matches the words,
     * best match first, with the licence and a 300 px cover in the answer. `audiodlformat=mp32`
     * asks for the good-quality VBR MP3 when a download is allowed.
     */
    fun searchUrl(clientId: String, query: String, scope: SearchScope, offset: Int = 0): String =
        "$BASE_URL?client_id=${encode(clientId.trim())}&format=json&${scope.parameter(encode(query.trim()))}" +
            "&type=single+albumtrack&include=licenses&audiodlformat=mp32&imagesize=300&limit=$RESULTS&offset=$offset"

    fun parseTracks(json: String): JamendoSearch {
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            return JamendoSearch.Failed("Jamendo sent something Music could not read.")
        }
        val headers = root.optJSONObject("headers")
        val code = headers?.optInt("code", -1) ?: -1
        if (code != 0) {
            return JamendoSearch.Failed(failureText(code, headers?.optString("error_message").orEmpty()))
        }
        val results = root.optJSONArray("results") ?: return JamendoSearch.Found(emptyList())
        val tracks = ArrayList<JamendoTrack>(results.length())
        for (i in 0 until results.length()) {
            val o = results.optJSONObject(i) ?: continue
            val title = o.optString("name").trim()
            if (title.isEmpty()) continue
            tracks += JamendoTrack(
                id = o.optLong("id"),
                title = title,
                artist = o.optString("artist_name").trim(),
                album = o.optString("album_name").trim(),
                durationSec = o.optInt("duration").coerceAtLeast(0),
                imageUrl = o.optString("image").trim().ifEmpty { o.optString("album_image").trim() },
                downloadUrl = if (o.optBoolean("audiodownload_allowed", false)) o.optString("audiodownload").trim() else "",
                downloadAllowed = o.optBoolean("audiodownload_allowed", false) && o.optString("audiodownload").trim().isNotEmpty(),
                licenseUrl = o.optString("license_url").trim().ifEmpty {
                    // include=licenses: one entry per licence the song is available under.
                    o.optJSONArray("licenses")?.optJSONObject(0)?.optString("license_url").orEmpty().trim()
                },
                pageUrl = o.optString("shareurl").trim().ifEmpty { "https://www.jamendo.com/track/${o.optLong("id")}" }
            )
        }
        return JamendoSearch.Found(tracks)
    }

    /**
     * Header error codes as documented by Jamendo (developer.jamendo.com/v3.0/response-codes):
     * 5 = invalid Client Id, 6 = rate limit, 11 = application suspended; anything else shows
     * their own message.
     */
    fun failureText(code: Int, message: String): String = when (code) {
        -1 -> "Jamendo did not answer."
        5 -> "Jamendo did not accept the Client ID — check it under Free music."
        6 -> "Jamendo is limiting requests right now — try again in a minute."
        11 -> "Jamendo has suspended this app's access."
        else -> if (message.isBlank()) "Jamendo could not complete the search." else "Jamendo: $message"
    }

    /** `https://creativecommons.org/licenses/by-nc-sa/3.0/` → `CC BY-NC-SA`; Zero → `CC0`. */
    fun licenseName(url: String): String {
        val code = LICENSE.find(url)?.groupValues?.get(1)?.lowercase() ?: return "Licence"
        if (code == "zero") return "CC0"
        return "CC " + code.uppercase()
    }

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")
}
