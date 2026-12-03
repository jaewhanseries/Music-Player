package com.offlinemusic.player

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.offlinemusic.player.ui.MusicAppRoot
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
    /** Follows the player's current song, so it is built with a factory that can reach the player. */
    private val lyricsViewModel: LyricsViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                LyricsViewModel(app, playerViewModel.currentTrack)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
            MusicAppRoot(libraryViewModel, playerViewModel, lyricsViewModel)
        }
    }
}
