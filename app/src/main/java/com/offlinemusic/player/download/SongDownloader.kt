package com.offlinemusic.player.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.offlinemusic.player.data.tags.TagEditor
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** What to fetch and where to put it. [baseName] has no extension; [extension] may be null for a link, in which case the server's Content-Type decides. */
class DownloadRequest(
    val url: String,
    val baseName: String,
    val extension: String?,
    val folder: String,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val comment: String? = null
)

sealed interface DownloadResult {
    /** Saved and published; [mediaId] is the MediaStore id the library will show. */
    data class Saved(val mediaId: Long, val fileName: String) : DownloadResult
    data class Failed(val reason: String) : DownloadResult
}

/** Cooperative cancellation: the copy loop checks it between chunks. */
class CancelFlag {
    @Volatile
    var cancelled: Boolean = false

    fun cancel() {
        cancelled = true
    }
}

/**
 * Downloads one audio file into the shared Music folder through MediaStore, so it is a normal
 * file every player sees. Blocking — call on a background thread. Nothing is written until the
 * server has answered with audio, and a cancelled or failed download leaves no partial file.
 * MP3s get their tags completed (title / artist / album / credit comment) — it is our own
 * file, so no consent question is needed.
 */
object SongDownloader {

    private const val TIMEOUT_MS = 30_000
    private const val USER_AGENT = "Music/1.3 (Android; offline music player)"
    /** Larger than any song; a guard against a link that points at something else. */
    const val MAX_BYTES: Long = 400L * 1024 * 1024

    fun download(
        context: Context,
        request: DownloadRequest,
        cancel: CancelFlag,
        onProgress: (receivedBytes: Long, totalBytes: Long) -> Unit
    ): DownloadResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return DownloadResult.Failed("Downloading needs Android 10 or newer.")
        var connection: HttpURLConnection? = null
        val resolver = context.contentResolver
        try {
            connection = (URL(request.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "audio/*,application/octet-stream;q=0.9,*/*;q=0.5")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                return DownloadResult.Failed(
                    when (code) {
                        404 -> "That link points to nothing (the server has no such file)."
                        401, 403 -> "That link is private or expired."
                        else -> "The server answered $code."
                    }
                )
            }
            val contentType = connection.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
            if (contentType.startsWith("text/html") || contentType.startsWith("application/json")) {
                return DownloadResult.Failed("That link opens a web page, not an audio file — use a direct link to the file.")
            }
            val extension = request.extension
                ?: DownloadSupport.extensionForContentType(contentType)
                ?: return DownloadResult.Failed("That link is not an audio file Music recognises.")
            val mime = DownloadSupport.mimeForExtension(extension) ?: return DownloadResult.Failed("Unsupported audio type .$extension.")
            val total = connection.contentLengthLong
            if (total > MAX_BYTES) return DownloadResult.Failed("That file is larger than Music downloads.")

            val fileName = "${request.baseName}.$extension"
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, mime)
                put(MediaStore.Audio.Media.RELATIVE_PATH, request.folder)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri: Uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: return DownloadResult.Failed("Android would not let Music create a file in ${request.folder}.")
            var complete = false
            try {
                connection.inputStream.use { input ->
                    val output = resolver.openOutputStream(uri, "w") ?: throw IOException("No output stream")
                    output.use { target ->
                        val buffer = ByteArray(64 * 1024)
                        var received = 0L
                        while (true) {
                            if (cancel.cancelled) return DownloadResult.Failed(CANCELLED)
                            val n = input.read(buffer)
                            if (n < 0) break
                            target.write(buffer, 0, n)
                            received += n
                            if (received > MAX_BYTES) return DownloadResult.Failed("That file is larger than Music downloads.")
                            onProgress(received, total)
                        }
                    }
                }
                complete = true
            } finally {
                if (!complete) runCatching { resolver.delete(uri, null, null) }
            }
            // Publish: the file becomes visible to the scanner and to other apps.
            runCatching { resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null) }

            if (mime == "audio/mpeg" && (request.title != null || request.comment != null)) {
                // The song already carries Jamendo's tags; ours only fill in what is missing and add the credit.
                runCatching { TagEditor.write(context, uri, null, request.title, request.artist, request.album, request.comment) }
            }
            val id = uri.lastPathSegment?.toLongOrNull() ?: 0L
            return DownloadResult.Saved(id, fileName)
        } catch (e: IOException) {
            return DownloadResult.Failed(if (cancel.cancelled) CANCELLED else "The download stopped — check the connection and try again.")
        } catch (e: SecurityException) {
            return DownloadResult.Failed("Android did not let Music save the file.")
        } finally {
            connection?.disconnect()
        }
    }

    const val CANCELLED = "Cancelled"
}
