package com.offlinemusic.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.Album
import com.offlinemusic.player.data.model.Artist
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.ui.components.SongListSkeleton
import com.offlinemusic.player.ui.components.SongMenuAction
import com.offlinemusic.player.ui.components.SongRow
import com.offlinemusic.player.ui.components.TrackArtwork
import com.offlinemusic.player.ui.pluralAlbums
import com.offlinemusic.player.ui.pluralArtists
import com.offlinemusic.player.ui.pluralSongs
import com.offlinemusic.player.ui.theme.YtmBackground
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant
import com.offlinemusic.player.ui.theme.YtmTertiaryText

// =====================================================================================
//  Library → Albums
// =====================================================================================

@Composable
fun AlbumsTab(
    albums: List<Album>,
    isScanning: Boolean,
    onAlbumClick: (Album) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        CountRow(pluralAlbums(albums.size))
        when {
            albums.isEmpty() && isScanning -> SongListSkeleton(rows = 8)
            albums.isEmpty() -> EmptyState(
                icon = YtmIcons.MusicNote,
                title = "No albums yet",
                body = "Albums appear here as soon as your library has songs with album tags."
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(albums, key = { it.id }) { album ->
                    AlbumCard(album = album, onClick = { onAlbumClick(album) })
                }
            }
        }
    }
}

/** Square cover + title + artist; fills the width it is given. */
@Composable
private fun AlbumCard(album: Album, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        AlbumArtwork(
            album = album,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            cornerRadius = 12.dp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.title,
            color = YtmPrimaryText,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.artist,
            color = YtmSecondaryText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// =====================================================================================
//  Library → Artists
// =====================================================================================

@Composable
fun ArtistsTab(
    artists: List<Artist>,
    isScanning: Boolean,
    onArtistClick: (Artist) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        CountRow(pluralArtists(artists.size))
        when {
            artists.isEmpty() && isScanning -> SongListSkeleton(rows = 8)
            artists.isEmpty() -> EmptyState(
                icon = YtmIcons.Headphones,
                title = "No artists yet",
                body = "Artists appear here as soon as your library has songs with artist tags."
            )
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(artists, key = { it.name }) { artist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onArtistClick(artist) }
                            .heightIn(min = 72.dp)
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtistArtwork(artist = artist, modifier = Modifier.size(56.dp), radius = 28.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.name,
                                color = YtmPrimaryText,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pluralAlbums(artist.albums.size)} · ${pluralSongs(artist.tracks.size)}",
                                color = YtmSecondaryText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = YtmTertiaryText
                        )
                    }
                }
            }
        }
    }
}

// =====================================================================================
//  Album detail
// =====================================================================================

@Composable
fun AlbumDetailScreen(
    album: Album,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    onToggleFavorite: (Track) -> Unit,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: (Track, SongMenuAction) -> Unit,
    /** Opens the artist page; null for compilations ("Various Artists"). */
    onArtistClick: (() -> Unit)? = null
) {
    val tracks = album.tracks
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item { DetailTopBar(label = "Album", onBack = onBack) }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AlbumArtwork(album = album, modifier = Modifier.size(176.dp), cornerRadius = 16.dp)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = album.title,
                    color = YtmPrimaryText,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                val artistText: @Composable () -> Unit = {
                    Text(
                        text = album.artist,
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
                if (onArtistClick != null) {
                    Box(
                        modifier = Modifier
                            .clickable(onClick = onArtistClick)
                            .padding(vertical = 4.dp, horizontal = 8.dp)
                    ) {
                        artistText()
                    }
                } else {
                    artistText()
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${pluralSongs(tracks.size)} · ${formatDuration(album.durationMs)}",
                    color = YtmTertiaryText,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(16.dp))
                DetailActions(enabled = tracks.isNotEmpty(), onPlayAll = onPlayAll, onShuffle = onShuffle)
                Spacer(Modifier.height(12.dp))
            }
        }
        items(tracks, key = { it.id }) { track ->
            SongRow(
                track = track,
                isCurrent = track.id == currentTrackId,
                isPlaying = isPlaying,
                onClick = { onTrackClick(track) },
                onMenuAction = { onTrackMenu(track, it) },
                isFavorite = track.id in favoriteIds,
                onToggleFavorite = { onToggleFavorite(track) },
                // Inside one album the artist line is redundant — show the track number instead,
                // except on compilations where the artist is the useful bit.
                subtitle = when {
                    album.isVariousArtists -> track.artist
                    track.trackNumber > 0 -> "Track ${track.trackNumber}"
                    else -> track.artist
                }
            )
        }
    }
}

