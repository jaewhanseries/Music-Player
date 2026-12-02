package com.offlinemusic.player

import com.offlinemusic.player.ui.theme.YtmIcons
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.components.AddSongsSheet
import com.offlinemusic.player.ui.components.AddToPlaylistSheet
import com.offlinemusic.player.ui.components.MiniPlayer
import com.offlinemusic.player.ui.components.NowPlayingSheet
import com.offlinemusic.player.ui.components.PlaylistNameDialog
import com.offlinemusic.player.ui.components.QueueSheet
import com.offlinemusic.player.ui.components.SongInfoDialog
import com.offlinemusic.player.ui.screens.HomeScreen
import com.offlinemusic.player.ui.screens.LibraryScreen
import com.offlinemusic.player.ui.screens.PermissionScreen
import com.offlinemusic.player.ui.screens.PlaylistDetailScreen
import com.offlinemusic.player.ui.screens.SearchScreen
import com.offlinemusic.player.ui.theme.OfflineMusicTheme
import com.offlinemusic.player.ui.theme.YtmBackground
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant
import com.offlinemusic.player.ui.viewmodels.LibraryViewModel
import com.offlinemusic.player.ui.viewmodels.PlayerViewModel

class MainActivity : ComponentActivity() {

    private val libraryViewModel: LibraryViewModel by viewModels()
    private val playerViewModel: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OfflineMusicTheme {
                MusicApp(libraryViewModel, playerViewModel)
            }
        }
    }
}

