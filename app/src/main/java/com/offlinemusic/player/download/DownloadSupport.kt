package com.offlinemusic.player.download

/**
 * Pure helpers shared by "Download from a link" and the Jamendo search: file names, MIME
 * types and pulling a URL out of shared text. No Android types — see [DownloadSupportTest].
 */
object DownloadSupport {

    /** Audio extensions Music knows, and the MIME type each maps to. */
    private val MIME_BY_EXTENSION = linkedMapOf(
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "mp4" to "audio/mp4",
        "aac" to "audio/aac",
        "flac" to "audio/flac",
        "ogg" to "audio/ogg",
        "oga" to "audio/ogg",
        "opus" to "audio/ogg",
        "wav" to "audio/x-wav",
        "mka" to "audio/x-matroska"
    )

    private val EXTENSION_BY_MIME = MIME_BY_EXTENSION.entries.associate { (ext, mime) -> mime to ext }
        .plus("audio/mpeg3" to "mp3").plus("audio/x-mp3" to "mp3").plus("audio/mp3" to "mp3")
        .plus("audio/x-flac" to "flac").plus("audio/wav" to "wav").plus("audio/wave" to "wav")
        .plus("audio/x-m4a" to "m4a")

    private val URL = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE)
    private val UNSAFE_NAME = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
    private const val MAX_BASE_NAME = 100

    /** "mp3" for "…/Song.MP3?x=1#y" or "song.mp3"; null when the path has no known audio extension. */
    fun audioExtensionOf(nameOrUrl: String): String? {
        val path = nameOrUrl.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val ext = path.substringAfterLast('.', "").lowercase()
        return ext.takeIf { it in MIME_BY_EXTENSION }
    }

    fun mimeForExtension(extension: String): String? = MIME_BY_EXTENSION[extension.lowercase()]

    /** "mp3" for "audio/mpeg" (parameters and case ignored); null when not a known audio type. */
    fun extensionForContentType(contentType: String?): String? =
        contentType?.substringBefore(';')?.trim()?.lowercase()?.let { EXTENSION_BY_MIME[it] }

    /**
     * The name a downloaded file gets in MediaStore, without extension: characters Android
     * or other players dislike replaced, no leading dots, no trailing dots or spaces, and a
     * sane length. Empty titles become "Song".
     */
    fun baseNameFor(title: String): String {
        val cleaned = UNSAFE_NAME.replace(title, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
            .trim()
            .take(MAX_BASE_NAME)
            .trim()
        return cleaned.ifEmpty { "Song" }
    }

    /** "https://a/b.mp3" for "Listen: https://a/b.mp3." — the first http(s) URL in shared text, without trailing punctuation. */
    fun firstUrlIn(text: String): String? {
        val match = URL.find(text) ?: return null
        return match.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '"', '\'').takeIf { it.length > 8 }
    }

    /** Whether [url] is an absolute http(s) URL with no whitespace inside. */
    fun isHttpUrl(url: String): Boolean = url == url.trim() && url.matches(Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE))

    /**
     * The credit written into a downloaded Jamendo MP3's comment tag, so the licence's
     * attribution requirement travels with the file: who, under what, from where.
     */
    fun creditComment(track: JamendoTrack): String {
        val licence = track.licenseUrl.ifBlank { track.licenseName }
        val page = track.pageUrl.ifBlank { "https://www.jamendo.com" }
        return "Downloaded from Jamendo · ${track.artist.ifBlank { "Unknown artist" }} · Licence: $licence · $page"
    }
}