// =====================================================================================
//  Artist detail
// =====================================================================================

@Composable
fun ArtistDetailScreen(
    artist: Artist,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    onToggleFavorite: (Track) -> Unit,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: (Track, SongMenuAction) -> Unit,
    onAlbumClick: (Album) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item { DetailTopBar(label = "Artist", onBack = onBack) }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ArtistArtwork(artist = artist, modifier = Modifier.size(140.dp), radius = 70.dp)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = artist.name,
                    color = YtmPrimaryText,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${pluralAlbums(artist.albums.size)} · ${pluralSongs(artist.tracks.size)}",
                    color = YtmTertiaryText,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(16.dp))
                DetailActions(enabled = artist.tracks.isNotEmpty(), onPlayAll = onPlayAll, onShuffle = onShuffle)
                Spacer(Modifier.height(20.dp))
            }
        }
        if (artist.albums.size > 1) {
            item { SectionLabel("Albums") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(artist.albums, key = { "album-${it.id}" }) { album ->
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .clickable { onAlbumClick(album) }
                        ) {
                            AlbumArtwork(album = album, modifier = Modifier.size(132.dp), cornerRadius = 12.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = album.title,
                                color = YtmPrimaryText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
        item { SectionLabel("Songs") }
        items(artist.tracks, key = { it.id }) { track ->
            SongRow(
                track = track,
                isCurrent = track.id == currentTrackId,
                isPlaying = isPlaying,
                onClick = { onTrackClick(track) },
                onMenuAction = { onTrackMenu(track, it) },
                isFavorite = track.id in favoriteIds,
                onToggleFavorite = { onToggleFavorite(track) },
                subtitle = track.album // artist is implied here; the album is the useful bit
            )
        }
    }
}

// =====================================================================================
//  Shared building blocks (also used by the folder screens in FolderScreens.kt)
// =====================================================================================

/** Album cover: real art when any track has it, otherwise a note placeholder. */
@Composable
fun AlbumArtwork(album: Album, modifier: Modifier = Modifier, cornerRadius: Dp = 12.dp) {
    val cover = album.coverTrack
    if (cover != null) {
        TrackArtwork(track = cover, modifier = modifier, cornerRadius = cornerRadius)
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(YtmSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(YtmIcons.MusicNote, contentDescription = null, tint = YtmTertiaryText, modifier = Modifier.size(32.dp))
        }
    }
}

/** Circular artist picture taken from the first album that has art. */
@Composable
fun ArtistArtwork(artist: Artist, modifier: Modifier = Modifier, radius: Dp) {
    val cover = artist.coverTrack
    if (cover != null) {
        TrackArtwork(track = cover, modifier = modifier, cornerRadius = radius)
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(radius))
                .background(YtmSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(YtmIcons.Headphones, contentDescription = null, tint = YtmTertiaryText, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
internal fun DetailTopBar(label: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = YtmPrimaryText)
        }
        Text(label, color = YtmSecondaryText, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun DetailActions(enabled: Boolean, onPlayAll: () -> Unit, onShuffle: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onPlayAll,
            enabled = enabled,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = YtmPrimaryText, contentColor = YtmBackground),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            modifier = Modifier.heightIn(min = 44.dp)
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = YtmBackground, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("Play", color = YtmBackground)
        }
        OutlinedButton(
            onClick = onShuffle,
            enabled = enabled,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = YtmPrimaryText),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            modifier = Modifier.heightIn(min = 44.dp)
        ) {
            Icon(YtmIcons.Shuffle, contentDescription = null, tint = YtmPrimaryText, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("Shuffle", color = YtmPrimaryText)
        }
    }
}

@Composable
internal fun CountRow(text: String) {
    Text(
        text = text,
        color = YtmSecondaryText,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
    )
}

@Composable
/** Section title; marked as a heading so TalkBack users can jump between sections. */
internal fun SectionLabel(text: String) {
    Text(
        text = text,
        color = YtmSecondaryText,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .semantics { heading() }
    )
}

@Composable
internal fun EmptyState(icon: ImageVector, title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = YtmTertiaryText, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, color = YtmPrimaryText, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(body, color = YtmSecondaryText, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}
