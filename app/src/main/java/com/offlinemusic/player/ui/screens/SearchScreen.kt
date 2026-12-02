package com.offlinemusic.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.components.PlaylistCoverGrid
import com.offlinemusic.player.ui.components.SongRow
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText

@Composable
fun SearchScreen(
    tracks: List<Track>,
    playlists: List<PlaylistEntity>,
    playlistCovers: Map<Long, List<Track>>,
    playlistCounts: Map<Long, Int>,
    currentTrackId: Long?,
    onTrackClick: (Track) -> Unit,
    onTrackMore: (Track) -> Unit,
    onPlaylistClick: (PlaylistEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search songs and playlists") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )

        if (q.isBlank()) {
            Text(
                "Type to search your local library instantly.",
                color = YtmSecondaryText,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            return@Column
        }

        val matchedTracks = remember(q, tracks) {
            tracks.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }
        }
        val matchedPlaylists = remember(q, playlists) {
            playlists.filter { it.name.contains(q, ignoreCase = true) }
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (matchedTracks.isNotEmpty()) {
                item {
                    Text("Songs", color = YtmPrimaryText, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                items(matchedTracks, key = { it.id }) { track ->
                    SongRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        onClick = { onTrackClick(track) },
                        onMoreClick = { onTrackMore(track) }
                    )
                }
            }
            if (matchedPlaylists.isNotEmpty()) {
                item {
                    Text("Playlists", color = YtmPrimaryText, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                items(matchedPlaylists, key = { it.id }) { playlist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlaylistClick(playlist) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlaylistCoverGrid(
                            tracks = playlistCovers[playlist.id].orEmpty(),
                            modifier = Modifier.size(48.dp),
                            cornerRadius = 8.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(playlist.name, color = YtmPrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${playlistCounts[playlist.id] ?: 0} songs", color = YtmSecondaryText)
                        }
                    }
                }
            }
            if (matchedTracks.isEmpty() && matchedPlaylists.isEmpty()) {
                item {
                    Text(
                        "No results for \"$q\"",
                        color = YtmSecondaryText,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
