package com.offlinemusic.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.offlinemusic.player.ui.MusicAppRoot
import com.offlinemusic.player.ui.viewmodels.LibraryViewModel
import com.offlinemusic.player.ui.viewmodels.PlayerViewModel

/**
 * Single-activity host. Both ViewModels are activity-scoped, so they survive rotation
 * and configuration changes; the shared ExoPlayer lives in [com.offlinemusic.player.playback.PlayerManager]
 * and the foreground [com.offlinemusic.player.playback.PlaybackService] keeps playback
 * alive independently of this activity's lifecycle.
 */
class MainActivity : ComponentActivity() {

    private val libraryViewModel: LibraryViewModel by viewModels()
    private val playerViewModel: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MusicAppRoot(libraryViewModel, playerViewModel)
        }
    }
}
