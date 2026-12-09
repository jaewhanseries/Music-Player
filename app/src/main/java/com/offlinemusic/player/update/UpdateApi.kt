package com.offlinemusic.player.update

import org.json.JSONException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** One GET to GitHub's releases API — the only request behind the update notice. */
object UpdateApi {

    private const val TIMEOUT_MS = 10_000
    private const val USER_AGENT = "Music-Android-UpdateCheck"

    /** Blocking; call on a background thread. Null when offline, rate-limited or unreadable. */
    fun fetchLatest(): AppUpdate? {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(UpdateCheck.LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT) // GitHub's API rejects requests without one.
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return UpdateCheck.parseLatest(body)
        } catch (e: IOException) {
            return null
        } catch (e: JSONException) {
            return null
        } finally {
            connection?.disconnect()
        }
    }
}
