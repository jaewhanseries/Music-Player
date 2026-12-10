package com.offlinemusic.player.data.model

/**
 * Display-time clean-up for track metadata.
 *
 * MediaStore hands back whatever the file's tags say — including the literal string
 * `"<unknown>"` for a missing artist, file names as titles (`"Song.mp3"`), and ripped-video
 * suffixes (`"Song (Music Video)"`). Showing those raw values is what produced the
 * `<unknown>` artists and awkwardly truncated titles in Recently Added / Quick Picks.
 * These helpers are the single place that turns a raw tag into something worth showing;
 * the stored [Track] itself is never rewritten here.
 */

/** File extensions MediaStore titles sometimes carry (`"Song.mp3"` → `"Song"`). */
private val FILE_EXTENSION = Regex(
    """\.(mp3|m4a|flac|wav|ogg|opus|aac|wma|mp4|mkv|webm|avi|mov)$""",
    RegexOption.IGNORE_CASE
)

/**
 * Bracketed junk from ripped videos / lyric videos: "(Music Video)", "(Official Video)",
 * "[Lyrics]", "(HD)", "(Audio)", "(Visualizer)", "(M/V)"… Legitimate qualifiers such as
 * "(Live)" or "(Remastered)" are deliberately kept — they describe the recording, not
 * where it was ripped from.
 */
private val JUNK_BRACKETS = Regex(
    """\s*[(\[][^)\]]*\b(official\s*(music\s*)?(video|audio)|music\s*video|lyric\s*video|lyrics?|videos?|audios?|visuali[sz]er|hd|hq|4k|mv|m/v|with\s*lyrics)\b[^)\]]*[)\]]""",
    RegexOption.IGNORE_CASE
)

private val MULTI_SPACE = Regex("""\s{2,}""")

/** Raw tag values that really mean "no value" (MediaStore's own placeholder included). */
private fun isMissing(value: String): Boolean {
    val v = value.trim()
    return v.isEmpty() ||
        v.equals("<unknown>", ignoreCase = true) ||
        v.equals("<unknown artist>", ignoreCase = true) ||
        v.equals("<unknown album>", ignoreCase = true) ||
        v.equals("unknown", ignoreCase = true)
}

/**
 * A title worth showing: file extension and ripped-video suffixes stripped, whitespace
 * collapsed. Falls back to [fallback] when nothing usable remains, so a row never renders
 * an empty title.
 */
fun displayTitle(rawTitle: String, fallback: String = "Unknown Title"): String {
    var title = rawTitle.trim()
    title = FILE_EXTENSION.replace(title, "")
    title = JUNK_BRACKETS.replace(title, "")
    title = MULTI_SPACE.replace(title, " ").trim(' ', '-', ',', '.')
    return title.ifBlank { fallback }
}

/** A title worth showing for this [Track]. */
val Track.displayTitle: String get() = displayTitle(title)

/** True when [rawArtist] has no real artist tag (missing, blank or `"<unknown>"`). */
fun isUnknownArtist(rawArtist: String): Boolean = isMissing(rawArtist)

/**
 * An artist worth showing: missing / `"<unknown>"` tags become `"Unknown Artist"` (see
 * [isUnknownArtist] so callers can render that case in a muted style).
 */
fun displayArtist(rawArtist: String, fallback: String = "Unknown Artist"): String =
    if (isMissing(rawArtist)) fallback else rawArtist.trim()

/** An artist worth showing for this [Track]. */
val Track.displayArtist: String get() = displayArtist(artist)

/** True when this track has no real artist tag (render the fallback muted). */
val Track.isUnknownArtist: Boolean get() = isMissing(artist)

/** An album worth showing: missing / `"<unknown>"` tags become `"Unknown Album"`. */
fun displayAlbum(rawAlbum: String, fallback: String = "Unknown Album"): String =
    if (isMissing(rawAlbum)) fallback else rawAlbum.trim()

/** An album worth showing for this [Track]. */
val Track.displayAlbum: String get() = displayAlbum(album)

/**
 * First line of [lines] containing [query] (case-insensitive), or null. Used by the
 * in-lyric search so a phrase typed in the search bar surfaces the song that sings it,
 * with the matched line shown as the result's snippet.
 */
fun findLyricMatch(lines: List<String>, query: String): String? {
    val q = query.trim()
    if (q.isEmpty()) return null
    return lines.firstOrNull { it.contains(q, ignoreCase = true) }
}
