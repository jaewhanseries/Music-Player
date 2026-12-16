package com.offlinemusic.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.Album
import com.offlinemusic.player.data.model.Artist
import com.offlinemusic.player.data.model.Folder
import com.offlinemusic.player.data.model.PlaylistSort
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.components.PlaylistCoverGrid
import com.offlinemusic.player.ui.components.SongListSkeleton
import com.offlinemusic.player.ui.components.SongMenuAction
import com.offlinemusic.player.ui.components.SongRow
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmOnAccent
import com.offlinemusic.player.ui.theme.YtmError
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceElevated
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import com.offlinemusic.player.ui.viewmodels.SortOption

@Composable
fun LibraryScreen(
    tracks: List<Track>,
    albums: List<Album>,
    artists: List<Artist>,
    folders: List<Folder>,
    playlists: List<PlaylistEntity>,
    playlistCovers: Map<Long, List<Track>>,
    playlistCounts: Map<Long, Int>,
    isScanning: Boolean,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: (Track, SongMenuAction) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit,
    onFolderClick: (Folder) -> Unit,
    onPlaylistClick: (PlaylistEntity) -> Unit,
    onCreatePlaylist: () -> Unit,
    onAddSongsToPlaylist: (PlaylistEntity) -> Unit,
    onRenamePlaylist: (PlaylistEntity) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    /** Songs-tab sort; owned by the ViewModel so it survives relaunches. */
    sortOption: SortOption,
    onSortChange: (SortOption) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    // Computed once per (tracks, sort) change — never re-sorted on recomposition.
    val sorted = remember(tracks, sortOption) {
        when (sortOption) {
            SortOption.TITLE -> tracks.sortedWith(PlaylistSort.byTitle())
            SortOption.ARTIST -> tracks.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
            SortOption.RECENTLY_ADDED -> tracks.sortedByDescending { it.dateAddedSec }
        }
    }
    val playlistCountLabel = if (playlists.size == 1) "1 playlist" else "${playlists.size} playlists"

    Column(modifier = Modifier.fillMaxSize()) {
        Text("Your library", color = YtmPrimaryText, style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp))
        // Pill filters match the glass-library styling while retaining all five library views.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("Songs", "Albums", "Artists", "Playlists", "Folders").forEachIndexed { index, label ->
                FilterChip(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = YtmAccent,
                        selectedLabelColor = YtmOnAccent,
                        containerColor = YtmSurfaceVariant,
                        labelColor = YtmSecondaryText
                    )
                )
            }
        }

        // Thin scan indicator — never blocks the list, which keeps showing the last result.
        if (isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = YtmAccentText
            )
        }

        if (selectedTab == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (sorted.size == 1) "1 song" else "${sorted.size} songs",
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.labelMedium
                )
                Box {
                    Row(
                        modifier = Modifier
                            .clickable { sortMenuExpanded = true }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(sortOption.label, color = YtmPrimaryText, style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Sort by", tint = YtmPrimaryText)
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        containerColor = YtmSurfaceElevated
                    ) {
                        SortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                trailingIcon = if (option == sortOption) ({
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = YtmAccent)
                                }) else {
                                    null
                                },
                                onClick = {
                                    onSortChange(option)
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            when {
                sorted.isEmpty() && isScanning -> SongListSkeleton(rows = 10)
                sorted.isEmpty() -> EmptyList("No songs yet", "Add audio files to your device and rescan from the Home tab.")
                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(sorted, key = { it.id }) { track ->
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
                }
            }
        } else if (selectedTab == 1) {
            AlbumsTab(albums = albums, isScanning = isScanning, onAlbumClick = onAlbumClick)
        } else if (selectedTab == 2) {
            ArtistsTab(artists = artists, isScanning = isScanning, onArtistClick = onArtistClick)
        } else if (selectedTab == 3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(playlistCountLabel, color = YtmSecondaryText, style = MaterialTheme.typography.labelMedium)
                TextButton(onClick = onCreatePlaylist) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = YtmPrimaryText)
                    Spacer(Modifier.width(4.dp))
                    Text("New Playlist", color = YtmPrimaryText)
                }
            }

            if (playlists.isEmpty()) {
                EmptyList("No playlists yet", "Tap “New Playlist” to create your first one.")
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(playlists, key = { it.id }) { playlist ->
                        var menuExpanded by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlaylistClick(playlist) }
                                .heightIn(min = 72.dp)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlaylistCoverGrid(
                                tracks = playlistCovers[playlist.id].orEmpty(),
                                modifier = Modifier.size(56.dp),
                                cornerRadius = 10.dp
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    playlist.name,
                                    color = YtmPrimaryText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if ((playlistCounts[playlist.id] ?: 0) == 1) "1 song" else "${playlistCounts[playlist.id] ?: 0} songs",
                                    color = YtmSecondaryText,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (playlist.isFavorites) {
                                // Built-in: not renameable/deletable, songs are managed with ♥.
                                Icon(
                                    YtmIcons.HeartFilled,
                                    contentDescription = "Favorites",
                                    tint = YtmAccent,
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp)
                                        .size(20.dp)
                                )
                            } else {
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "Playlist options for ${playlist.name}", tint = YtmSecondaryText)
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = YtmSurfaceElevated
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Add songs") },
                                        leadingIcon = { Icon(YtmIcons.PlaylistAdd, contentDescription = null, tint = YtmSecondaryText) },
                                        onClick = {
                                            menuExpanded = false
                                            onAddSongsToPlaylist(playlist)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = YtmSecondaryText) },
                                        onClick = {
                                            menuExpanded = false
                                            onRenamePlaylist(playlist)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete", color = YtmError) },
                                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = YtmError) },
                                        onClick = {
                                            menuExpanded = false
                                            onDeletePlaylist(playlist)
                                        }
                                    )
                                }
                            }
                            }
                        }
                    }
                }
            }
        } else {
            FoldersTab(folders = folders, isScanning = isScanning, onFolderClick = onFolderClick)
        }
    }
}

@Composable
private fun EmptyList(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(YtmIcons.MusicOff, contentDescription = null, tint = YtmTertiaryText, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, color = YtmPrimaryText, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(body, color = YtmSecondaryText, style = MaterialTheme.typography.bodySmall)
    }
}
