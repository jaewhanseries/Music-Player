package com.offlinemusic.player.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collectLatest
import com.offlinemusic.player.data.db.PlaylistEntity
import kotlinx.coroutines.delay
import com.offlinemusic.player.data.model.Album
import com.offlinemusic.player.data.model.Artist
import com.offlinemusic.player.data.model.Folder
import com.offlinemusic.player.data.model.findDuplicates
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.components.AddToPlaylistSheet
import com.offlinemusic.player.R
import com.offlinemusic.player.ui.components.ConfirmDialog
import com.offlinemusic.player.ui.components.ChoiceDialog
import com.offlinemusic.player.ui.components.EditSongInfoDialog
import com.offlinemusic.player.ui.components.ChoiceOption
import com.offlinemusic.player.data.tags.TagEditor
import com.offlinemusic.player.data.tags.TagWriteController
import com.offlinemusic.player.ui.components.LegalDialog
import com.offlinemusic.player.ui.components.RingtoneDialog
import com.offlinemusic.player.playback.PlaybackPrefs
import com.offlinemusic.player.ui.components.EqualizerSheet
import com.offlinemusic.player.ui.components.LastCrashDialog
import com.offlinemusic.player.ui.components.LyricsScreen
import com.offlinemusic.player.ui.components.MiniPlayer
import com.offlinemusic.player.ui.components.NowPlayingSheet
import com.offlinemusic.player.ui.components.PlaylistEditorSheet
import com.offlinemusic.player.ui.components.PlaylistEditorTarget
import com.offlinemusic.player.ui.components.PlaylistNameDialog
import com.offlinemusic.player.ui.components.QueueBottomSheet
import com.offlinemusic.player.ui.components.SongInfoDialog
import com.offlinemusic.player.ui.components.SleepTimerChoice
import com.offlinemusic.player.ui.components.SleepTimerDialog
import com.offlinemusic.player.ui.components.SongMenuAction
import com.offlinemusic.player.ui.components.rememberSleepTimerLabel
import com.offlinemusic.player.ui.screens.AlbumDetailScreen
import com.offlinemusic.player.ui.screens.ArtistDetailScreen
import com.offlinemusic.player.ui.screens.DuplicatesScreen
import com.offlinemusic.player.ui.screens.FolderDetailScreen
import com.offlinemusic.player.ui.screens.FreeMusicScreen
import com.offlinemusic.player.ui.screens.HomeScreen
import com.offlinemusic.player.ui.screens.LibraryScreen
import com.offlinemusic.player.ui.screens.PermissionScreen
import com.offlinemusic.player.ui.screens.PlaylistDetailScreen
import com.offlinemusic.player.ui.screens.SettingsScreen
import com.offlinemusic.player.ui.screens.SearchHistory
import com.offlinemusic.player.ui.screens.SmartSearchScreen
import com.offlinemusic.player.ui.theme.AmbientGlassBackground
import com.offlinemusic.player.ui.theme.GlassSurface
import com.offlinemusic.player.ui.theme.GlassTextPrimary
import com.offlinemusic.player.ui.theme.GlassTextSecondary
import com.offlinemusic.player.ui.theme.OfflineMusicTheme
import com.offlinemusic.player.ui.theme.ThemeSettings
import com.offlinemusic.player.ui.theme.rememberDynamicGlassColors
import com.offlinemusic.player.playback.BackgroundPlayback
import com.offlinemusic.player.playback.PlayHistoryStore
import com.offlinemusic.player.playback.SleepTimer
import com.offlinemusic.player.playback.SoundEqualizer
import com.offlinemusic.player.playback.SoundBoost
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.viewmodels.AppUpdateViewModel
import com.offlinemusic.player.ui.viewmodels.DownloadsViewModel
import com.offlinemusic.player.ui.viewmodels.LibraryViewModel
import com.offlinemusic.player.ui.viewmodels.LyricsUi
import com.offlinemusic.player.ui.viewmodels.LyricsViewModel
import com.offlinemusic.player.ui.viewmodels.PlayerViewModel
import kotlinx.coroutines.launch

private enum class Screen { Home, Library, Search, Settings, Duplicates, FreeMusic, Playlist, Album, Artist, Folder }

