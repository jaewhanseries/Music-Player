package com.offlinemusic.player

import android.app.Application
import com.offlinemusic.player.diagnostics.CrashLog
import com.offlinemusic.player.playback.PlayHistoryStore
import com.offlinemusic.player.playback.PlaybackPrefs
import com.offlinemusic.player.playback.SoundBoost
import com.offlinemusic.player.playback.SoundEqualizer

/**
 * Application entry point. Coil's default singleton ImageLoader is used by AsyncImage for
 * artwork — each file's own picture via MediaStore's per-file thumbnail
 * (content://media/external/audio/media/<id>/albumart), the album's picture as fallback —
 * so no custom ImageLoaderFactory is required.
 *
 * Also installs the crash-report writer (see [CrashLog]) and loads the sound-boost setting and
 * the play history before any player exists.
 */
class MusicApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        SoundBoost.init(this)
        PlayHistoryStore.init(this)
        PlaybackPrefs.load(this)
        SoundEqualizer.init(this)
    }
}
