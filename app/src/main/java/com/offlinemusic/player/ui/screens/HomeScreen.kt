package com.offlinemusic.player.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.components.BackgroundPlaybackCard
import com.offlinemusic.player.ui.components.UpdateCard
import com.offlinemusic.player.update.AppUpdate
import com.offlinemusic.player.ui.components.PlaylistCoverGrid
import com.offlinemusic.player.ui.components.SongListSkeleton
import com.offlinemusic.player.ui.components.SongMenuAction
import com.offlinemusic.player.ui.components.SongRow
import com.offlinemusic.player.ui.components.TrackArtwork
import com.offlinemusic.player.playback.BackgroundStatus
import com.offlinemusic.player.ui.pluralSongs
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmOnAccent
import com.offlinemusic.player.ui.theme.YtmBackground
import com.offlinemusic.player.ui.theme.YtmDivider
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurface
import com.offlinemusic.player.ui.theme.YtmSurfaceElevated
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import com.offlinemusic.player.ui.viewmodels.LyricsBatchState
import java.util.Calendar

@Composable
fun HomeScreen(
    tracks: List<Track>,
    playlists: List<PlaylistEntity>,
    playlistCovers: Map<Long, List<Track>>,
    playlistCounts: Map<Long, Int>,
    isScanning: Boolean,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    onRefresh: () -> Unit,
    onShuffleAll: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: (Track, SongMenuAction) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlaylistClick: (PlaylistEntity) -> Unit,
    onCreatePlaylist: () -> Unit,
    // Lyrics: whole-library lookup and its two settings live in the header's ⋮ menu.
    lyricsBatch: LyricsBatchState? = null,
    lyricsAutoFetch: Boolean = true,
    lyricsWifiOnly: Boolean = true,
    onStartLyricsBatch: () -> Unit = {},
    onCancelLyricsBatch: () -> Unit = {},
    onToggleLyricsAutoFetch: () -> Unit = {},
    onToggleLyricsWifiOnly: () -> Unit = {},
    // Sound boost (Home ⋮) and the "Keep music playing in the background" check card.
    soundBoostEnabled: Boolean = false,
    soundBoostSupported: Boolean = true,
    onToggleSoundBoost: () -> Unit = {},
    backgroundStatus: BackgroundStatus? = null,
    backgroundHint: String? = null,
    onFixNotifications: () -> Unit = {},
    onFixBattery: () -> Unit = {},
    onDismissBackgroundCard: () -> Unit = {},
    // A newer release on GitHub (checked when the app opens; Settings → Privacy & about).
    appUpdate: AppUpdate? = null,
    onDismissUpdate: () -> Unit = {},
    // Home ⋮ → Settings: the full page with every switch (this menu keeps the quick ones).
    onOpenSettings: () -> Unit = {},
    // Home ⋮ → "Downloads": download-from-a-link.
    onOpenFreeMusic: () -> Unit = {},
    // From the play history (playback/PlayHistoryStore); both sections hide while empty.
    recentlyPlayed: List<Track> = emptyList(),
    mostPlayed: List<Track> = emptyList()
) {
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    var lyricsMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "OFFLINE MUSIC",
                    color = YtmAccentText,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.4.sp
                )
                Spacer(Modifier.height(3.dp))
                Text(greeting, color = YtmPrimaryText, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (tracks.isEmpty()) "Your library" else "${pluralSongs(tracks.size)} · on this device",
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (tracks.isNotEmpty()) {
                PillButton(icon = YtmIcons.Shuffle, label = "Shuffle", onClick = onShuffleAll)
                Spacer(Modifier.width(4.dp))
            }
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = YtmPrimaryText,
                    strokeWidth = 2.5.dp
                )
                Spacer(Modifier.width(16.dp))
            } else {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Rescan library", tint = YtmPrimaryText)
                }
            }
            Box {
                IconButton(onClick = { lyricsMenuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = YtmPrimaryText)
                }
                DropdownMenu(
                    expanded = lyricsMenuExpanded,
                    onDismissRequest = { lyricsMenuExpanded = false },
                    containerColor = YtmSurfaceElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null, tint = YtmSecondaryText) },
                        onClick = {
                            lyricsMenuExpanded = false
                            onOpenSettings()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Downloads") },
                        leadingIcon = { Icon(YtmIcons.Headphones, contentDescription = null, tint = YtmSecondaryText) },
                        onClick = {
                            lyricsMenuExpanded = false
                            onOpenFreeMusic()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Get lyrics for all songs") },
                        enabled = lyricsBatch == null && tracks.isNotEmpty(),
                        onClick = {
                            lyricsMenuExpanded = false
                            onStartLyricsBatch()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Find lyrics when a song plays") },
                        trailingIcon = {
                            if (lyricsAutoFetch) Icon(Icons.Filled.Check, contentDescription = null, tint = YtmAccent)
                        },
                        onClick = {
                            lyricsMenuExpanded = false
                            onToggleLyricsAutoFetch()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Lyrics over mobile data") },
                        trailingIcon = {
                            if (!lyricsWifiOnly) Icon(Icons.Filled.Check, contentDescription = null, tint = YtmAccent)
                        },
                        onClick = {
                            lyricsMenuExpanded = false
                            onToggleLyricsWifiOnly()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(if (soundBoostSupported) "Sound boost (2×)" else "Sound boost — not supported on this phone")
                        },
                        enabled = soundBoostSupported,
                        trailingIcon = {
                            if (soundBoostEnabled) Icon(Icons.Filled.Check, contentDescription = null, tint = YtmAccent)
                        },
                        onClick = {
                            lyricsMenuExpanded = false
                            onToggleSoundBoost()
                        }
                    )
                    HorizontalDivider()
                    // Which build is on the phone: "Music 1.2.1 (build 42)" — see app/build.gradle.kts.
                    val context = LocalContext.current
                    Text(
                        text = "Music ${appVersion(context)}",
                        color = YtmTertiaryText,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Whole-library lookup progress, under the header like the scan indicator.
        lyricsBatch?.let { batch ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp)
            ) {
                Text(
                    text = "Finding lyrics… ${batch.done} of ${pluralSongs(batch.total)} · ${batch.currentTitle}",
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LinearProgressIndicator(
                        progress = { if (batch.total == 0) 0f else batch.done.toFloat() / batch.total },
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp),
                        color = YtmAccentText,
                        trackColor = YtmSurfaceVariant
                    )
                    TextButton(onClick = onCancelLyricsBatch) {
                        Text("Cancel", color = YtmPrimaryText)
                    }
                }
            }
        }

        appUpdate?.let { update -> UpdateCard(update = update, onDismiss = onDismissUpdate) }

        // Only when something on this phone is likely to stop background playback.
        backgroundStatus?.takeIf { it.showCard }?.let { status ->
            BackgroundPlaybackCard(
                status = status,
                hint = backgroundHint,
                onFixNotifications = onFixNotifications,
                onFixBattery = onFixBattery,
                onDismiss = onDismissBackgroundCard
            )
        }

        when {
            tracks.isEmpty() && isScanning -> SongListSkeleton(rows = 9)

            tracks.isEmpty() -> EmptyLibrary(onRefresh)

            else -> {
                // Remembered so a 10k-song library is never re-sorted on every recomposition.
                val recentlyAdded = remember(tracks) { tracks.sortedByDescending { it.dateAddedSec }.take(10) }
                var pickMode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("Daily") }
                val day = System.currentTimeMillis() / 86_400_000L
                val quickPicks = remember(tracks, pickMode, favoriteIds, day) {
                    when (pickMode) {
                        "Favorites" -> tracks.asSequence().filter { it.id in favoriteIds }.take(8).toList()
                        "Newest" -> recentlyAdded.take(8)
                        else -> tracks.shuffled(kotlin.random.Random(day)).take(8)
                    }
                }
                val spotlight = recentlyPlayed.firstOrNull() ?: recentlyAdded.firstOrNull()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)
                ) {
                    if (spotlight != null) {
                        item {
                            SpotlightCard(
                                track = spotlight,
                                isRecentlyPlayed = recentlyPlayed.isNotEmpty(),
                                onClick = { onTrackClick(spotlight) }
                            )
                            Spacer(Modifier.height(22.dp))
                        }
                    }

                    item {
                        SectionHeader("Recently added")
                        TrackTileRow(tracks = recentlyAdded, keyPrefix = "added", currentTrackId = currentTrackId, onTrackClick = onTrackClick)
                        Spacer(Modifier.height(20.dp))
                    }

                    item {
                        SectionHeader("Quick picks")
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Daily", "Favorites", "Newest")) { mode ->
                                androidx.compose.material3.FilterChip(
                                    selected = mode == pickMode,
                                    onClick = { pickMode = mode },
                                    label = { Text(mode) }, shape = CircleShape
                                )
                            }
                        }
                        if (quickPicks.isEmpty()) {
                            Text("Tap the heart on a song to see it here.", color = YtmSecondaryText,
                                modifier = Modifier.padding(16.dp))
                        }
                    }
                    if (quickPicks.isNotEmpty()) {
                        items(quickPicks, key = { it.id }) { track ->
                            SongRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isPlaying = isPlaying,
                                onClick = { onTrackClick(track) },
                                onMenuAction = { onTrackMenu(track, it) },
                                isFavorite = track.id in favoriteIds,
                                onToggleFavorite = { onToggleFavorite(track) }
                            )
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }

                    // Play-history sections only exist once something has been played, so a
                    // fresh install shows exactly the Home it always did.
                    if (recentlyPlayed.isNotEmpty()) {
                        item {
                            SectionHeader("Recently played")
                            TrackTileRow(tracks = recentlyPlayed, keyPrefix = "recent", currentTrackId = currentTrackId, onTrackClick = onTrackClick)
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                    if (mostPlayed.isNotEmpty()) {
                        item {
                            SectionHeader("Most played")
                            TrackTileRow(tracks = mostPlayed, keyPrefix = "most", currentTrackId = currentTrackId, onTrackClick = onTrackClick)
                            Spacer(Modifier.height(20.dp))
                        }
                    }

                    item { SectionHeader("Your playlists") }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(playlists.filter { it.isFavorites }, key = { "fav-${it.id}" }) { playlist ->
                                PlaylistTile(
                                    playlist = playlist,
                                    cover = playlistCovers[playlist.id].orEmpty(),
                                    count = playlistCounts[playlist.id] ?: 0,
                                    onClick = { onPlaylistClick(playlist) }
                                )
                            }
                            item {
                                Column(
                                    modifier = Modifier
                                        .width(132.dp)
                                        .clickable(onClick = onCreatePlaylist),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(132.dp)
                                            .background(YtmSurfaceVariant, RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .background(YtmSurface, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, tint = YtmPrimaryText, modifier = Modifier.size(28.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "New Playlist",
                                        color = YtmPrimaryText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.fillMaxWidth(),
                                        maxLines = 1
                                    )
                                }
                            }
                            items(playlists.filterNot { it.isFavorites }, key = { it.id }) { playlist ->
                                PlaylistTile(
                                    playlist = playlist,
                                    cover = playlistCovers[playlist.id].orEmpty(),
                                    count = playlistCounts[playlist.id] ?: 0,
                                    onClick = { onPlaylistClick(playlist) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A focused home-card that makes resuming a recent track a single, obvious tap. */
@Composable
private fun SpotlightCard(
    track: Track,
    isRecentlyPlayed: Boolean,
    onClick: () -> Unit
) {
    val white = androidx.compose.ui.graphics.Color.White
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        .height(196.dp).clip(RoundedCornerShape(24.dp))
        .clickable(role = Role.Button, onClick = onClick)) {
        TrackArtwork(track, Modifier.fillMaxSize(), 0.dp)
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(
            androidx.compose.ui.graphics.Color.Black.copy(alpha = .87f),
            androidx.compose.ui.graphics.Color.Black.copy(alpha = .56f),
            YtmAccent.copy(alpha = .18f)
        ))))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 86.dp, bottom = 20.dp)) {
            Text(if (isRecentlyPlayed) "PLAY AGAIN" else "NEW IN YOUR LIBRARY",
                color = white, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.6.sp)
            Spacer(Modifier.height(10.dp))
            Text(track.title, color = white, style = MaterialTheme.typography.headlineSmall,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = white.copy(alpha = .85f), style = MaterialTheme.typography.bodyMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(18.dp).size(52.dp).background(white, CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Play ${track.title}",
                tint = androidx.compose.ui.graphics.Color.Black, modifier = Modifier.size(32.dp))
        }
    }
}

/** A horizontal strip of [TrackTile]s — Recently added / Recently played / Most played. */
@Composable
private fun TrackTileRow(
    tracks: List<Track>,
    keyPrefix: String,
    currentTrackId: Long?,
    onTrackClick: (Track) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(tracks, key = { "$keyPrefix-${it.id}" }) { track ->
            TrackTile(track = track, isCurrent = track.id == currentTrackId, onClick = { onTrackClick(track) })
        }
    }
}

/** Square artwork + title + artist; 132 dp wide so four fit a phone with a peek of the fifth. */
@Composable
private fun TrackTile(track: Track, isCurrent: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(132.dp)
            .clickable(onClick = onClick)
    ) {
        TrackArtwork(track = track, modifier = Modifier.size(132.dp), cornerRadius = 12.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            track.title,
            color = if (isCurrent) YtmAccentText else YtmPrimaryText,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            track.artist,
            color = YtmSecondaryText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlaylistTile(
    playlist: PlaylistEntity,
    cover: List<Track>,
    count: Int,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(132.dp)
            .clickable(onClick = onClick)
    ) {
        PlaylistCoverGrid(tracks = cover, modifier = Modifier.size(132.dp), cornerRadius = 12.dp)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (playlist.isFavorites) {
                Icon(
                    YtmIcons.HeartFilled,
                    contentDescription = null,
                    tint = YtmAccent,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(14.dp)
                )
            }
            Text(
                playlist.name,
                color = YtmPrimaryText,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            pluralSongs(count),
            color = YtmSecondaryText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = YtmPrimaryText,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { heading() }
    )
}

@Composable
private fun EmptyLibrary(onRefresh: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(YtmIcons.MusicOff, contentDescription = null, tint = YtmTertiaryText, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(16.dp))
        Text("No music found", color = YtmPrimaryText, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Add MP3, M4A, FLAC, WAV or OGG files to Music/ or Download/, then rescan.",
            color = YtmSecondaryText,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        TextButton(onClick = onRefresh) {
            Icon(Icons.Filled.Refresh, contentDescription = null, tint = YtmPrimaryText)
            Spacer(Modifier.width(8.dp))
            Text("Rescan library", color = YtmPrimaryText)
        }
    }
}

/** Compact filled pill for header actions (48 dp tall touch target). */
@Composable
private fun PillButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .background(YtmPrimaryText, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = YtmBackground, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = YtmBackground, style = MaterialTheme.typography.labelLarge)
    }
}

/** versionName of the installed build (e.g. "1.2.1 (build 42)"); "?" if the system refuses to say. */
@Suppress("DEPRECATION") // versionName has no PackageInfoCompat counterpart
internal fun appVersion(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
        .getOrNull() ?: "?"
