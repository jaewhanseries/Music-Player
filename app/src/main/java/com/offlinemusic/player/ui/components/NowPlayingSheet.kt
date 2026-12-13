package com.offlinemusic.player.ui.components

import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.media3.common.Player
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmOnAccent
import com.offlinemusic.player.ui.theme.YtmBackground
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPlaceholderIcon
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText

/**
 * Full-screen "Now Playing" overlay. Progress is passed as [State] so the 500 ms ticker
 * only recomposes this composable; system-bar insets are applied so the close button and
 * the transport controls never sit under the status / navigation bars.
 */
@Composable
fun NowPlayingSheet(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: State<Long>,
    durationMs: State<Long>,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onQueueClick: () -> Unit,
    isQueueOpen: Boolean = false,
    onLyricsClick: () -> Unit = {},
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    /** Sleep timer: tinted clock while one runs, plus a line under the title with the time left. */
    sleepTimerActive: Boolean = false,
    sleepTimerLabel: String? = null,
    onSleepTimerClick: () -> Unit = {}
) {
    // Local drag state so the thumb tracks the finger smoothly while the
    // player keeps reporting its own position every 500 ms.
    var scrubPosition by remember(track.id) { mutableFloatStateOf(-1f) }
    val duration = durationMs.value
    val maxDuration = duration.coerceAtLeast(1).toFloat()
    val sliderValue = if (scrubPosition >= 0f) {
        scrubPosition.coerceIn(0f, maxDuration)
    } else {
        positionMs.value.toFloat().coerceIn(0f, maxDuration)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(YtmBackground)
            .then(if (isQueueOpen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(10.dp) else Modifier)
    ) {
        // Dynamic blurred backdrop from album art
        if (track.artworkUri != Uri.EMPTY) {
            TrackArtworkImage(
                track = track,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(60.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        // Canvas colour at 60% → 95%: the blurred art shows through at the top only.
                        listOf(YtmBackground.copy(alpha = 0.60f), YtmBackground.copy(alpha = 0.95f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.radialGradient(listOf(YtmAccent.copy(alpha = 0.16f), Color.Transparent)))
        )

        // Responsive: artwork shrinks on short/split-screen windows and the whole
        // panel scrolls, so nothing is clipped on phones, split-screen or bubbles.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            val artworkSize = min(
                maxWidth * 0.72f,
                min(maxHeight * 0.38f, 320.dp)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Close", tint = YtmPrimaryText)
                    }
                    Text(
                        text = "Now Playing",
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    TextButton(
                        onClick = onLyricsClick,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("Lyrics", color = YtmPrimaryText, style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = onSleepTimerClick) {
                        Icon(
                            YtmIcons.Timer,
                            contentDescription = "Sleep timer",
                            tint = if (sleepTimerActive) YtmAccent else YtmPrimaryText
                        )
                    }
                    IconButton(onClick = onQueueClick) {
                        Icon(YtmIcons.QueueMusic, contentDescription = "Queue", tint = YtmPrimaryText)
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .size(artworkSize)
                        .clip(RoundedCornerShape(20.dp))
                        .background(YtmSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        YtmIcons.MusicNote,
                        contentDescription = null,
                        tint = YtmPlaceholderIcon,
                        modifier = Modifier.size(artworkSize * 0.4f)
                    )
                    if (track.artworkUri != Uri.EMPTY) {
                        TrackArtworkImage(track = track, modifier = Modifier.fillMaxSize())
                    }
                }

                Spacer(Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Balances the ♥ button so the title stays visually centred.
                    Spacer(Modifier.width(48.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = track.title,
                            color = YtmPrimaryText,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${track.artist} · ${track.album}",
                            color = YtmSecondaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                    FavoriteButton(
                        isFavorite = isFavorite,
                        title = track.title,
                        onClick = onToggleFavorite
                    )
                }

                if (sleepTimerLabel != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onSleepTimerClick)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(YtmIcons.Timer, contentDescription = null, tint = YtmAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(sleepTimerLabel, color = YtmAccentText, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Spacer(Modifier.height(16.dp))

                Slider(
                    value = sliderValue,
                    onValueChange = { scrubPosition = it },
                    onValueChangeFinished = {
                        if (scrubPosition >= 0f) onSeek(scrubPosition.toLong())
                        scrubPosition = -1f
                    },
                    valueRange = 0f..maxDuration,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = YtmAccent,
                        activeTrackColor = YtmAccent,
                        inactiveTrackColor = YtmTertiaryText.copy(alpha = 0.4f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatDuration(sliderValue.toLong()), color = YtmSecondaryText, style = MaterialTheme.typography.labelMedium)
                    Text(formatDuration(duration), color = YtmSecondaryText, style = MaterialTheme.typography.labelMedium)
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(maxWidth = 420.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            YtmIcons.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (shuffleEnabled) YtmAccent else YtmPrimaryText
                        )
                    }
                    IconButton(onClick = onPrevious) {
                        Icon(YtmIcons.SkipPrevious, contentDescription = "Previous", tint = YtmPrimaryText, modifier = Modifier.size(40.dp))
                    }
                    IconButton(
                        onClick = onPlayPause,
                        modifier = Modifier
                            .size(68.dp)
                            .background(YtmAccent, CircleShape)
                    ) {
                        if (isBuffering) {
                            // Loading state: spinner takes the place of the glyph.
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = YtmOnAccent,
                                strokeWidth = 3.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) YtmIcons.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = YtmOnAccent,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    IconButton(onClick = onNext) {
                        Icon(YtmIcons.SkipNext, contentDescription = "Next", tint = YtmPrimaryText, modifier = Modifier.size(40.dp))
                    }
                    IconButton(onClick = onCycleRepeat) {
                        Icon(
                            imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) YtmIcons.RepeatOne else YtmIcons.Repeat,
                            contentDescription = "Repeat",
                            tint = if (repeatMode != Player.REPEAT_MODE_OFF) YtmAccent else YtmPrimaryText
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
