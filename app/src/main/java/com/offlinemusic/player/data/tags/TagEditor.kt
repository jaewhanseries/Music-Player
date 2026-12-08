package com.offlinemusic.player.data.tags

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.offlinemusic.player.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile

/**
 * Writes the title / artist / album into an MP3's own ID3 tags. Everything that can go wrong
 * goes through [Outcome]: the file is only ever rewritten from a private copy that was
 * fully understood ([Id3.parse]), so a tag this app cannot read is left untouched.
 *
 * Write access is the system's decision, never ours: on Android 11+ the user sees
 * "Allow Music to modify this audio file?" ([writeRequest]); on Android 10 the first write
 * attempt raises a [RecoverableSecurityException] carrying the same question.
 */
object TagEditor {

    enum class Outcome {
        /** Tags written and MediaStore asked to re-read the file. */
        WRITTEN,
        /** Not an MP3 — only Music's own copy of the info was changed. */
        NOT_MP3,
        /** The file's tag is compressed or damaged; left untouched. */
        UNSUPPORTED_TAG,
        /** The system or the file refused the write; left untouched. */
        WRITE_FAILED,
        /** The user declined the system's "modify this file?" question; left untouched. */
        CANCELLED
    }

    /** The only format whose tags we write. */
    fun isMp3(mimeType: String?, path: String?): Boolean =
        mimeType.equals("audio/mpeg", ignoreCase = true) || mimeType.equals("audio/mp3", ignoreCase = true) ||
            (path?.endsWith(".mp3", ignoreCase = true) == true)

    /** Tag writing needs Android 10 (scoped storage consent flows); older systems are offered nothing. */
    fun supported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Android 11+: the system's "Allow Music to modify this audio file?" request; null below 11. */
    fun writeRequest(context: Context, uri: Uri): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching { MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender }.getOrNull()
    }

    /**
     * Blocking — call off the main thread. Throws [SecurityException] (on Android 10 a
     * [RecoverableSecurityException] whose `userAction` is the consent request) when the app
     * has not been granted write access to the file.
     */
    fun write(
        context: Context,
        uri: Uri,
        dataPath: String?,
        title: String?,
        artist: String?,
        album: String?,
        comment: String? = null
    ): Outcome {
        val resolver = context.contentResolver
        val temp = File(context.cacheDir, "tag_edit_${System.nanoTime()}.tmp")
        try {
            // 1. Copy the file: the output stream truncates, so it cannot be read at the same time.
            val input = resolver.openInputStream(uri) ?: return Outcome.WRITE_FAILED
            input.use { source -> FileOutputStream(temp).use { target -> source.copyTo(target, 64 * 1024) } }

            RandomAccessFile(temp, "r").use { file ->
                val length = file.length()
                val header = ByteArray(10)
                val hasV2 = length >= 10 && file.read(header) == 10 && Id3.isTag(header)
                val v2Length = if (hasV2) Id3.tagLength(header) else 0
                if (v2Length > length) return Outcome.UNSUPPORTED_TAG
                val tag = if (hasV2) {
                    val body = ByteArray(v2Length - 10)
                    file.seek(10)
                    file.readFully(body)
                    Id3.parse(Id3.majorOf(header), Id3.flagsOf(header), body) ?: return Outcome.UNSUPPORTED_TAG
                } else {
                    Id3.empty()
                }
                val tail = ByteArray(128)
                val hasV1 = length >= 128 && run { file.seek(length - 128); file.readFully(tail); Id3.isV1(tail) }
                val audioEnd = if (hasV1) length - 128 else length
                if (audioEnd < v2Length) return Outcome.UNSUPPORTED_TAG

                val edited = Id3.withComment(Id3.withText(tag, title, artist, album), comment)
                // Same length as before when it fits, so the audio does not move on disk.
                val newTag = Id3.encode(edited, minBodyBytes = if (hasV2) v2Length - 10 else 0)
                val newV1 = if (hasV1) Id3.encodeV1(tail, title, artist, album) else null // v1 has no comment field here: genre stays

                // 2. Write back: new tag, the audio exactly as it was, the updated v1 block.
                val output = resolver.openOutputStream(uri, "wt") ?: return Outcome.WRITE_FAILED
                output.use { target ->
                    target.write(newTag)
                    file.seek(v2Length.toLong())
                    var remaining = audioEnd - v2Length
                    val buffer = ByteArray(64 * 1024)
                    while (remaining > 0) {
                        val n = file.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (n <= 0) return Outcome.WRITE_FAILED
                        target.write(buffer, 0, n)
                        remaining -= n
                    }
                    if (newV1 != null) target.write(newV1)
                }
            }
            rescan(context, uri, dataPath)
            return Outcome.WRITTEN
        } finally {
            temp.delete()
        }
    }

    /** Asks MediaStore to re-read the file so the library, other apps and Android Auto see the new tags. */
    private fun rescan(context: Context, uri: Uri, dataPath: String?) {
        runCatching {
            if (!dataPath.isNullOrBlank()) {
                MediaScannerConnection.scanFile(context, arrayOf(dataPath), arrayOf("audio/mpeg"), null)
            }
            // Empty update = "this row changed, please re-scan" on Android 10+.
            context.contentResolver.update(uri, ContentValues(), null, null)
        }
    }
}

/** What a pending file write still needs: the user's answer, or just the I/O. */
class PendingTagWrite(val track: Track, val title: String?, val artist: String?, val album: String?)

/**
 * Drives "write the tags" end to end from the UI thread: asks for consent the way the
 * Android version wants (see [TagEditor]), does the work on a background thread and reports
 * once. [requestConsent] launches whatever the system handed us; [onDone] runs on the main
 * thread. One write at a time — a second request while one is running is refused.
 */
class TagWriteController(
    private val context: Context,
    private val onDone: (Track, TagEditor.Outcome) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pending: PendingTagWrite? = null

    /** How the UI shows the system's question; set by the owner once its launcher exists. */
    var requestConsent: (IntentSender) -> Unit = {}

    /** Starts a write; returns false when one is already running (nothing was started). */
    fun start(track: Track, title: String?, artist: String?, album: String?): Boolean {
        if (pending != null) return false
        val write = PendingTagWrite(track, title, artist, album)
        pending = write
        val sender = TagEditor.writeRequest(context, track.uri)
        if (sender != null) requestConsent(sender) else runWrite(write)
        return true
    }

    /** The user's answer to a consent request. */
    fun onConsentResult(granted: Boolean) {
        val write = pending ?: return
        if (granted) runWrite(write) else finish(write.track, TagEditor.Outcome.CANCELLED)
    }

    private fun runWrite(write: PendingTagWrite) {
        scope.launch {
            val outcome: TagEditor.Outcome? = withContext(Dispatchers.IO) {
                try {
                    TagEditor.write(context, write.track.uri, write.track.dataPath, write.title, write.artist, write.album)
                } catch (e: SecurityException) {
                    // Android 10: the first attempt raises the question instead of a plain refusal.
                    val consent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                        runCatching { e.userAction.actionIntent.intentSender }.getOrNull()
                    } else {
                        null
                    }
                    if (consent != null) {
                        withContext(Dispatchers.Main.immediate) { requestConsent(consent) }
                        return@withContext null
                    }
                    TagEditor.Outcome.WRITE_FAILED
                }
            }
            // null = the user is being asked; the write continues from onConsentResult().
            outcome?.let { finish(write.track, it) }
        }
    }

    private fun finish(track: Track, outcome: TagEditor.Outcome) {
        pending = null
        onDone(track, outcome)
    }
}
