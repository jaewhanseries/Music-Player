package com.offlinemusic.player.ui.components

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.displayArtist
import com.offlinemusic.player.data.model.displayTitle
import com.offlinemusic.player.data.model.isUnknownArtist
import com.offlinemusic.player.ui.theme.GlassSurface
import com.offlinemusic.player.ui.theme.GlassTextPrimary
import com.offlinemusic.player.ui.theme.GlassTextSecondary
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmDivider
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant
import com.offlinemusic.player.ui.theme.YtmTertiaryText

/**
 * Persistent bar above the navigation, as a floating frosted-glass pill inset from the
 * screen edges. [positionMs] / [durationMs] are handed over as [State] objects on purpose:
 * they change twice a second while playing, and only this composable (not the whole
 * screen) should recompose when they do. The queue button opens the Up Next sheet.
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
    onLyricsClick: () -> Unit = {},
    onQueueClick: () -> Unit = {}
) {
    val duration = durationMs.value
    val progress = if (duration > 0) {
        (positionMs.value.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = YtmAccentText,
                trackColor = YtmSurfaceVariant.copy(alpha = 0.5f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .heightIn(min = 60.dp)
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtwork(track = track, modifier = Modifier.size(44.dp), cornerRadius = 10.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.displayTitle,
                        color = GlassTextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee()
                    )
                    Text(
                        text = track.displayArtist,
                        color = if (track.isUnknownArtist) YtmTertiaryText else GlassTextSecondary,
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
                        Text("LYRICS", color = GlassTextPrimary, style = MaterialTheme.typography.labelSmall)
                    }
                }
                IconButton(onClick = onQueueClick) {
                    Icon(
                        YtmIcons.QueueMusic,
                        contentDescription = "Queue",
                        tint = GlassTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = onPlayPause) {
                    Icon(
                        imageVector = if (isPlaying) YtmIcons.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = GlassTextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(
                        YtmIcons.SkipNext,
                        contentDescription = "Next",
                        tint = GlassTextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}
