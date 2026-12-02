package com.offlinemusic.player.diagnostics

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the last crash's stack trace on disk so the next launch can show it. Nobody in this
 * project's workflow has adb/logcat on the phone, so this is the only way a crash on a real
 * device becomes visible: the app reopens, shows the report with a "Copy" button, and the
 * text gets pasted back to the developer.
 *
 * Installed from [com.offlinemusic.player.MusicApplication]. After writing the report the
 * previous handler (Android's default, which logs and kills the process) still runs, so the
 * system's own behaviour is unchanged.
 */
object CrashLog {
    private const val TAG = "CrashLog"
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_CHARS = 12_000

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                write(app, thread, throwable)
            } catch (t: Throwable) {
                Log.w(TAG, "could not write the crash report", t)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** The report of the last crash, or null if there wasn't one (or it was dismissed). */
    fun read(context: Context): String? {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        return if (file.isFile) file.readText().ifBlank { null } else null
    }

    fun clear(context: Context) {
        File(context.applicationContext.filesDir, FILE_NAME).delete()
    }

    private fun write(app: Context, thread: Thread, throwable: Throwable) {
        val trace = StringWriter().also { throwable.printStackTrace(PrintWriter(it)) }.toString()
        val report = buildString {
            appendLine("Music crashed at ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
            appendLine("App: ${appVersion(app)}  Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Thread: ${thread.name}")
            appendLine()
            append(trace.take(MAX_CHARS))
        }
        File(app.filesDir, FILE_NAME).writeText(report)
    }

    private fun appVersion(app: Context): String = try {
        val pm = app.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(app.packageName, 0)
        }
        info.versionName ?: "?"
    } catch (e: Throwable) {
        "?"
    }
}
