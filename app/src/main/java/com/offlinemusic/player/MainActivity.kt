package com.offlinemusic.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.offlinemusic.player.ui.MusicAppRoot
import com.offlinemusic.player.ui.viewmodels.LibraryViewModel
import com.offlinemusic.player.ui.viewmodels.LyricsViewModel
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
        enableEdgeToEdge()
        // Offer last session's queue (paused) before the first frame: the mini-player shows it.
        playerViewModel.restoreQueue(applicationContext)
        setContent {
            MusicAppRoot(libraryViewModel, playerViewModel, lyricsViewModel)
        }
    }
}
