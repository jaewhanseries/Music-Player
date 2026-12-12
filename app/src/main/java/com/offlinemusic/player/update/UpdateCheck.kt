package com.offlinemusic.player.update

import org.json.JSONException
import org.json.JSONObject

/** A newer release than the one installed, as GitHub's releases/latest describes it. */
data class AppUpdate(
    /** "1.50.1" — the tag without its leading "v". */
    val version: String,
    /** The release page (notes, all downloads). */
    val releaseUrl: String,
    /** Direct download of the APK asset, when the release has one; else the release page is used. */
    val apkUrl: String?
) {
    /** Where "Download" goes: straight to the APK when there is one. */
    val downloadUrl: String get() = apkUrl ?: releaseUrl
}

/**
 * The in-app "update available" notice, pure part: reading GitHub's `releases/latest` answer
 * and comparing version numbers. No Android types — see [UpdateCheckTest]. The request itself
 * is [UpdateApi].
 */
object UpdateCheck {

    const val RELEASES_URL = "https://github.com/jaewhanseries/Music-Player/releases"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/jaewhanseries/Music-Player/releases/latest"

    /**
     * The latest release, or null when GitHub reports none, a draft or a pre-release (users
     * should only be offered finished releases), or the answer is unreadable.
     */
    fun parseLatest(json: String): AppUpdate? {
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            return null
        }
        if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) return null
        val tag = root.optString("tag_name").trim().removePrefix("v")
        if (tag.isEmpty() || !tag[0].isDigit()) return null
        val page = root.optString("html_url").trim().ifEmpty { RELEASES_URL }
        val assets = root.optJSONArray("assets")
        var apk: String? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name").lowercase().endsWith(".apk")) {
                    apk = asset.optString("browser_download_url").trim().ifEmpty { null }
                    break
                }
            }
        }
        return AppUpdate(version = tag, releaseUrl = page, apkUrl = apk)
    }

    /**
     * Whether [latest] is newer than [installed]. Both may carry a leading "v" and the
     * "(build N)" suffix the app shows on Home; only the dotted numbers count. Anything that
     * is not a plain dotted number compares as "not newer", so a garbled value never nags.
     */
    fun isNewer(installed: String, latest: String): Boolean {
        val a = parts(installed)
        val b = parts(latest)
        if (a.isEmpty() || b.isEmpty()) return false
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (y != x) return y > x
        }
        return false
    }

    /** "1.3.1 (build 63)" → "1.3.1"; "v1.50.1" → "1.50.1". */
    fun plainVersion(text: String): String =
        text.trim().substringBefore('(').trim().removePrefix("v").trim()

    private fun parts(text: String): List<Int> =
        plainVersion(text).split('.').map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: return emptyList() }
}
