package com.offlinemusic.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.Folder
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.ui.components.PlaylistCoverGrid
import com.offlinemusic.player.ui.components.SongListSkeleton
import com.offlinemusic.player.ui.components.SongMenuAction
import com.offlinemusic.player.ui.components.SongRow
import com.offlinemusic.player.ui.pluralFolders
import com.offlinemusic.player.ui.pluralSongs
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmTertiaryText

// =====================================================================================
//  Library → Folders (one row per directory; leaf folders, flat)
// =====================================================================================

@Composable
fun FoldersTab(
    folders: List<Folder>,
    isScanning: Boolean,
    onFolderClick: (Folder) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        CountRow(pluralFolders(folders.size))
        when {
            folders.isEmpty() && isScanning -> SongListSkeleton(rows = 8)
            folders.isEmpty() -> EmptyState(
                icon = YtmIcons.Folder,
                title = "No folders yet",
                body = "Folders appear here as soon as your library has songs."
            )
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(folders, key = { it.path }) { folder ->
                    FolderRow(folder = folder, onClick = { onFolderClick(folder) })
                }
            }
        }
    }
}

/** Cover collage (first four songs with art) + folder name + "N songs · duration" + path. */
@Composable
private fun FolderRow(folder: Folder, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlaylistCoverGrid(
            tracks = folder.tracks,
            modifier = Modifier.size(56.dp),
            cornerRadius = 10.dp
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                color = YtmPrimaryText,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${pluralSongs(folder.tracks.size)} · ${formatDuration(folder.durationMs)}",
                color = YtmSecondaryText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (folder.parentPath.isNotBlank()) {
                Text(
                    text = folder.parentPath,
                    color = YtmTertiaryText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = YtmTertiaryText
        )
    }
}

// =====================================================================================
//  Folder detail
// =====================================================================================

@Composable
fun FolderDetailScreen(
    folder: Folder,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    onToggleFavorite: (Track) -> Unit,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: (Track, SongMenuAction) -> Unit
) {
    val tracks = folder.tracks
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item { DetailTopBar(label = "Folder", onBack = onBack) }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlaylistCoverGrid(
                    tracks = tracks,
                    modifier = Modifier.size(176.dp),
                    cornerRadius = 16.dp
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = folder.name,
                    color = YtmPrimaryText,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = folder.parentPath.ifBlank { "On this device" },
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${pluralSongs(tracks.size)} · ${formatDuration(folder.durationMs)}",
                    color = YtmTertiaryText,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(16.dp))
                DetailActions(enabled = tracks.isNotEmpty(), onPlayAll = onPlayAll, onShuffle = onShuffle)
                Spacer(Modifier.height(12.dp))
            }
        }
        item { SectionLabel("Songs") }
        items(tracks, key = { it.id }) { track ->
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
