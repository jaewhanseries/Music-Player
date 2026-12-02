package com.offlinemusic.player.playback

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** What the "Keep music playing in the background" card needs to know. */
data class BackgroundStatus(
    val notificationsEnabled: Boolean,
    val batteryUnrestricted: Boolean,
    /** The user tapped "Not now" recently; the card stays hidden until that expires. */
    val hidden: Boolean
) {
    val allGood: Boolean get() = notificationsEnabled && batteryUnrestricted
    val showCard: Boolean get() = !hidden && !allGood
}

/**
 * Background playback itself is built in (foreground `MediaSessionService`, notification and
 * lock-screen controls). This is the part phones break: with notifications off, or the app
 * left under battery optimization, many ROMs kill the service once the screen is off. The
 * checks and the deep links into the right settings pages live here.
 */
object BackgroundPlayback {
    private const val PREFS = "background_playback"
    private const val KEY_HIDDEN_UNTIL = "hidden_until"
    private const val KEY_NOTIFICATIONS_ASKED = "notifications_asked"
    private const val HIDE_FOR_MS = 7L * 24 * 60 * 60 * 1000

    fun status(context: Context): BackgroundStatus {
        val hiddenUntil = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_HIDDEN_UNTIL, 0L)
        return BackgroundStatus(
            notificationsEnabled = areNotificationsEnabled(context),
            batteryUnrestricted = isIgnoringBatteryOptimizations(context),
            hidden = hiddenUntil > System.currentTimeMillis()
        )
    }

    /** "Not now": hide the card for a week. */
    fun dismiss(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_HIDDEN_UNTIL, System.currentTimeMillis() + HIDE_FOR_MS)
            .apply()
    }

    // ---- notification permission (Android 13+) ------------------------------------------
    // Without it the media notification is never shown — and on some ROMs the app is then
    // treated like a background app and killed once the screen is off.

    /** Android 13+ and the media-notification permission hasn't been granted. */
    fun needsNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

    /**
     * Installs that granted access to music before Music asked for notifications get the system
     * prompt once at launch. Fresh installs are asked together with the audio permission by the
     * permission screen (see MusicApp), which also marks the question as asked.
     */
    fun shouldPromptNotificationPermission(context: Context): Boolean =
        !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_NOTIFICATIONS_ASKED, false) &&
            needsNotificationPermission(context)

    fun markNotificationPermissionAsked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_NOTIFICATIONS_ASKED, true)
            .apply()
    }

    /** The system dialog can still appear (declined once, not permanently). */
    fun canAskNotificationPermissionAgain(activity: Activity): Boolean =
        needsNotificationPermission(activity) &&
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity, Manifest.permission.POST_NOTIFICATIONS
            )

    /** Opens the system notification settings for the app (works even after "don't ask again"). */
    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        startActivity(context, intent) { openAppSettings(context) }
    }

    /** One-tap system dialog asking to exempt the app from battery optimization. */
    fun requestIgnoreBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java)
        if (pm == null || pm.isIgnoringBatteryOptimizations(context.packageName)) return false
        @Suppress("BatteryLife") // Lint wants Play-store-style justification; the manifest declares the permission.
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        )
        return startActivity(context, intent) { openAppSettings(context) }
    }

    fun openAppSettings(context: Context) {
        startActivity(
            context,
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        ) {}
    }

    /** Extra steps some brands need beyond stock Android (null when nothing is known). */
    fun brandHint(): String? = when (Build.MANUFACTURER.lowercase()) {
        "samsung" -> "Samsung: also remove Music from Settings → Battery → Background usage limits → Sleeping apps."
        "xiaomi", "redmi", "poco" ->
            "Xiaomi / Redmi / POCO: Settings → Apps → Manage apps → Music → Battery saver → No restrictions, and switch on “Start in background”."
        "vivo", "iqoo" -> "vivo / iQOO: Settings → Battery → Background power consumption → allow for Music."
        "oppo", "realme" -> "OPPO / realme: Settings → Battery → let Music run in the background (turn off App freeze / auto-optimisation for it)."
        "huawei", "honor" -> "Huawei / Honor: Settings → Apps → Music → Power usage → Manage manually → allow background activity."
        "motorola" -> "Motorola: Settings → Apps → All apps → Music → Battery → Unrestricted, and keep Settings → Battery → Battery Saver off (it limits background apps)."
        else -> null
    }

    private fun areNotificationsEnabled(context: Context): Boolean = try {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    } catch (e: Throwable) {
        true
    }

    private fun isIgnoringBatteryOptimizations(context: Context): Boolean = try {
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    } catch (e: Throwable) {
        true
    }

    /** Starts [intent]; runs [fallback] (and returns false) when the device has no such screen. */
    private fun startActivity(context: Context, intent: Intent, fallback: () -> Unit): Boolean {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: Throwable) {
            fallback()
            false
        }
    }
}
