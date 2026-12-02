package com.offlinemusic.player

import android.app.Application
import com.offlinemusic.player.diagnostics.CrashLog
import com.offlinemusic.player.playback.SoundBoost

/**
 * Application entry point. Coil's default singleton ImageLoader is used
 * by AsyncImage for album art (content://media/.../albumart/<id>),
 * so no custom ImageLoaderFactory is required.
 *
 * Also installs the crash-report writer (see [CrashLog]) and loads the sound-boost setting
 * before any player exists.
 */
class MusicApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        SoundBoost.init(this)
    }
}
