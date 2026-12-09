package com.offlinemusic.player

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.offlinemusic.player.download.DownloadSupport
import com.offlinemusic.player.ui.MusicAppRoot
import com.offlinemusic.player.ui.viewmodels.AppUpdateViewModel
import com.offlinemusic.player.ui.viewmodels.DownloadsViewModel
import com.offlinemusic.player.ui.viewmodels.LibraryViewModel
import com.offlinemusic.player.ui.viewmodels.LyricsViewModel
import com.offlinemusic.player.ui.theme.DarkPalette
import com.offlinemusic.player.ui.theme.LightPalette
import com.offlinemusic.player.ui.theme.ThemeSettings
import com.offlinemusic.player.ui.viewmodels.PlayerViewModel

/**
 * Single-activity host. All ViewModels are activity-scoped, so they survive rotation
 * and configuration changes; the shared ExoPlayer lives in [com.offlinemusic.player.playback.PlayerManager]
 * and the foreground [com.offlinemusic.player.playback.PlaybackService] keeps playback
 * alive independently of this activity's lifecycle.
 */
class MainActivity : ComponentActivity() {

    private val libraryViewModel: LibraryViewModel by viewModels()
    private val playerViewModel: PlayerViewModel by viewModels()
    /** Asks GitHub for a newer release when the app opens (Settings → Privacy & about → Check for updates). */
    private val appUpdateViewModel: AppUpdateViewModel by viewModels()
    /** Follows the player's current song, so it is built with a factory that can reach the player. */
    private val lyricsViewModel: LyricsViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                LyricsViewModel(app, playerViewModel.currentTrack)
            }
        }
    }

    /** Downloads (Jamendo / links) need the library to rescan and file the result. */
    private val downloadsViewModel: DownloadsViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                DownloadsViewModel(app, libraryViewModel)
            }
        }
    }
    /** A link another app shared to Music; handed to the download screen once, then cleared. */
    private val sharedLink = mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedLink.value = intent.sharedTextUrl()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedLink.value = intent.sharedTextUrl()
        // Theme first: the status-bar icons and the launch background follow the user's choice
        // (Settings → Theme), not just the system dark mode, so the first frame is already right.
        ThemeSettings.load(applicationContext)
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val dark = ThemeSettings.mode.value.isDark(systemDark)
        window.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(
                (if (dark) DarkPalette.background else LightPalette.background).toArgb()
            )
        )
        // Same scrims as enableEdgeToEdge()'s defaults; only the dark-mode detection is ours.
        val lightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val darkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(lightScrim, darkScrim) { dark },
            navigationBarStyle = SystemBarStyle.auto(lightScrim, darkScrim) { dark }
        )
        // Offer last session's queue (paused) before the first frame: the mini-player shows it.
        playerViewModel.restoreQueue(applicationContext)
        setContent {
            MusicAppRoot(libraryViewModel, playerViewModel, lyricsViewModel, downloadsViewModel, appUpdateViewModel, sharedLink.value) {
                sharedLink.value = null
            }
        }
    }

    /** The first http(s) link in text shared to Music (Android share sheet → "Music"). */
    private fun Intent.sharedTextUrl(): String? {
        if (action != Intent.ACTION_SEND) return null
        if (type?.startsWith("text/") != true) return null
        val text = getStringExtra(Intent.EXTRA_TEXT) ?: return null
        return DownloadSupport.firstUrlIn(text)
    }
}
