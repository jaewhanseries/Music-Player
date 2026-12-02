package com.offlinemusic.player.ui.screens

import com.offlinemusic.player.ui.theme.YtmIcons
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.components.PlaylistCoverGrid
import com.offlinemusic.player.ui.components.SongRow
import com.offlinemusic.player.ui.components.TrackArtwork
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText

@Composable
fun HomeScreen(
    tracks: List<Track>,
    playlists: List<PlaylistEntity>,
    playlistCovers: Map<Long, List<Track>>,
    playlistCounts: Map<Long, Int>,
    isScanning: Boolean,
    currentTrackId: Long?,
    onRefresh: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMore: (Track) -> Unit,
    onPlaylistClick: (PlaylistEntity) -> Unit,
    onCreatePlaylist: () -> Unit
) {
    if (tracks.isEmpty() && !isScanning) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Icon(YtmIcons.MusicOff, contentDescription = null, tint = YtmSecondaryText, modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(16.dp))
                Text("No music found", color = YtmPrimaryText)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Add MP3, M4A, FLAC, WAV or OGG files to Music/ or Download/ and tap refresh.",
                    color = YtmSecondaryText
                )
                Spacer(Modifier.height(16.dp))
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Rescan library", tint = YtmPrimaryText)
                }
            }
        }
        return
    }

    val recentlyAdded = tracks.sortedByDescending { it.dateAddedSec }.take(10)
    val quickPicks = tracks.take(5)

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Good evening", color = YtmPrimaryText)
                if (isScanning) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = YtmPrimaryText)
                } else {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Rescan library", tint = YtmPrimaryText)
                    }
                }
            }
        }

        if (recentlyAdded.isNotEmpty()) {
            item {
                Text("Recently Added", color = YtmPrimaryText, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentlyAdded, key = { it.id }) { track ->
                        Column(
                            modifier = Modifier
                                .width(120.dp)
                                .clickable { onTrackClick(track) }
                        ) {
                            TrackArtwork(track = track, modifier = Modifier.size(120.dp), cornerRadius = 12.dp)
                            Spacer(Modifier.height(8.dp))
                            Text(track.title, color = YtmPrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = YtmSecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        if (quickPicks.isNotEmpty()) {
            item {
                Text("Quick Picks", color = YtmPrimaryText, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            items(quickPicks, key = { it.id }) { track ->
                SongRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    onClick = { onTrackClick(track) },
                    onMoreClick = { onTrackMore(track) }
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        item {
            Text("Your Playlists", color = YtmPrimaryText, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Column(
                        modifier = Modifier
                            .width(120.dp)
                            .clickable(onClick = onCreatePlaylist),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .padding(0.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PlaylistCoverGrid(tracks = emptyList(), modifier = Modifier.size(120.dp))
                            Icon(Icons.Filled.Add, contentDescription = null, tint = YtmPrimaryText, modifier = Modifier.size(32.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("New Playlist", color = YtmPrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                items(playlists, key = { it.id }) { playlist ->
                    Column(
                        modifier = Modifier
                            .width(120.dp)
                            .clickable { onPlaylistClick(playlist) }
                    ) {
                        PlaylistCoverGrid(
                            tracks = playlistCovers[playlist.id].orEmpty(),
                            modifier = Modifier.size(120.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(playlist.name, color = YtmPrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${playlistCounts[playlist.id] ?: 0} songs",
                            color = YtmSecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

