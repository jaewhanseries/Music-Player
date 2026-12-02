package com.offlinemusic.player.ui.components

import com.offlinemusic.player.ui.theme.YtmIcons
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant

/**
 * The song's picture via Coil, in order: the picture embedded in the file itself
 * ([Track.artworkUri]) → the album's picture ([Track.albumArtworkUri], one per MediaStore album,
 * i.e. the first file of that album) → nothing, in which case the caller's placeholder shows.
 * Before this two-step chain every song in a MediaStore "album" (same album tag + folder) wore
 * the same picture.
 */
@Composable
fun TrackArtworkImage(
    track: Track,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    var model by remember(track.id) { mutableStateOf(track.artworkUri) }
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = contentScale,
        onState = { state ->
            val albumArt = track.albumArtworkUri
            if (state is AsyncImagePainter.State.Error && model != albumArt && albumArt != Uri.EMPTY) {
                model = albumArt
            }
        },
        modifier = modifier
    )
}

/** Album art via Coil; sleek dark vinyl / music-note fallback when missing. */
@Composable
fun TrackArtwork(
    track: Track,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(YtmSurfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = YtmIcons.MusicNote,
            contentDescription = null,
            tint = Color(0xFF666666),
            modifier = Modifier.fillMaxSize(0.5f)
        )
        if (track.artworkUri != Uri.EMPTY) {
            TrackArtworkImage(track = track, modifier = Modifier.fillMaxSize())
        }
    }
}

/** 2x2 album-art grid used as a playlist cover. */
@Composable
fun PlaylistCoverGrid(
    tracks: List<Track>,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(YtmSurfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        when {
            tracks.isEmpty() -> {
                Icon(
                    imageVector = YtmIcons.MusicNote,
                    contentDescription = null,
                    tint = Color(0xFF666666),
                    modifier = Modifier.fillMaxSize(0.4f)
                )
            }
            tracks.size == 1 -> {
                TrackArtwork(track = tracks.first(), cornerRadius = 0.dp, modifier = Modifier.fillMaxSize())
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f)) {
                        Box(modifier = Modifier.weight(1f)) { TrackArtwork(tracks[0], cornerRadius = 0.dp, modifier = Modifier.fillMaxSize()) }
                        Box(modifier = Modifier.weight(1f)) {
                            if (tracks.size > 1) TrackArtwork(tracks[1], cornerRadius = 0.dp, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Row(modifier = Modifier.weight(1f)) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (tracks.size > 2) TrackArtwork(tracks[2], cornerRadius = 0.dp, modifier = Modifier.fillMaxSize())
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            if (tracks.size > 3) TrackArtwork(tracks[3], cornerRadius = 0.dp, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}
