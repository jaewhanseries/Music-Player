package com.offlinemusic.player.ringtone

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings

/**
 * "Use as ringtone / alarm / notification sound" (song ⋮ menu), built only on public
 * Android APIs and the system's own dialogs — the app never gets broad storage rights:
 *
 * 1. Android 11+ asks the user to let Music modify the file's MediaStore row
 *    (`MediaStore.createWriteRequest`); the row is then flagged as ringtone / alarm /
 *    notification so the system lists it under "My sounds".
 * 2. If the app may write system settings (`Settings.System.canWrite`), the file is made the
 *    default sound of that kind outright. Otherwise the system's "Modify system settings"
 *    page is opened once; if the user declines, the system sound picker is shown with the
 *    song pre-selected.
 *
 * Android 8–10 cannot write the flag without a storage permission the app does not ask
 * for; there the picker is offered when the file is already listed, else a plain message.
 */
object RingtoneSetter {

    enum class Kind(val label: String, val ringtoneType: Int, val flagColumn: String) {
        RINGTONE("Ringtone", RingtoneManager.TYPE_RINGTONE, MediaStore.Audio.AudioColumns.IS_RINGTONE),
        ALARM("Alarm", RingtoneManager.TYPE_ALARM, MediaStore.Audio.AudioColumns.IS_ALARM),
        NOTIFICATION("Notification sound", RingtoneManager.TYPE_NOTIFICATION, MediaStore.Audio.AudioColumns.IS_NOTIFICATION)
    }

    /** Android 11+ only: the system's "Allow Music to modify this audio file?" request. */
    fun writeRequest(context: Context, uri: Uri): android.content.IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching { MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender }.getOrNull()
    }

    /** Whether a write request is needed before the file's row may be changed. */
    fun needsWriteRequest(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    /** Flags the file as a [kind] sound. False when the row could not be written (no consent / old Android). */
    fun flag(context: Context, uri: Uri, kind: Kind): Boolean {
        val values = ContentValues().apply { put(kind.flagColumn, 1) }
        return runCatching { context.contentResolver.update(uri, values, null, null) > 0 }.getOrDefault(false)
    }

    /** Whether this app may change system settings (the "Modify system settings" app-op). */
    fun canSetDefault(context: Context): Boolean = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)

    /** Makes [uri] the default sound of [kind]; false when the system refused. */
    fun setDefault(context: Context, kind: Kind, uri: Uri): Boolean =
        runCatching { RingtoneManager.setActualDefaultRingtoneUri(context, kind.ringtoneType, uri) }.isSuccess

    /** The system page where the user can allow "Modify system settings" for this app. */
    fun writeSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))

    /** The system sound picker with [uri] pre-selected; null where this phone has no picker. */
    fun pickerIntent(context: Context, kind: Kind, uri: Uri): Intent? {
        val intent = Intent(ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, kind.ringtoneType)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, uri)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Use as ${kind.label.lowercase()}")
        val resolved = runCatching { context.packageManager.resolveActivity(intent, 0) }.getOrNull()
        return if (resolved != null && resolved.activityInfo != null) intent else null
    }

    /** The picker's result (the chosen Uri) — we only need to know the user confirmed. */
    fun pickerConfirmed(resultCode: Int, data: Intent?): Boolean =
        resultCode == Activity.RESULT_OK && data?.hasExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI) == true

    private const val ACTION_RINGTONE_PICKER = "android.intent.action.RINGTONE_PICKER"
}
