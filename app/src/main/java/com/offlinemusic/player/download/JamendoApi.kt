package com.offlinemusic.player.download

import org.json.JSONException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The one network call behind "Free music": a track search on api.jamendo.com. Plain
 * HttpURLConnection like the lyrics client — no library. Parsing is [Jamendo] (unit-tested).
 */
object JamendoApi {

    private const val TIMEOUT_MS = 20_000
    private const val USER_AGENT = "Music/1.3 (Android; offline music player)"

    /** Blocking; call on a background thread. */
    fun search(clientId: String, query: String, scope: SearchScope): JamendoSearch {
        val id = clientId.trim()
        if (id.isEmpty()) return JamendoSearch.Failed("Add your Jamendo Client ID first.")
        val text = query.trim()
        if (text.isEmpty()) return JamendoSearch.Found(emptyList())
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(Jamendo.searchUrl(id, text, scope)).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                return JamendoSearch.Failed(
                    when (code) {
                        401, 403 -> "Jamendo did not accept the Client ID — check it under Free music."
                        429 -> "Jamendo is limiting requests right now — try again in a minute."
                        else -> "Jamendo answered $code. Try again in a moment."
                    }
                )
            }
            return Jamendo.parseTracks(body)
        } catch (e: IOException) {
            return JamendoSearch.Failed("Could not reach Jamendo — check your connection.")
        } catch (e: JSONException) {
            return JamendoSearch.Failed("Jamendo sent something Music could not read.")
        } finally {
            connection?.disconnect()
        }
    }
}
