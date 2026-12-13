package com.offlinemusic.player.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinemusic.player.data.lyrics.LyricLine
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmOnAccent
import com.offlinemusic.player.ui.theme.YtmDivider
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmBackground
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurface
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import com.offlinemusic.player.ui.viewmodels.LyricsUi

/**
 * Full-screen lyrics for the current song. Synced lines stay highlighted and seekable; the
 * Synced / Full pill switches between karaoke follow-along and a complete text view. [positionMs]
 * is a [State] on purpose: the 500 ms ticker recomposes only this screen, not the app.
 */
@Composable
fun LyricsScreen(
    track: Track,
    lyrics: LyricsUi,
    positionMs: State<Long>,
    durationMs: State<Long>,
    isPlaying: Boolean,
    onClose: () -> Unit,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFetch: () -> Unit,
    onQueueClick: () -> Unit = {}
) {
    var showFullLyrics by rememberSaveable(track.id, lyrics.fetched) {
        mutableStateOf(!lyrics.hasSyncedLyrics)
    }
    val fullLyrics = remember(lyrics.trackId, lyrics.plainLines, lyrics.syncedLines) {
        lyrics.plainLines.ifEmpty { lyrics.syncedLines.map { it.text } }
    }
    Box(modifier = Modifier.fillMaxSize().background(YtmBackground)) {
        if (track.artworkUri != Uri.EMPTY) {
            TrackArtworkImage(
                track = track,
                modifier = Modifier.fillMaxSize().blur(56.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            YtmBackground.copy(alpha = 0.52f),
                            YtmBackground.copy(alpha = 0.70f),
                            YtmBackground.copy(alpha = 0.88f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.radialGradient(listOf(YtmAccent.copy(alpha = 0.12f), Color.Transparent)))
        )

        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Close", tint = YtmPrimaryText)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(YtmSurface.copy(alpha = 0.68f))
                        .border(1.dp, YtmDivider.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(track = track, modifier = Modifier.size(44.dp), cornerRadius = 12.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            color = YtmPrimaryText,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = track.artist,
                            color = YtmSecondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (lyrics.hasSyncedLyrics) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(YtmSurface.copy(alpha = 0.76f))
                            .border(1.dp, YtmDivider.copy(alpha = 0.75f), CircleShape)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LyricsModePill("Synced", selected = !showFullLyrics) { showFullLyrics = false }
                        LyricsModePill("Full", selected = showFullLyrics) { showFullLyrics = true }
                    }
                }
                IconButton(onClick = onFetch) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Look up lyrics again", tint = YtmPrimaryText)
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    // Only show the spinner when there is nothing to show yet; a refresh keeps the
                    // current lyrics on screen.
                    lyrics.loading && !lyrics.fetched ->
                        MessageState(title = "Finding lyrics…", body = null, loading = true)
                    lyrics.instrumental -> MessageState(title = "Instrumental", body = "This song has no lyrics.")
                    lyrics.notFound -> MessageState(
                        title = "No lyrics found",
                        body = "No match yet. Search also tries alternate spellings, featured credits, remixes and title-only matches. Check the tags, then try again.",
                        actionLabel = "Try again",
                        onAction = onFetch
                    )
                    !lyrics.fetched -> MessageState(
                        title = "Lyrics not looked up yet",
                        body = "Search the lyrics database for this song. It needs a connection once; the result is saved on this phone.",
                        actionLabel = "Find lyrics",
                        onAction = onFetch
                    )
                    lyrics.hasSyncedLyrics && !showFullLyrics ->
                        SyncedLyrics(lines = lyrics.syncedLines, positionMs = positionMs, onSeek = onSeek)
                    fullLyrics.isNotEmpty() -> PlainLyrics(lines = fullLyrics)
                    else -> MessageState(
                        title = "No lyrics",
                        body = "Nothing to show for this song.",
                        actionLabel = "Try again",
                        onAction = onFetch
                    )
                }
            }
        LyricsPlaybackDock(
            positionMs = positionMs,
            durationMs = durationMs,
            isPlaying = isPlaying,
            onSeek = onSeek,
            onPlayPause = onPlayPause,
            onPrevious = onPrevious,
            onNext = onNext,
            onQueueClick = onQueueClick
        )
    }
}
}

@Composable
private fun LyricsModePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) YtmAccent else Color.Transparent
    ) {
        Text(
            text = label,
            color = if (selected) YtmOnAccent else YtmSecondaryText,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
        )
    }
}

