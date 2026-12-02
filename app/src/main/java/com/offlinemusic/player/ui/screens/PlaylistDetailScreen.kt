package com.offlinemusic.player.ui.screens

import com.offlinemusic.player.ui.theme.YtmIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.components.PlaylistCoverGrid
import com.offlinemusic.player.ui.components.SongRow
import com.offlinemusic.player.ui.theme.YtmError
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistEntity,
    tracksInOrder: List<Track>,
    currentTrackId: Long?,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMore: (Track) -> Unit,
    onRemoveTrack: (Track) -> Unit,
    onAddSongsClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = YtmPrimaryText)
                }
                Text("Playlist", color = YtmSecondaryText)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlaylistCoverGrid(
                    tracks = tracksInOrder.take(4),
                    modifier = Modifier.size(180.dp),
                    cornerRadius = 16.dp
                )
                Spacer(Modifier.height(16.dp))
                Text(playlist.name, color = YtmPrimaryText)
                Text("${tracksInOrder.size} songs", color = YtmSecondaryText)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onPlayAll,
                        enabled = tracksInOrder.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = YtmPrimaryText)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.Black)
                        Spacer(Modifier.width(4.dp))
                        Text("Play All", color = Color.Black)
                    }
                    Button(
                        onClick = onShuffle,
                        enabled = tracksInOrder.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = YtmPrimaryText)
                    ) {
                        Icon(YtmIcons.Shuffle, contentDescription = null, tint = Color.Black)
                        Spacer(Modifier.width(4.dp))
                        Text("Shuffle", color = Color.Black)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onAddSongsClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E1E1E))
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = YtmPrimaryText)
                    Spacer(Modifier.width(4.dp))
                    Text("+ Add Songs", color = YtmPrimaryText)
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (tracksInOrder.isEmpty()) {
            item {
                Text(
                    "No songs yet. Tap \"+ Add Songs\" to fill this playlist.",
                    color = YtmSecondaryText,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }

        items(tracksInOrder, key = { it.id }) { track ->
            val dismissState = rememberSwipeToDismissBoxState()
            LaunchedEffect(dismissState.currentValue) {
                if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
                    onRemoveTrack(track)
                    // Reset so the same row can be re-added and swiped again.
                    dismissState.reset()
                }
            }
            SwipeToDismissBox(
                state = dismissState,
                backgroundContent = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(YtmError)
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = Color.White)
                    }
                },
                enableDismissFromStartToEnd = false,
                enableDismissFromEndToStart = true
            ) {
                SongRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    onClick = { onTrackClick(track) },
                    onMoreClick = { onTrackMore(track) }
                )
            }
        }
    }
}
