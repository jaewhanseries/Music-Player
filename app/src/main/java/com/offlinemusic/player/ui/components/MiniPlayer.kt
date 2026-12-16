package com.offlinemusic.player.ui.components

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmDivider
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurface
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant

/**
 * Persistent bar above the navigation. [positionMs] / [durationMs] are handed over as
 * [State] objects on purpose: they change twice a second while playing, and only this
 * composable (not the whole screen) should recompose when they do.
 */
@Composable
fun MiniPlayer(
    track: Track,
    isPlaying: Boolean,
    positionMs: State<Long>,
    durationMs: State<Long>,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    /** Shown when timed lyrics are available for this song (YouTube-Music-style pill). */
    showLyricsChip: Boolean = false,
    onLyricsClick: () -> Unit = {}
) {
    val duration = durationMs.value
    val progress = if (duration > 0) {
        (positionMs.value.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val cardShape = RoundedCornerShape(32.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, YtmAccent.copy(alpha = 0.26f), cardShape),
        shadowElevation = 6.dp,
        shape = cardShape,
        color = YtmSurface.copy(alpha = 0.96f),
        contentColor = YtmPrimaryText
    ) {
        Column(Modifier.background(Brush.horizontalGradient(
            listOf(YtmAccent.copy(alpha = .18f), YtmSurface, YtmSurfaceVariant)
        ))) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .heightIn(min = 64.dp)
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                    TrackArtwork(track, Modifier.size(42.dp), cornerRadius = 21.dp)
                    CircularProgressIndicator(
                        progress = { progress }, modifier = Modifier.size(50.dp),
                        color = YtmAccent, trackColor = YtmSurfaceVariant, strokeWidth = 2.dp
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = YtmPrimaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee()
                    )
                    Text(
                        text = track.artist,
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showLyricsChip) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, YtmDivider, RoundedCornerShape(50))
                            .clickable(onClick = onLyricsClick)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("LYRICS", color = YtmPrimaryText, style = MaterialTheme.typography.labelSmall)
                    }
                }
                IconButton(onClick = onPlayPause, modifier = Modifier.background(YtmPrimaryText, CircleShape)) {
                    Icon(
                        imageVector = if (isPlaying) YtmIcons.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = YtmSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(
                        YtmIcons.SkipNext,
                        contentDescription = "Next",
                        tint = YtmPrimaryText,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}
