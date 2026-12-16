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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.offlinemusic.player.data.model.Album
import com.offlinemusic.player.data.model.Artist
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.components.PlaylistCoverGrid
import com.offlinemusic.player.ui.components.SongMenuAction
import com.offlinemusic.player.ui.components.SongRow
import com.offlinemusic.player.ui.pluralAlbums
import com.offlinemusic.player.ui.pluralArtists
import com.offlinemusic.player.ui.pluralSongs
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmTertiaryText

@Composable
fun SearchScreen(
    tracks: List<Track>,
    albums: List<Album>,
    artists: List<Artist>,
    playlists: List<PlaylistEntity>,
    playlistCovers: Map<Long, List<Track>>,
    playlistCounts: Map<Long, Int>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: (Track, SongMenuAction) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlaylistClick: (PlaylistEntity) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit
) {
    var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val q = query.trim()

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Songs, artists, albums, playlists") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = androidx.compose.foundation.shape.CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )

        if (q.isBlank()) {
            val recent = remember(tracks) { tracks.sortedByDescending { it.dateAddedSec }.take(6) }
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Text(if (recent.isEmpty()) "Your library is empty" else "Recently added",
                        color = YtmPrimaryText, style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(16.dp))
                }
                items(recent, key = { it.id }) { song ->
                    SongRow(track = song, isCurrent = song.id == currentTrackId, isPlaying = isPlaying,
                        onClick = { onTrackClick(song) }, onMenuAction = { onTrackMenu(song, it) },
                        isFavorite = song.id in favoriteIds, onToggleFavorite = { onToggleFavorite(song) })
                }
            }
            return@Column
        }

        // Filtering runs once per keystroke / library change, never on recomposition.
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
        val matchedAlbums = remember(q, albums) {
            albums.filter { it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) }
        }
        val matchedArtists = remember(q, artists) {
            artists.filter { it.name.contains(q, ignoreCase = true) }
        }

        if (matchedTracks.isEmpty() && matchedPlaylists.isEmpty() && matchedAlbums.isEmpty() && matchedArtists.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(YtmIcons.MusicOff, contentDescription = null, tint = YtmTertiaryText, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text("No results for \"$q\"", color = YtmPrimaryText, style = MaterialTheme.typography.titleMedium)
            }
            return@Column
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (matchedPlaylists.isNotEmpty()) {
                item {
                    Text(
                        "Playlists",
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                items(matchedPlaylists, key = { "p-${it.id}" }) { playlist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlaylistClick(playlist) }
                            .heightIn(min = 64.dp)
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
                            Text(playlist.name, color = YtmPrimaryText, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pluralSongs(playlistCounts[playlist.id] ?: 0), color = YtmSecondaryText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (matchedArtists.isNotEmpty()) {
                item {
                    Text(
                        "Artists",
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                items(matchedArtists, key = { "ar-${it.name}" }) { artist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onArtistClick(artist) }
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtistArtwork(artist = artist, modifier = Modifier.size(48.dp), radius = 24.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(artist.name, color = YtmPrimaryText, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${pluralAlbums(artist.albums.size)} · ${pluralSongs(artist.tracks.size)}", color = YtmSecondaryText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (matchedAlbums.isNotEmpty()) {
                item {
                    Text(
                        "Albums",
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                items(matchedAlbums, key = { "al-${it.id}" }) { album ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAlbumClick(album) }
                            .heightIn(min = 72.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AlbumArtwork(album = album, modifier = Modifier.size(56.dp), cornerRadius = 10.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(album.title, color = YtmPrimaryText, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${album.artist} · ${pluralSongs(album.tracks.size)}", color = YtmSecondaryText, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (matchedTracks.isNotEmpty()) {
                item {
                    Text(
                        "Songs",
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                items(matchedTracks, key = { "t-${it.id}" }) { track ->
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
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