private fun hasAudioPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicApp(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel
) {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val audioGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            result[Manifest.permission.READ_MEDIA_AUDIO] == true
        } else {
            result[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        }
        hasPermission = audioGranted
        if (audioGranted) libraryViewModel.refreshLibrary()
    }

    // Re-check on resume (user may have granted permission in Settings).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = hasAudioPermission(context)
                if (granted && !hasPermission) {
                    hasPermission = true
                    libraryViewModel.refreshLibrary()
                } else if (granted) {
                    hasPermission = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!hasPermission) {
        PermissionScreen(
            onRequestPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_MEDIA_AUDIO,
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    )
                } else {
                    permissionLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
                }
            }
        )
        return
    }

    val tracks by libraryViewModel.tracks.collectAsStateWithLifecycle()
    val playlists by libraryViewModel.playlists.collectAsStateWithLifecycle()
    val crossRefs by libraryViewModel.crossRefs.collectAsStateWithLifecycle()
    val playlistCovers by libraryViewModel.playlistCovers.collectAsStateWithLifecycle()
    val isScanning by libraryViewModel.isScanning.collectAsStateWithLifecycle()

    val currentTrack by playerViewModel.currentTrack.collectAsStateWithLifecycle()
    val isPlaying by playerViewModel.isPlaying.collectAsStateWithLifecycle()
    val positionMs by playerViewModel.positionMs.collectAsStateWithLifecycle()
    val durationMs by playerViewModel.durationMs.collectAsStateWithLifecycle()
    val shuffleEnabled by playerViewModel.shuffleEnabled.collectAsStateWithLifecycle()
    val repeatMode by playerViewModel.repeatMode.collectAsStateWithLifecycle()
    val queue by playerViewModel.queue.collectAsStateWithLifecycle()
    val queueIndex by playerViewModel.queueIndex.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        libraryViewModel.refreshLibrary()
        playerViewModel.attachListener()
    }

    val playlistCounts: Map<Long, Int> = remember(crossRefs) {
        crossRefs.groupBy { it.playlistId }.mapValues { it.value.size }
    }

    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var selectedPlaylistId by rememberSaveable { mutableLongStateOf(0L) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }
    var songInfoTrack by remember { mutableStateOf<Track?>(null) }
    var moreMenuTrack by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var addSongsTargetPlaylistId by remember { mutableStateOf<Long?>(null) }

    val selectedPlaylist: PlaylistEntity? = remember(playlists, selectedPlaylistId) {
        playlists.find { it.id == selectedPlaylistId }
    }

    Scaffold(
        containerColor = YtmBackground,
        bottomBar = {
            Column {
                val activeTrack = currentTrack
                if (activeTrack != null) {
                    MiniPlayer(
                        track = activeTrack,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        onClick = { showNowPlaying = true },
                        onPlayPause = { playerViewModel.togglePlayPause(context) },
                        onNext = { playerViewModel.next() }
                    )
                }
                NavigationBar(containerColor = YtmBackground) {
                    val items = listOf(
                        Triple(0, "Home", Icons.Filled.Home),
                        Triple(1, "Library", YtmIcons.LibraryMusic),
                        Triple(2, "Search", Icons.Filled.Search)
                    )
                    items.forEach { (index, label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == index && selectedPlaylistId == 0L,
                            onClick = {
                                selectedTab = index
                                selectedPlaylistId = 0L
                            },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = YtmPrimaryText,
                                selectedTextColor = YtmPrimaryText,
                                unselectedIconColor = YtmSecondaryText,
                                unselectedTextColor = YtmSecondaryText,
                                indicatorColor = YtmSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                selectedPlaylistId != 0L && selectedPlaylist != null -> {
                    val playlistTracks = remember(tracks, crossRefs, selectedPlaylistId) {
                        libraryViewModel.playlistTracks(selectedPlaylistId)
                    }
                    PlaylistDetailScreen(
                        playlist = selectedPlaylist,
                        tracksInOrder = playlistTracks,
                        currentTrackId = currentTrack?.id,
                        onBack = { selectedPlaylistId = 0L },
                        onPlayAll = { playerViewModel.playQueue(context, playlistTracks, 0) },
                        onShuffle = { playerViewModel.playQueue(context, playlistTracks, 0, shuffle = true) },
                        onTrackClick = { track ->
                            val idx = playlistTracks.indexOfFirst { it.id == track.id }
                            playerViewModel.playQueue(context, playlistTracks, idx.coerceAtLeast(0))
                        },
                        onTrackMore = { moreMenuTrack = it },
                        onRemoveTrack = { track ->
                            libraryViewModel.removeFromPlaylist(selectedPlaylistId, track.id)
                        },
                        onAddSongsClick = { addSongsTargetPlaylistId = selectedPlaylistId }
                    )
                }
                selectedTab == 0 -> {
                    HomeScreen(
                        tracks = tracks,
                        playlists = playlists,
                        playlistCovers = playlistCovers,
                        playlistCounts = playlistCounts,
                        isScanning = isScanning,
                        currentTrackId = currentTrack?.id,
                        onRefresh = { libraryViewModel.refreshLibrary() },
                        onTrackClick = { track -> playerViewModel.playSingle(context, track, tracks) },
                        onTrackMore = { moreMenuTrack = it },
                        onPlaylistClick = { selectedPlaylistId = it.id },
                        onCreatePlaylist = { showCreatePlaylist = true }
                    )
                }
                selectedTab == 1 -> {
                    LibraryScreen(
                        tracks = tracks,
                        playlists = playlists,
                        playlistCovers = playlistCovers,
                        playlistCounts = playlistCounts,
                        currentTrackId = currentTrack?.id,
                        onTrackClick = { track -> playerViewModel.playSingle(context, track, tracks) },
                        onTrackMore = { moreMenuTrack = it },
                        onPlaylistClick = { selectedPlaylistId = it.id },
                        onCreatePlaylist = { showCreatePlaylist = true },
                        onRenamePlaylist = { renameTarget = it },
                        onDeletePlaylist = { deleteTarget = it }
                    )
                }
                else -> {
                    SearchScreen(
                        tracks = tracks,
                        playlists = playlists,
                        playlistCovers = playlistCovers,
                        playlistCounts = playlistCounts,
                        currentTrackId = currentTrack?.id,
                        onTrackClick = { track -> playerViewModel.playSingle(context, track, tracks) },
                        onTrackMore = { moreMenuTrack = it },
                        onPlaylistClick = { selectedPlaylistId = it.id }
                    )
                }
            }
        }
    }

    // Full-screen Now Playing
    val nowPlayingTrack = currentTrack
    if (showNowPlaying && nowPlayingTrack != null) {
        NowPlayingSheet(
            track = nowPlayingTrack,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            onClose = { showNowPlaying = false },
            onPlayPause = { playerViewModel.togglePlayPause(context) },
            onNext = { playerViewModel.next() },
            onPrevious = { playerViewModel.previous() },
            onSeek = { playerViewModel.seekTo(it) },
            onToggleShuffle = { playerViewModel.toggleShuffle() },
            onCycleRepeat = { playerViewModel.cycleRepeat() },
            onQueueClick = { showQueue = true }
        )
    }

    // Song ⋮ menu: Add to Playlist / Play Next / Song Info
    val menuTrack = moreMenuTrack
    if (menuTrack != null) {
        DropdownMenu(
            expanded = true,
            onDismissRequest = { moreMenuTrack = null }
        ) {
            DropdownMenuItem(
                text = { Text("Add to Playlist") },
                onClick = {
                    addToPlaylistTrack = menuTrack
                    moreMenuTrack = null
                }
            )
            DropdownMenuItem(
                text = { Text("Play Next") },
                onClick = {
                    playerViewModel.playNext(context, menuTrack)
                    moreMenuTrack = null
                }
            )
            DropdownMenuItem(
                text = { Text("Song Info") },
                onClick = {
                    songInfoTrack = menuTrack
                    moreMenuTrack = null
                }
            )
        }
    }

    val addTrack = addToPlaylistTrack
    if (addTrack != null) {
        AddToPlaylistSheet(
            track = addTrack,
            playlists = playlists,
            existingPlaylistIds = libraryViewModel.playlistIdsForTrack(addTrack.id),
            onToggle = { playlistId, checked ->
                if (checked) {
                    libraryViewModel.addToPlaylist(playlistId, addTrack.id)
                } else {
                    libraryViewModel.removeFromPlaylist(playlistId, addTrack.id)
                }
            },
            onNewPlaylistClick = {
                addToPlaylistTrack = null
                showCreatePlaylist = true
            },
            onDismiss = { addToPlaylistTrack = null }
        )
    }

    if (showCreatePlaylist) {
        PlaylistNameDialog(
            title = "New playlist",
            confirmLabel = "Create",
            onConfirm = { name ->
                libraryViewModel.createPlaylist(name)
                showCreatePlaylist = false
            },
            onDismiss = { showCreatePlaylist = false }
        )
    }

    val rename = renameTarget
    if (rename != null) {
        PlaylistNameDialog(
            title = "Rename playlist",
            initialName = rename.name,
            confirmLabel = "Save",
            onConfirm = { name ->
                libraryViewModel.renamePlaylist(rename.id, name)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }

    val delete = deleteTarget
    if (delete != null) {
        PlaylistNameDialog(
            title = "Delete \"${delete.name}\"?",
            confirmLabel = "Delete",
            onConfirm = {
                libraryViewModel.deletePlaylist(delete.id)
                if (selectedPlaylistId == delete.id) selectedPlaylistId = 0L
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    val addSongsPlaylistId = addSongsTargetPlaylistId
    if (addSongsPlaylistId != null) {
        val existingIds = remember(crossRefs, addSongsPlaylistId) {
            crossRefs.filter { it.playlistId == addSongsPlaylistId }.map { it.trackId }.toSet()
        }
        AddSongsSheet(
            allTracks = tracks,
            existingTrackIds = existingIds,
            onAdd = { selectedIds ->
                libraryViewModel.addTracksToPlaylist(addSongsPlaylistId, selectedIds)
                addSongsTargetPlaylistId = null
            },
            onDismiss = { addSongsTargetPlaylistId = null }
        )
    }

    val infoTrack = songInfoTrack
    if (infoTrack != null) {
        SongInfoDialog(track = infoTrack, onDismiss = { songInfoTrack = null })
    }

    if (showQueue) {
        QueueSheet(
            queue = queue,
            currentIndex = queueIndex,
            onPlayIndex = { index ->
                playerViewModel.playQueueIndex(context, index)
                showQueue = false
            },
            onDismiss = { showQueue = false }
        )
    }

}
