package com.offlinemusic.player.ui.components

import android.net.Uri
import android.util.LruCache
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPlaceholderIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.theme.LocalGlassColors
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant

/**
 * Frosted-glass gradient used behind missing artwork: the ambient glow colours at low
 * alpha over the surface colour, so an empty tile still looks intentional (and matches
 * the ambient background) instead of a flat grey box.
 */
@Composable
private fun glassPlaceholderBrush(): Brush {
    val glass = LocalGlassColors.current
    return Brush.linearGradient(
        listOf(
            glass.primaryGlow.copy(alpha = 0.35f),
            glass.secondaryGlow.copy(alpha = 0.45f),
            YtmSurfaceVariant
        )
    )
}

/**
 * Track id → the URI that actually yields a picture for it: the file's own, else the album's,
 * else [Uri.EMPTY] ("no picture at all"). Remembers the outcome of [TrackArtworkImage]'s
 * two-step chain for the life of the process, so a song without an embedded picture is not
 * re-probed (file URI fails → album URI) every time its row scrolls back into view, and the
 * note placeholder does not flash in between. Cleared on a library rescan (tags may have changed).
 */
object TrackArtworkCache {
    private val resolved = LruCache<Long, Uri>(4096)

    fun get(trackId: Long): Uri? = resolved.get(trackId)

    fun put(trackId: Long, uri: Uri) {
        resolved.put(trackId, uri)
    }

    fun clear() = resolved.evictAll()
}

/**
 * The song's picture via Coil, in order: the picture embedded in the file itself
 * ([Track.artworkUri]) → the album's picture ([Track.albumArtworkUri], one per MediaStore album,
 * i.e. the first file of that album) → nothing, in which case the caller's placeholder shows.
 * Before this two-step chain every song in a MediaStore "album" (same album tag + folder) wore
 * the same picture. The outcome is memoised in [TrackArtworkCache].
 */
@Composable
fun TrackArtworkImage(
    track: Track,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    var model by remember(track.id) {
        mutableStateOf(TrackArtworkCache.get(track.id) ?: track.artworkUri)
    }
    if (model == Uri.EMPTY) return // known to have no picture at all: let the placeholder show
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = contentScale,
        onState = { state ->
            when (state) {
                is AsyncImagePainter.State.Success -> TrackArtworkCache.put(track.id, model)
                is AsyncImagePainter.State.Error -> {
                    val albumArt = track.albumArtworkUri
                    when {
                        model != track.artworkUri -> Unit // already the album's picture: nothing left to try
                        albumArt != Uri.EMPTY -> model = albumArt
                        else -> TrackArtworkCache.put(track.id, Uri.EMPTY) // neither has one
                    }
                }
                else -> Unit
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
            .background(glassPlaceholderBrush()),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = YtmIcons.MusicNote,
            contentDescription = null,
            tint = YtmPlaceholderIcon,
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
            .background(glassPlaceholderBrush()),
        contentAlignment = Alignment.Center
    ) {
        when {
            tracks.isEmpty() -> {
                // Empty playlist (e.g. Favorites with 0 songs): a frosted-glass gradient
                // icon card instead of a plain grey placeholder square.
                Icon(
                    imageVector = YtmIcons.MusicNote,
                    contentDescription = null,
                    tint = YtmPlaceholderIcon,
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