@Composable
fun MusicAppRoot(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    lyricsViewModel: LyricsViewModel,
    downloadsViewModel: DownloadsViewModel,
    appUpdateViewModel: AppUpdateViewModel,
    /** A link another app shared to Music; the download screen opens with it pre-filled. */
    sharedLink: String?,
    onSharedLinkConsumed: () -> Unit
) {
    // Dark unless the user picked Light (or Follow system on a light-mode phone) — see ThemeSettings.
    val themeMode by ThemeSettings.mode.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    OfflineMusicTheme(darkTheme = themeMode.isDark(systemDark)) {
        MusicApp(libraryViewModel, playerViewModel, lyricsViewModel, downloadsViewModel, appUpdateViewModel, sharedLink, onSharedLinkConsumed)
        // After a crash, the next launch shows what happened (read from disk, see CrashLog).
        LastCrashDialog()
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

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MusicApp(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    lyricsViewModel: LyricsViewModel,
    downloadsViewModel: DownloadsViewModel,
    appUpdateViewModel: AppUpdateViewModel,
    sharedLink: String?,
    onSharedLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val appUpdate by appUpdateViewModel.available.collectAsStateWithLifecycle()
    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    // "Keep music playing" check; re-evaluated on resume (the user may have changed settings).
    var backgroundStatus by remember { mutableStateOf(BackgroundPlayback.status(context)) }
    val backgroundHint = remember { BackgroundPlayback.brandHint() }

    val permissionLauncher = rememberLauncherForActivityResult(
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

    // Android 13+: the media notification (lock-screen / notification-shade controls) needs
    // POST_NOTIFICATIONS. New installs are asked together with the audio permission below;
    // installs that granted audio access before Music asked get the system prompt once here.
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        backgroundStatus = BackgroundPlayback.status(context)
    }
    LaunchedEffect(hasPermission) {
        if (hasPermission && BackgroundPlayback.shouldPromptNotificationPermission(context)) {
            BackgroundPlayback.markNotificationPermissionAsked(context)
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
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
                backgroundStatus = BackgroundPlayback.status(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!hasPermission) {
        PermissionScreen(
            onRequestPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    BackgroundPlayback.markNotificationPermissionAsked(context)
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

    // ---- Library state -------------------------------------------------------
    val tracks by libraryViewModel.tracks.collectAsStateWithLifecycle()
    val playlists by libraryViewModel.playlists.collectAsStateWithLifecycle()
    val crossRefs by libraryViewModel.crossRefs.collectAsStateWithLifecycle()
    val playlistCovers by libraryViewModel.playlistCovers.collectAsStateWithLifecycle()
    val isScanning by libraryViewModel.isScanning.collectAsStateWithLifecycle()
    val trackPlaylistCounts by libraryViewModel.playlistTrackCounts.collectAsStateWithLifecycle()
    val favoriteIds by libraryViewModel.favoriteIds.collectAsStateWithLifecycle()
    val albums by libraryViewModel.albums.collectAsStateWithLifecycle()
    val artists by libraryViewModel.artists.collectAsStateWithLifecycle()

    // ---- Player state (low-frequency values only) ----------------------------
    val currentTrack by playerViewModel.currentTrack.collectAsStateWithLifecycle()
    val isPlaying by playerViewModel.isPlaying.collectAsStateWithLifecycle()
    val isBuffering by playerViewModel.isBuffering.collectAsStateWithLifecycle()
    val shuffleEnabled by playerViewModel.shuffleEnabled.collectAsStateWithLifecycle()
    val repeatMode by playerViewModel.repeatMode.collectAsStateWithLifecycle()
    val queue by playerViewModel.queue.collectAsStateWithLifecycle()
    val queueIndex by playerViewModel.queueIndex.collectAsStateWithLifecycle()
    val librarySort by libraryViewModel.sortOption.collectAsStateWithLifecycle()
    // High-frequency progress is kept as State objects and read only inside the
    // mini-player / now-playing composables, so the ticker never invalidates this scope.
    val positionMs = playerViewModel.positionMs.collectAsStateWithLifecycle()
    val durationMs = playerViewModel.durationMs.collectAsStateWithLifecycle()

    // ---- Lyrics state ----------------------------------------------------------
    val lyrics by lyricsViewModel.currentLyrics.collectAsStateWithLifecycle()
    val lyricsBatch by lyricsViewModel.batch.collectAsStateWithLifecycle()
    val lyricsAutoFetch by lyricsViewModel.autoFetch.collectAsStateWithLifecycle()
    val lyricsWifiOnly by lyricsViewModel.wifiOnly.collectAsStateWithLifecycle()
    val soundBoostEnabled by SoundBoost.enabled.collectAsStateWithLifecycle()
    val soundBoostSupported = remember { SoundBoost.isSupported() }
    // Sleep timer (process-wide, see playback/SleepTimer): the Now Playing clock + pill and the dialog.
    val sleepEndsAt by SleepTimer.endsAtMs.collectAsStateWithLifecycle()
    val sleepAfterCurrent by SleepTimer.afterCurrentTrack.collectAsStateWithLifecycle()
    val sleepChosenMinutes by SleepTimer.chosenMinutes.collectAsStateWithLifecycle()
    // One tick per second, only while a timed sleep timer is running.
    val sleepNow by produceState(initialValue = System.currentTimeMillis(), key1 = sleepEndsAt != null) {
        while (sleepEndsAt != null) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val sleepRemaining: Long? = sleepEndsAt?.let { (it - sleepNow).coerceAtLeast(0L) }
    var showSleepTimer by rememberSaveable { mutableStateOf(false) }
    val openSleepTimer = { showSleepTimer = true }
    // Settings → Library → Find duplicates: recomputed whenever the library changes.
    val duplicateGroups = remember(tracks) {
        findDuplicates(tracks, { it.title }, { it.artist }, { it.durationMs }, { it.sizeBytes })
    }
    val duplicateSummary = when {
        duplicateGroups.isEmpty() -> "Every song exists once"
        else -> "${duplicateGroups.sumOf { it.copies.size }} songs in ${duplicateGroups.size} ${if (duplicateGroups.size == 1) "group" else "groups"}"
    }
    var showDuplicates by rememberSaveable { mutableStateOf(false) }
    // Home ⋮ / Settings → "Free music & downloads" (Jamendo search, link downloads).
    var showFreeMusic by rememberSaveable { mutableStateOf(false) }
    var freeMusicLink by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(sharedLink) {
        if (!sharedLink.isNullOrBlank()) {
            freeMusicLink = sharedLink
            showFreeMusic = true
            onSharedLinkConsumed()
        }
    }
    // Equalizer sheet (playback/SoundEqualizer): the band layout comes from the device.
    val equalizer by SoundEqualizer.state.collectAsStateWithLifecycle()
    var showEqualizer by rememberSaveable { mutableStateOf(false) }
    val equalizerLabel = when {
        !equalizer.supported -> "Not supported on this phone"
        !equalizer.enabled -> "Off"
        equalizer.presetName != null -> equalizer.presetName ?: ""
        else -> "Custom"
    }
    // Settings → Appearance (also what MusicAppRoot reads to pick the palette).
    val themeMode by ThemeSettings.mode.collectAsStateWithLifecycle()
    // Home's play-history sections (playback/PlayHistoryStore), resolved against the library.
    val playHistory by PlayHistoryStore.history.collectAsStateWithLifecycle()
    val recentlyPlayed = remember(tracks, playHistory) { playHistory.recentlyPlayed(tracks, { it.id }, 10) }
    val mostPlayed = remember(tracks, playHistory) { playHistory.mostPlayed(tracks, { it.id }, 10) }
    // Settings → Library → Hide short clips.
    val hideShortClips by libraryViewModel.hideShortClips.collectAsStateWithLifecycle()
    val shortClipCount by libraryViewModel.shortClipCount.collectAsStateWithLifecycle()
    // Lyrics belong to the song they were found for; never show another song's.
    val currentLyricsUi = currentTrack?.let { track -> lyrics?.takeIf { it.trackId == track.id } }

    LaunchedEffect(Unit) {
        libraryViewModel.refreshLibrary()
        playerViewModel.attachListener()
    }

    // ---- Snackbars (user feedback from both ViewModels) ----------------------
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(libraryViewModel, playerViewModel, lyricsViewModel, downloadsViewModel) {
        // collectLatest: a newer message replaces the one on screen instead of queueing
        // behind it, so liking several songs in a row doesn't stack a backlog of snackbars.
        launch {
            libraryViewModel.messages.collectLatest { showSnack(snackbarHostState, it) }
        }
        launch {
            downloadsViewModel.messages.collectLatest { showSnack(snackbarHostState, it) }
        }
        launch {
            playerViewModel.messages.collectLatest { showSnack(snackbarHostState, it) }
        }
        launch {
            lyricsViewModel.messages.collectLatest { showSnack(snackbarHostState, it) }
        }
    }

    // ---- Navigation / dialog state ------------------------------------------
    val playlistCounts: Map<Long, Int> = remember(crossRefs) {
        crossRefs.groupingBy { it.playlistId }.eachCount()
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedPlaylistId by rememberSaveable { mutableLongStateOf(0L) }
    var selectedAlbumId by rememberSaveable { mutableLongStateOf(0L) }
    var selectedArtistName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<PlaylistEditorTarget?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }
    var songInfoTrack by remember { mutableStateOf<Track?>(null) }
    /** "privacy" / "terms" while one of the legal texts is open (Settings → Privacy & about). */
    var legalDoc by remember { mutableStateOf<String?>(null) }
    /** Song whose info is being edited (Song info → Edit); the raw file tags are the starting point. */
    var editInfoTrack by remember { mutableStateOf<Track?>(null) }
    // Song info → "Also update the file's tags": the system's consent question, then the write
    // on a background thread (TagEditor). One write at a time; results arrive as snackbars.
    val tagWriteController = remember(context) {
        TagWriteController(context) { _, outcome ->
            when (outcome) {
                TagEditor.Outcome.WRITTEN -> {
                    libraryViewModel.notify(UiMessage("Tags written to the file. Other apps see them once Android has re-read it."))
                    libraryViewModel.refreshLibrary()
                }
                TagEditor.Outcome.CANCELLED ->
                    libraryViewModel.notify(UiMessage("The file was not changed — the names are saved in Music only."))
                TagEditor.Outcome.UNSUPPORTED_TAG ->
                    libraryViewModel.notify(UiMessage("This file's tags are in a form Music can't safely edit — the names are saved in Music only.", isError = true))
                TagEditor.Outcome.WRITE_FAILED ->
                    libraryViewModel.notify(UiMessage("Music was not allowed to change the file — the names are saved in Music only.", isError = true))
                TagEditor.Outcome.NOT_MP3 -> Unit
            }
        }
    }
    val tagWriteConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        tagWriteController.onConsentResult(result.resultCode == Activity.RESULT_OK)
    }
    // The controller asks for consent through the activity-result launcher, which only exists
    // after the controller here; wiring it once per composition keeps the two in step.
    SideEffect {
        tagWriteController.requestConsent = { sender -> tagWriteConsent.launch(IntentSenderRequest.Builder(sender).build()) }
    }
    /** Song being turned into a ringtone / alarm / notification sound (⋮ menu). */
    var ringtoneTrack by remember { mutableStateOf<Track?>(null) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showCrossfadeDialog by remember { mutableStateOf(false) }
    val playbackSpeed by PlaybackPrefs.speed.collectAsStateWithLifecycle()
    val crossfadeMs by PlaybackPrefs.crossfadeMs.collectAsStateWithLifecycle()
    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaylistEntity?>(null) }

    val selectedPlaylist: PlaylistEntity? = remember(playlists, selectedPlaylistId) {
        playlists.find { it.id == selectedPlaylistId }
    }
    val selectedAlbum: Album? = remember(albums, selectedAlbumId) {
        albums.find { it.id == selectedAlbumId }
    }
    val selectedArtist: Artist? = remember(artists, selectedArtistName) {
        artists.find { it.name == selectedArtistName }
    }
    // Folders come straight from the tracks' MediaStore paths — grouped once per library change.
    val folders: List<Folder> = remember(tracks) { Folder.from(tracks) }
    val selectedFolder: Folder? = remember(folders, selectedFolderPath) {
        folders.find { it.path == selectedFolderPath }
    }

    // Last non-null track so the mini-player / now-playing can animate *out*.
    val displayedTrack = remember { mutableStateOf<Track?>(null) }
    SideEffect { if (currentTrack != null) displayedTrack.value = currentTrack }

    // System back: dismiss overlays first instead of leaving the app. The dispatcher hands
    // back to the most recently registered enabled handler, so these run from the bottom-most
    // layer (pages) to the top-most (lyrics).
    BackHandler(enabled = selectedPlaylistId != 0L) { selectedPlaylistId = 0L }
    // Folder, album and artist pages can be stacked (folder → album → artist); back pops one level.
    // Registration order = stacking order: the last registered handler wins, so the top-most page
    // (album) is registered after the ones beneath it (folder, playlist).
    BackHandler(enabled = selectedFolderPath != null) { selectedFolderPath = null }
    BackHandler(enabled = selectedArtistName != null) { selectedArtistName = null }
    BackHandler(enabled = selectedAlbumId != 0L) { selectedAlbumId = 0L }
    BackHandler(enabled = showSettings) { showSettings = false }
    BackHandler(enabled = showDuplicates) { showDuplicates = false }
    BackHandler(enabled = showFreeMusic) { showFreeMusic = false }
    BackHandler(enabled = showNowPlaying) { showNowPlaying = false }
    BackHandler(enabled = showQueue) { showQueue = false }
    BackHandler(enabled = showLyrics) { showLyrics = false }

    val onTrackClick: (Track) -> Unit = { playerViewModel.playSingle(context, it, tracks) }
    val onToggleFavorite: (Track) -> Unit = { libraryViewModel.toggleFavorite(it) }
    val onTrackMenu: (Track, SongMenuAction) -> Unit = { track, action ->
        when (action) {
            SongMenuAction.ADD_TO_PLAYLIST -> addToPlaylistTrack = track
            SongMenuAction.TOGGLE_FAVORITE -> onToggleFavorite(track)
            SongMenuAction.PLAY_NEXT -> playerViewModel.playNext(context, track)
            SongMenuAction.ADD_TO_QUEUE -> playerViewModel.addToQueue(context, track)
            // Go to Album / Artist push the matching page on top of wherever the menu was
            // opened from; the BackHandlers above pop one level at a time.
            SongMenuAction.GO_TO_ALBUM -> if (albums.any { it.id == track.albumId }) {
                selectedAlbumId = track.albumId
            }
            SongMenuAction.GO_TO_ARTIST -> if (artists.any { it.name == track.artist }) {
                selectedArtistName = track.artist
                selectedAlbumId = 0L // same hand-off as tapping the artist on the album page
            }
            SongMenuAction.SHARE -> shareTrack(context, track)
            SongMenuAction.SONG_INFO -> songInfoTrack = track
            SongMenuAction.SET_AS_RINGTONE -> ringtoneTrack = track
        }
    }

    // Album and artist pages sit above playlists (the ⋮ "Go to Album / Artist" actions open
    // them from anywhere); the BackHandlers above pop one level at a time, deepest first.
    val screen: Screen = when {
        showFreeMusic -> Screen.FreeMusic
        showDuplicates -> Screen.Duplicates
        showSettings -> Screen.Settings
        selectedAlbumId != 0L && selectedAlbum != null -> Screen.Album
        selectedArtistName != null && selectedArtist != null -> Screen.Artist
        selectedFolderPath != null && selectedFolder != null -> Screen.Folder
        selectedPlaylistId != 0L && selectedPlaylist != null -> Screen.Playlist
        selectedTab == 0 -> Screen.Home
        selectedTab == 1 -> Screen.Library
        else -> Screen.Search
    }

    // ---- Adaptive glass: Palette colours of the playing artwork drive the ambient mesh
    // behind the whole app (see ui/theme/GlassTheme.kt + AmbientBackground.kt).
    val darkMode = themeMode.isDark(isSystemInDarkTheme())
    val glassColors = rememberDynamicGlassColors(track = currentTrack, darkMode = darkMode)
    // A pushed page (playlist/album/artist/folder) clears the tab highlight, as before.
    val navSelectedTab = if (selectedPlaylistId == 0L && selectedAlbumId == 0L &&
        selectedArtistName == null && selectedFolderPath == null
    ) selectedTab else -1

    AmbientGlassBackground(glassColors = glassColors, darkMode = darkMode) {
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column {
                AnimatedVisibility(
                    visible = currentTrack != null,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    displayedTrack.value?.let { track ->
                        MiniPlayer(
                            track = track,
                            isPlaying = isPlaying,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            onClick = { showNowPlaying = true },
                            onPlayPause = { playerViewModel.togglePlayPause(context) },
                            onNext = { playerViewModel.next() },
                            showLyricsChip = currentLyricsUi?.hasSyncedLyrics == true,
                            onLyricsClick = { showLyrics = true },
                            onQueueClick = { showQueue = true }
                        )
                    }
                }
                GlassNavigationBar(
                    selectedTab = navSelectedTab,
                    onTabSelected = { index ->
                        selectedTab = index
                        selectedPlaylistId = 0L
                        selectedAlbumId = 0L
                        selectedArtistName = null
                        selectedFolderPath = null
                    }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Crossfade(
                targetState = screen,
                animationSpec = tween(durationMillis = 220),
                label = "screen"
            ) { current ->
                when (current) {
                    Screen.Playlist -> selectedPlaylist?.let { playlist ->
                        val playlistTracks = remember(tracks, crossRefs, playlist.id) {
                            libraryViewModel.playlistTracks(playlist)
                        }
                        PlaylistDetailScreen(
                            playlist = playlist,
                            tracksInOrder = playlistTracks,
                            currentTrackId = currentTrack?.id,
                            isPlaying = isPlaying,
                            favoriteIds = favoriteIds,
                            onToggleFavorite = onToggleFavorite,
                            onBack = { selectedPlaylistId = 0L },
                            onPlayAll = { playerViewModel.playQueue(context, playlistTracks, 0) },
                            onShuffle = { playerViewModel.playQueue(context, playlistTracks, 0, shuffle = true) },
                            onTrackClick = { track ->
                                val idx = playlistTracks.indexOfFirst { it.id == track.id }
                                playerViewModel.playQueue(context, playlistTracks, idx.coerceAtLeast(0))
                            },
                            onTrackMenu = onTrackMenu,
                            onRemoveTrack = { track ->
                                libraryViewModel.removeFromPlaylist(playlist.id, track.id, playlist.name, track.title)
                            },
                            onReorder = { ids -> libraryViewModel.reorderPlaylist(playlist.id, ids) },
                            onSortChange = { libraryViewModel.setPlaylistSort(playlist.id, it) },
                            onAddSongsClick = {
                                editorTarget = PlaylistEditorTarget.AddSongs(playlist.id, playlist.name)
                            }
                        )
                    }

                    Screen.Album -> selectedAlbum?.let { album ->
                        AlbumDetailScreen(
                            album = album,
                            currentTrackId = currentTrack?.id,
                            isPlaying = isPlaying,
                            favoriteIds = favoriteIds,
                            onToggleFavorite = onToggleFavorite,
                            onBack = { selectedAlbumId = 0L },
                            onPlayAll = { playerViewModel.playQueue(context, album.tracks, 0) },
                            onShuffle = { playerViewModel.playQueue(context, album.tracks, 0, shuffle = true) },
                            onTrackClick = { track ->
                                val index = album.tracks.indexOfFirst { it.id == track.id }
                                playerViewModel.playQueue(context, album.tracks, index.coerceAtLeast(0))
                            },
                            onTrackMenu = onTrackMenu,
                            // Compilations have no single artist page to go to.
                            onArtistClick = if (album.isVariousArtists) {
                                null
                            } else {
                                {
                                    selectedArtistName = album.artist
                                    selectedAlbumId = 0L
                                }
                            }
                        )
                    }

                    Screen.Artist -> selectedArtist?.let { artist ->
                        ArtistDetailScreen(
                            artist = artist,
                            currentTrackId = currentTrack?.id,
                            isPlaying = isPlaying,
                            favoriteIds = favoriteIds,
                            onToggleFavorite = onToggleFavorite,
                            onBack = { selectedArtistName = null },
                            onPlayAll = { playerViewModel.playQueue(context, artist.tracks, 0) },
                            onShuffle = { playerViewModel.playQueue(context, artist.tracks, 0, shuffle = true) },
                            onTrackClick = { track ->
                                val index = artist.tracks.indexOfFirst { it.id == track.id }
                                playerViewModel.playQueue(context, artist.tracks, index.coerceAtLeast(0))
                            },
                            onTrackMenu = onTrackMenu,
                            onAlbumClick = { selectedAlbumId = it.id }
                        )
                    }

                    Screen.FreeMusic -> FreeMusicScreen(
                        downloadsViewModel = downloadsViewModel,
                        initialLink = freeMusicLink,
                        onBack = { showFreeMusic = false }
                    )

                    Screen.Duplicates -> DuplicatesScreen(
                        groups = duplicateGroups,
                        isScanning = isScanning,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        onTrackClick = onTrackClick,
                        onRescan = { libraryViewModel.refreshLibrary() },
                        onBack = { showDuplicates = false }
                    )

                    Screen.Settings -> SettingsScreen(
                        themeMode = themeMode,
                        onThemeMode = { ThemeSettings.setMode(context, it) },
                        soundBoostEnabled = soundBoostEnabled,
                        soundBoostSupported = soundBoostSupported,
                        onToggleSoundBoost = { SoundBoost.setEnabled(context, !soundBoostEnabled) },
                        backgroundStatus = backgroundStatus,
                        backgroundHint = backgroundHint,
                        onFixNotifications = {
                            val activity = context as? Activity
                            if (activity != null && BackgroundPlayback.canAskNotificationPermissionAgain(activity)) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                BackgroundPlayback.openNotificationSettings(context)
                            }
                        },
                        onFixBattery = { BackgroundPlayback.requestIgnoreBatteryOptimizations(context) },
                        lyricsAutoFetch = lyricsAutoFetch,
                        lyricsWifiOnly = lyricsWifiOnly,
                        lyricsBatch = lyricsBatch,
                        onToggleLyricsAutoFetch = { lyricsViewModel.setAutoFetch(!lyricsAutoFetch) },
                        onToggleLyricsWifiOnly = { lyricsViewModel.setWifiOnly(!lyricsWifiOnly) },
                        onStartLyricsBatch = { lyricsViewModel.startBatch(tracks) },
                        onCancelLyricsBatch = { lyricsViewModel.cancelBatch() },
                        songCount = tracks.size,
                        isScanning = isScanning,
                        onRescan = { libraryViewModel.refreshLibrary() },
                        sleepTimerLabel = rememberSleepTimerLabel(sleepRemaining, sleepAfterCurrent),
                        onSleepTimerClick = openSleepTimer,
                        hideShortClips = hideShortClips,
                        shortClipCount = shortClipCount,
                        onToggleHideShortClips = { libraryViewModel.setHideShortClips(!hideShortClips) },
                        playedCount = playHistory.entries.size,
                        onClearPlayHistory = { PlayHistoryStore.clear() },
                        equalizerLabel = equalizerLabel,
                        equalizerEnabled = equalizer.enabled,
                        onOpenEqualizer = { showEqualizer = true },
                        playlistCount = playlists.size,
                        duplicateSummary = duplicateSummary,
                        onOpenDuplicates = { showDuplicates = true },
                        onOpenFreeMusic = { showFreeMusic = true },
                        checkForUpdates = appUpdateViewModel.checkEnabled.collectAsStateWithLifecycle().value,
                        onToggleCheckForUpdates = { appUpdateViewModel.setCheckEnabled(!appUpdateViewModel.checkEnabled.value) },
                        onExportPlaylists = { libraryViewModel.exportPlaylists(it) },
                        onImportPlaylists = { libraryViewModel.importPlaylists(it) },
                        onExportM3u = { libraryViewModel.exportM3u(it) },
                        onImportM3u = { libraryViewModel.importM3u(it) },
                        speedLabel = PlaybackPrefs.speedLabel(playbackSpeed),
                        onSpeedClick = { showSpeedDialog = true },
                        crossfadeLabel = PlaybackPrefs.crossfadeLabel(crossfadeMs),
                        onCrossfadeClick = { showCrossfadeDialog = true },
                        onOpenPrivacy = { legalDoc = "privacy" },
                        onOpenTerms = { legalDoc = "terms" },
                        onClearRecentSearches = {
                            SearchHistory.clear(context)
                            libraryViewModel.notify(UiMessage("Recent searches cleared"))
                        },
                        onClearLyricsCache = {
                            lyricsViewModel.clearCache()
                            libraryViewModel.notify(UiMessage("Lyrics cache cleared"))
                        },
                        onBack = { showSettings = false }
                    )

                    Screen.Folder -> selectedFolder?.let { folder ->
                        FolderDetailScreen(
                            folder = folder,
                            currentTrackId = currentTrack?.id,
                            isPlaying = isPlaying,
                            favoriteIds = favoriteIds,
                            onToggleFavorite = onToggleFavorite,
                            onBack = { selectedFolderPath = null },
                            onPlayAll = { playerViewModel.playQueue(context, folder.tracks, 0) },
                            onShuffle = { playerViewModel.playQueue(context, folder.tracks, 0, shuffle = true) },
                            onTrackClick = { track ->
                                val index = folder.tracks.indexOfFirst { it.id == track.id }
                                playerViewModel.playQueue(context, folder.tracks, index.coerceAtLeast(0))
                            },
                            onTrackMenu = onTrackMenu
                        )
                    }

                    Screen.Home -> HomeScreen(
                        appUpdate = appUpdate,
                        onDismissUpdate = { appUpdate?.let(appUpdateViewModel::dismiss) },
                        tracks = tracks,
                        playlists = playlists,
                        playlistCovers = playlistCovers,
                        playlistCounts = playlistCounts,
                        isScanning = isScanning,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        onRefresh = { libraryViewModel.refreshLibrary() },
                        onShuffleAll = {
                            if (tracks.isNotEmpty()) {
                                playerViewModel.playQueue(context, tracks, tracks.indices.random(), shuffle = true)
                            }
                        },
                        onTrackClick = onTrackClick,
                        onTrackMenu = onTrackMenu,
                        onToggleFavorite = onToggleFavorite,
                        onPlaylistClick = { selectedPlaylistId = it.id },
                        onCreatePlaylist = { editorTarget = PlaylistEditorTarget.Create() },
                        lyricsBatch = lyricsBatch,
                        lyricsAutoFetch = lyricsAutoFetch,
                        lyricsWifiOnly = lyricsWifiOnly,
                        onStartLyricsBatch = { lyricsViewModel.startBatch(tracks) },
                        onCancelLyricsBatch = { lyricsViewModel.cancelBatch() },
                        onToggleLyricsAutoFetch = { lyricsViewModel.setAutoFetch(!lyricsAutoFetch) },
                        onToggleLyricsWifiOnly = { lyricsViewModel.setWifiOnly(!lyricsWifiOnly) },
                        soundBoostEnabled = soundBoostEnabled,
                        soundBoostSupported = soundBoostSupported,
                        onToggleSoundBoost = { SoundBoost.setEnabled(context, !soundBoostEnabled) },
                        backgroundStatus = backgroundStatus,
                        backgroundHint = backgroundHint,
                        onFixNotifications = {
                            // System dialog while Android still shows it; settings page afterwards.
                            val activity = context as? Activity
                            if (activity != null && BackgroundPlayback.canAskNotificationPermissionAgain(activity)) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                BackgroundPlayback.openNotificationSettings(context)
                            }
                        },
                        onFixBattery = { BackgroundPlayback.requestIgnoreBatteryOptimizations(context) },
                        onDismissBackgroundCard = {
                            BackgroundPlayback.dismiss(context)
                            backgroundStatus = BackgroundPlayback.status(context)
                        },
                        onOpenSettings = { showSettings = true },
                        onOpenFreeMusic = { showFreeMusic = true },
                        recentlyPlayed = recentlyPlayed,
                        mostPlayed = mostPlayed
                    )

                    Screen.Library -> LibraryScreen(
                        tracks = tracks,
                        albums = albums,
                        artists = artists,
                        folders = folders,
                        playlists = playlists,
                        playlistCovers = playlistCovers,
                        playlistCounts = playlistCounts,
                        isScanning = isScanning,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        onTrackClick = onTrackClick,
                        onTrackMenu = onTrackMenu,
                        onToggleFavorite = onToggleFavorite,
                        onAlbumClick = { selectedAlbumId = it.id },
                        onArtistClick = { selectedArtistName = it.name },
                        onFolderClick = { selectedFolderPath = it.path },
                        onPlaylistClick = { selectedPlaylistId = it.id },
                        onCreatePlaylist = { editorTarget = PlaylistEditorTarget.Create() },
                        onAddSongsToPlaylist = { editorTarget = PlaylistEditorTarget.AddSongs(it.id, it.name) },
                        onRenamePlaylist = { renameTarget = it },
                        onDeletePlaylist = { deleteTarget = it },
                        sortOption = librarySort,
                        onSortChange = libraryViewModel::setSortOption
                    )

                    Screen.Search -> {
                        // Cached lyric lines for the "In Lyrics" filter; re-read every time
                        // the search tab is entered so new lookups show up.
                        val lyricIndex by produceState(initialValue = emptyMap<Long, List<String>>()) {
                            value = lyricsViewModel.searchIndex()
                        }
                        SmartSearchScreen(
                            tracks = tracks,
                            albums = albums,
                            artists = artists,
                            playlists = playlists,
                            playlistCovers = playlistCovers,
                            playlistCounts = playlistCounts,
                            currentTrackId = currentTrack?.id,
                            isPlaying = isPlaying,
                            favoriteIds = favoriteIds,
                            lyricLines = lyricIndex,
                            onTrackClick = onTrackClick,
                            onTrackMenu = onTrackMenu,
                            onToggleFavorite = onToggleFavorite,
                            onAddToQueue = { playerViewModel.addToQueue(context, it) },
                            onPlaylistClick = { selectedPlaylistId = it.id },
                            onAlbumClick = { selectedAlbumId = it.id },
                            onArtistClick = { selectedArtistName = it.name }
                        )
                    }
                }
            }
        }
    }

    // ---- Full-screen Now Playing (slides up over everything) -----------------
    AnimatedVisibility(
        visible = showNowPlaying && currentTrack != null,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
    ) {
        val track = displayedTrack.value
        if (track != null) {
            NowPlayingSheet(
                track = track,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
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
                onQueueClick = { showQueue = true },
                onLyricsClick = { showLyrics = true },
                isFavorite = track.id in favoriteIds,
                onToggleFavorite = { onToggleFavorite(track) },
                sleepTimerActive = SleepTimer.isActive,
                sleepTimerLabel = rememberSleepTimerLabel(sleepRemaining, sleepAfterCurrent),
                onSleepTimerClick = openSleepTimer
            )
        }
    }

    if (showEqualizer) {
        EqualizerSheet(
            state = equalizer,
            onEnabled = { SoundEqualizer.setEnabled(it) },
            onBandLevel = { band, level -> SoundEqualizer.setBandLevel(band, level) },
            onPreset = { SoundEqualizer.applyPreset(it) },
            onDismiss = {
                SoundEqualizer.persist()
                showEqualizer = false
            }
        )
    }

    if (showSleepTimer) {
        SleepTimerDialog(
            afterCurrentTrack = sleepAfterCurrent,
            remainingMs = sleepRemaining,
            chosenMinutes = sleepChosenMinutes,
            onSelect = { choice ->
                showSleepTimer = false
                when (choice) {
                    SleepTimerChoice.AfterCurrentTrack -> SleepTimer.startAfterCurrentTrack()
                    is SleepTimerChoice.Minutes -> SleepTimer.start(choice.minutes)
                }
            },
            onTurnOff = {
                SleepTimer.cancel()
                showSleepTimer = false
            },
            onDismiss = { showSleepTimer = false }
        )
    }

    // ---- Full-screen lyrics (fades in over Now Playing) ------------------------
    AnimatedVisibility(
        visible = showLyrics && currentTrack != null,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        val track = displayedTrack.value
        if (track != null) {
            LyricsScreen(
                track = track,
                lyrics = currentLyricsUi ?: LyricsUi(trackId = track.id),
                positionMs = positionMs,
                durationMs = durationMs,
                isPlaying = isPlaying,
                onClose = { showLyrics = false },
                onSeek = { playerViewModel.seekTo(it) },
                onPlayPause = { playerViewModel.togglePlayPause(context) },
                onPrevious = { playerViewModel.previous() },
                onNext = { playerViewModel.next() },
                onQueueClick = { showQueue = true },
                onFetch = { lyricsViewModel.fetch(track, userInitiated = true, force = true) }
            )
        }
    }

    // ---- Sheets & dialogs ----------------------------------------------------
    addToPlaylistTrack?.let { track ->
        val existingIds = remember(crossRefs, track.id) {
            crossRefs.filter { it.trackId == track.id }.map { it.playlistId }.toSet()
        }
        AddToPlaylistSheet(
            track = track,
            playlists = playlists,
            playlistCovers = playlistCovers,
            playlistCounts = playlistCounts,
            existingPlaylistIds = existingIds,
            onToggle = { playlistId, checked ->
                val name = playlists.find { it.id == playlistId }?.name.orEmpty()
                if (checked) {
                    libraryViewModel.addToPlaylist(playlistId, name, track)
                } else {
                    libraryViewModel.removeFromPlaylist(playlistId, track.id, name, track.title)
                }
            },
            onNewPlaylistClick = {
                // Keep the song: the new playlist opens with it already ticked.
                addToPlaylistTrack = null
                editorTarget = PlaylistEditorTarget.Create(setOf(track.id))
            },
            onDismiss = { addToPlaylistTrack = null }
        )
    }

    editorTarget?.let { target ->
        val tracksInTarget = remember(crossRefs, target) {
            (target as? PlaylistEditorTarget.AddSongs)?.let { add ->
                crossRefs.filter { it.playlistId == add.playlistId }.map { it.trackId }.toSet()
            } ?: emptySet()
        }
        PlaylistEditorSheet(
            target = target,
            tracks = tracks,
            tracksInTarget = tracksInTarget,
            playlistCountByTrack = trackPlaylistCounts,
            existingPlaylistNames = playlists.map { it.name },
            onCreatePlaylist = { name, ids ->
                libraryViewModel.createPlaylist(name, ids) { id ->
                    editorTarget = null
                    selectedTab = 1
                    selectedPlaylistId = id
                }
            },
            onAddSongs = { playlistId, ids ->
                val name = (target as? PlaylistEditorTarget.AddSongs)?.playlistName.orEmpty()
                libraryViewModel.addTracksToPlaylist(playlistId, name, ids)
                editorTarget = null
            },
            onDismiss = { editorTarget = null }
        )
    }

    renameTarget?.let { playlist ->
        PlaylistNameDialog(
            title = "Rename playlist",
            initialName = playlist.name,
            confirmLabel = "Save",
            onConfirm = { name ->
                libraryViewModel.renamePlaylist(playlist.id, name)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }

    deleteTarget?.let { playlist ->
        ConfirmDialog(
            title = "Delete playlist?",
            text = "“${playlist.name}” and its song list will be removed. Your music files are not affected.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                libraryViewModel.deletePlaylist(playlist.id, playlist.name)
                if (selectedPlaylistId == playlist.id) selectedPlaylistId = 0L
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    songInfoTrack?.let { track ->
        val overridden = libraryViewModel.isOverridden(track.id)
        SongInfoDialog(
            track = track,
            overridden = overridden,
            onEdit = {
                songInfoTrack = null
                editInfoTrack = track
            },
            onReset = if (overridden) {
                {
                    libraryViewModel.clearTrackOverride(track.id)
                    libraryViewModel.rawTrack(track.id)?.let { raw ->
                        playerViewModel.updateTrackInfo(track.id, raw.title, raw.artist, raw.album)
                        playerViewModel.refreshTrackInfo(raw)
                    }
                    songInfoTrack = null
                }
            } else {
                null
            },
            onDismiss = { songInfoTrack = null }
        )
    }

    ringtoneTrack?.let { track ->
        RingtoneDialog(track = track, onDismiss = { ringtoneTrack = null })
    }

    editInfoTrack?.let { track ->
        // Start from the file's own tags (what the user would want to correct), not from an
        // earlier correction of ours.
        val raw = libraryViewModel.rawTrack(track.id) ?: track
        EditSongInfoDialog(
            track = track,
            initialTitle = raw.title,
            initialArtist = raw.artist,
            initialAlbum = raw.album,
            canWriteFile = TagEditor.supported() && TagEditor.isMp3(raw.mimeType, raw.dataPath),
            onSave = { title, artist, album, writeFile ->
                // Blank fields fall back to the file's tags, exactly as the library will show them.
                val updated = raw.copy(
                    title = title.trim().ifBlank { raw.title },
                    artist = artist.trim().ifBlank { raw.artist },
                    album = album.trim().ifBlank { raw.album }
                )
                libraryViewModel.setTrackOverride(track, title, artist, album)
                playerViewModel.updateTrackInfo(track.id, updated.title, updated.artist, updated.album)
                playerViewModel.refreshTrackInfo(updated)
                editInfoTrack = null
                // Blank = keep the file's own tag for that field, exactly as in Music's lists.
                if (writeFile) {
                    tagWriteController.start(
                        track,
                        title.trim().ifBlank { null },
                        artist.trim().ifBlank { null },
                        album.trim().ifBlank { null }
                    )
                }
            },
            onDismiss = { editInfoTrack = null }
        )
    }

    if (showSpeedDialog) {
        ChoiceDialog(
            title = "Playback speed",
            options = PlaybackPrefs.SPEEDS.map { speed ->
                ChoiceOption(speed, if (speed == 1f) "Normal" else "${PlaybackPrefs.formatSpeed(speed)}×")
            },
            selected = playbackSpeed,
            onSelect = { PlaybackPrefs.setSpeed(context, it) },
            onDismiss = { showSpeedDialog = false },
            footer = "Pitch stays the same: a slowed song does not get deeper, a faster one does not get higher."
        )
    }

    if (showCrossfadeDialog) {
        ChoiceDialog(
            title = "Crossfade",
            options = PlaybackPrefs.CROSSFADE_CHOICES_MS.map { ms -> ChoiceOption(ms, PlaybackPrefs.crossfadeLabel(ms)) },
            selected = crossfadeMs,
            onSelect = { PlaybackPrefs.setCrossfade(context, it) },
            onDismiss = { showCrossfadeDialog = false },
            footer = "The last seconds of a song overlap the first seconds of the next one. Takes effect from the next song."
        )
    }

    legalDoc?.let { doc ->
        val privacy = doc == "privacy"
        LegalDialog(
            title = if (privacy) "Privacy policy" else "Terms of use",
            markdownRes = if (privacy) R.raw.privacy_policy else R.raw.terms_of_service,
            onDismiss = { legalDoc = null }
        )
    }

    if (showQueue) {
        QueueBottomSheet(
            queue = queue,
            currentIndex = queueIndex,
            isPlaying = isPlaying,
            onPlayIndex = { index ->
                playerViewModel.playQueueIndex(context, index)
                showQueue = false
            },
            onRemoveIndex = { playerViewModel.removeFromQueue(it) },
            onMove = { from, to -> playerViewModel.moveQueueItem(from, to) },
            onClearUpcoming = { playerViewModel.clearUpcoming() },
            onDismiss = { showQueue = false }
        )
    }
    } // AmbientGlassBackground
}

private suspend fun showSnack(
    host: SnackbarHostState,
    message: UiMessage
) {
    val result = host.showSnackbar(
        message = message.text,
        actionLabel = message.actionLabel,
        withDismissAction = message.actionLabel == null,
        duration = if (message.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
    )
    if (result == SnackbarResult.ActionPerformed) {
        message.onAction?.invoke()
    }
}

/**
 * Hands the audio file to another app (share sheet). MediaStore content URIs are readable by
 * the receiver because of FLAG_GRANT_READ_URI_PERMISSION; no file copy needed.
 */
private fun shareTrack(context: Context, track: Track) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = track.mimeType.ifBlank { "audio/*" }
        putExtra(Intent.EXTRA_STREAM, track.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(send, "Share \"${track.title}\""))
    }
}

/**
 * The three-tab navigation as one floating frosted-glass pill, inset from the screen
 * edges (replaces the flat Material NavigationBar). [selectedTab] is -1 while a page is
 * pushed on top of a tab, exactly like the previous indicator logic.
 */
@Composable
private fun GlassNavigationBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    val items = listOf(
        Triple(0, "Home", Icons.Filled.Home as ImageVector),
        Triple(1, "Library", YtmIcons.LibraryMusic),
        Triple(2, "Search", Icons.Filled.Search as ImageVector)
    )
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(28.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { (index, label, icon) ->
                GlassNavItem(
                    label = label,
                    icon = icon,
                    selected = selectedTab == index,
                    onClick = { onTabSelected(index) }
                )
            }
        }
    }
}

/** One destination inside the glass navigation pill: indicator bar, icon, label. */
@Composable
private fun GlassNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            // selectable + Role.Tab: TalkBack announces the destination AND whether
            // this tab is currently selected (plain clickable announces neither).
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(horizontal = 22.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Selected marker: a short bright hairline above the icon.
        Box(
            modifier = Modifier
                .height(3.dp)
                .width(18.dp)
                .clip(RoundedCornerShape(50))
                .background(if (selected) GlassTextPrimary else Color.Transparent)
        )
        Spacer(Modifier.height(5.dp))
        Icon(
            icon,
            contentDescription = label,
            tint = if (selected) GlassTextPrimary else GlassTextSecondary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) GlassTextPrimary else GlassTextSecondary
        )
    }
}