/** Compact floating transport dock with a conventional horizontal, rounded-thumb scrubber. */
@Composable
private fun LyricsPlaybackDock(
    positionMs: State<Long>,
    durationMs: State<Long>,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onQueueClick: () -> Unit
) {
    var scrubPosition by remember(durationMs.value) { mutableFloatStateOf(-1f) }
    val duration = durationMs.value.coerceAtLeast(1L)
    val sliderValue = if (scrubPosition >= 0f) scrubPosition.coerceIn(0f, duration.toFloat())
    else positionMs.value.toFloat().coerceIn(0f, duration.toFloat())
    val shape = RoundedCornerShape(24.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .border(1.dp, YtmDivider.copy(alpha = 0.8f), shape),
        shape = shape,
        color = YtmSurface.copy(alpha = 0.96f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatDuration(sliderValue.toLong()),
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(38.dp),
                    textAlign = TextAlign.End
                )
                Slider(
                    value = sliderValue,
                    onValueChange = { value ->
                        scrubPosition = value
                        // Seek while dragging so the timestamp and playback position respond
                        // immediately; onValueChangeFinished commits the final exact position.
                        onSeek(value.toLong())
                    },
                    onValueChangeFinished = {
                        if (scrubPosition >= 0f) onSeek(scrubPosition.toLong())
                        scrubPosition = -1f
                    },
                    valueRange = 0f..duration.toFloat(),
                    enabled = durationMs.value > 0,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = YtmAccent,
                        activeTrackColor = YtmAccent,
                        inactiveTrackColor = YtmTertiaryText.copy(alpha = 0.38f)
                    )
                )
                Text(
                    formatDuration(durationMs.value),
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(38.dp),
                    textAlign = TextAlign.Start
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevious) {
                        Icon(YtmIcons.SkipPrevious, contentDescription = "Previous", tint = YtmPrimaryText)
                    }
                    IconButton(
                        onClick = onPlayPause,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .size(44.dp)
                            .background(YtmAccent, CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) YtmIcons.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = YtmOnAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    IconButton(onClick = onNext) {
                        Icon(YtmIcons.SkipNext, contentDescription = "Next", tint = YtmPrimaryText)
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onQueueClick)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(YtmIcons.QueueMusic, contentDescription = "Queue", tint = YtmPrimaryText, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Queue", color = YtmPrimaryText, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Timed lyrics: the active line is bold, bright and kept vertically centred. */
@Composable
private fun SyncedLyrics(lines: List<LyricLine>, positionMs: State<Long>, onSeek: (Long) -> Unit) {
    val listState = rememberLazyListState()
    val currentLine by remember(lines) {
        derivedStateOf { lines.indexOfLast { it.timeMs <= positionMs.value } }
    }
    // Don't fight the user: after they scroll the list themselves, auto-scrolling pauses briefly.
    var manualScrollUntil by remember { mutableLongStateOf(0L) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                manualScrollUntil = System.currentTimeMillis() + 4_000
            }
        }
    }
    val lyricFadeColor = YtmBackground

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val centerOffsetPx = with(LocalDensity.current) {
            (maxHeight / 2 - 28.dp).coerceAtLeast(0.dp).roundToPx()
        }
        LaunchedEffect(currentLine, centerOffsetPx) {
            if (currentLine >= 0 && !listState.isScrollInProgress && System.currentTimeMillis() >= manualScrollUntil) {
                listState.animateScrollToItem(currentLine, scrollOffset = -centerOffsetPx)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val fadeHeight = 72.dp.toPx().coerceAtMost(size.height)
                    val fade = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, lyricFadeColor.copy(alpha = 0.32f)),
                        startY = size.height - fadeHeight,
                        endY = size.height
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(
                            brush = fade,
                            topLeft = Offset(0f, size.height - fadeHeight),
                            size = Size(size.width, fadeHeight)
                        )
                    }
                },
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = (maxHeight / 2 - 28.dp).coerceAtLeast(12.dp),
                bottom = (maxHeight / 2 - 28.dp).coerceAtLeast(96.dp)
            )
        ) {
            itemsIndexed(lines) { index, line ->
                val active = index == currentLine
                val emphasis by animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    label = "lyricEmphasis"
                )
                Text(
                    text = line.text,
                    color = if (active) YtmAccentText else YtmPrimaryText.copy(alpha = 0.45f),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = (16f + emphasis * 4f).sp,
                        lineHeight = (24f + emphasis * 4f).sp
                    ),
                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSeek(line.timeMs) }
                        .padding(vertical = 12.dp)
                )
            }
        }
    }
}

/** Unsynced lyrics: just the text, scrollable. */
@Composable
private fun PlainLyrics(lines: List<String>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
    ) {
        itemsIndexed(lines) { _, line ->
            Text(
                text = line,
                color = YtmPrimaryText.copy(alpha = 0.78f),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun MessageState(
    title: String,
    body: String?,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    loading: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(32.dp), color = YtmPrimaryText, strokeWidth = 3.dp)
            Spacer(Modifier.height(16.dp))
        }
        Text(title, color = YtmPrimaryText, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(8.dp))
            Text(body, color = YtmSecondaryText, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
        if (actionLabel != null) {
            Spacer(Modifier.height(20.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}
