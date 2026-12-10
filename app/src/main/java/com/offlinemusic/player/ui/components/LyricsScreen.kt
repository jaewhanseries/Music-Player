package com.offlinemusic.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinemusic.player.data.lyrics.LyricLine
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.viewmodels.LyricsUi
import com.offlinemusic.player.data.model.displayArtist
import com.offlinemusic.player.data.model.displayTitle
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.data.model.isUnknownArtist
import com.offlinemusic.player.ui.theme.BlurredArtworkBackdrop
import com.offlinemusic.player.ui.theme.GlassSurface
import com.offlinemusic.player.ui.theme.GlassTextPrimary
import com.offlinemusic.player.ui.theme.GlassTextSecondary
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmTertiaryText

/**
 * Full-screen lyrics over an immersive glass canvas: the album art blurred behind a
 * readability scrim, time-synced lines that scale up and brighten while active (tap any
 * line to seek straight to it), a header with the Synced/Full mode toggle, and a docked
 * glass playback card (scrubber, timestamps, transport, Queue).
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
    onPlayPause: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onQueueClick: () -> Unit = {},
    onFetch: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    // Synced vs. Full: persisted across configuration changes; falls back to plain
    // scrolling automatically when the song has no timed lines.
    var syncedMode by rememberSaveable { mutableStateOf(true) }
    val showSynced = lyrics.hasSyncedLyrics && syncedMode
    // Sentinel scrub position while the user is dragging the docked scrubber
    // (-1 = not scrubbing), so the ticker doesn't fight the thumb.
    var scrubPosition by remember { mutableFloatStateOf(-1f) }
    val duration = durationMs.value
    val sliderValue = if (scrubPosition >= 0f) scrubPosition else positionMs.value.toFloat()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        BlurredArtworkBackdrop(track = track)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // ---- Header: close, mini cover, metadata, Synced/Full toggle ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    focusManager.clearFocus()
                    onClose()
                }) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Close lyrics",
                        tint = GlassTextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                TrackArtwork(track = track, modifier = Modifier.size(40.dp), cornerRadius = 8.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.displayTitle,
                        color = GlassTextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = track.displayArtist,
                        color = if (track.isUnknownArtist) YtmTertiaryText else GlassTextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SyncedFullToggle(
                    syncedAvailable = lyrics.hasSyncedLyrics,
                    syncedSelected = syncedMode,
                    onSelect = { syncedMode = it }
                )
            }

            // ---- Lyrics: same state machine as before, on the glass canvas ---------
            // weight(1f): the state below fills only the space between the header and
            // the docked controls (a raw fillMaxSize here would push them off-screen).
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                // Spinner only when there is nothing to show yet; a refresh keeps lyrics.
                lyrics.loading && !lyrics.fetched ->
                    GlassMessageState(title = "Finding lyrics…", loading = true)
                lyrics.instrumental ->
                    GlassMessageState(title = "Instrumental", body = "This song has no lyrics.")
                lyrics.notFound -> GlassMessageState(
                    title = "No lyrics found",
                    body = "The lyrics database has nothing that matches this song yet.",
                    actionLabel = "Try again",
                    onAction = onFetch
                )
                !lyrics.fetched -> GlassMessageState(
                    title = "Lyrics not looked up yet",
                    body = "Search the lyrics database for this song. It needs a connection once; the result is saved on this phone.",
                    actionLabel = "Find lyrics",
                    onAction = onFetch
                )
                showSynced -> SyncedLyrics(
                    lines = lyrics.syncedLines,
                    positionMs = positionMs,
                    onSeek = onSeek
                )
                lyrics.plainLines.isNotEmpty() -> StaticLyrics(lines = lyrics.plainLines)
                // "Full" over a song that only has timed lines: show them as plain text.
                lyrics.hasSyncedLyrics -> StaticLyrics(lines = lyrics.syncedLines.map { it.text })
                else -> GlassMessageState(
                    title = "No lyrics",
                    body = "Nothing to show for this song.",
                    actionLabel = "Try again",
                    onAction = onFetch
                )
            }
            }

            // ---- Docked glass playback card ----------------------------------------
            GlassDockedControls(
                track = track,
                positionMs = sliderValue,
                durationMs = duration,
                isPlaying = isPlaying,
                onSeek = { onSeek(it) },
                onScrubValue = { scrubPosition = it },
                onScrubFinished = {
                    if (scrubPosition >= 0f) onSeek(scrubPosition.toLong())
                    scrubPosition = -1f
                },
                onPlayPause = onPlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onQueueClick = onQueueClick
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** "Synced / Full" segmented pill in the lyrics header. */
@Composable
private fun SyncedFullToggle(
    syncedAvailable: Boolean,
    syncedSelected: Boolean,
    onSelect: (Boolean) -> Unit
) {
    if (!syncedAvailable) return // no timed lines — Full is the only mode
    GlassSurface(
        shape = RoundedCornerShape(50),
        borderWidth = 1.dp
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
            listOf(true to "Synced", false to "Full").forEach { (isSynced, label) ->
                val selected = syncedSelected == isSynced
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent
                        )
                        .selectable(
                            selected = selected,
                            onClick = { onSelect(isSynced) },
                            role = Role.Tab
                        )
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = label,
                        color = if (selected) GlassTextPrimary else GlassTextSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

/**
 * Docked frosted-glass playback card: scrubber with elapsed/total timestamps, transport
 * buttons and the Queue shortcut, floating above the lyrics' lower edge.
 */
@Composable
private fun GlassDockedControls(
    track: Track,
    positionMs: Float,
    durationMs: Long,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit,
    onScrubValue: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onQueueClick: () -> Unit
) {
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .navigationBarsPadding(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatDuration(positionMs.toLong()),
                    color = GlassTextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(46.dp),
                    textAlign = TextAlign.Start
                )
                Slider(
                    value = positionMs,
                    onValueChange = { onScrubValue(it) },
                    onValueChangeFinished = onScrubFinished,
                    valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = GlassTextPrimary,
                        activeTrackColor = GlassTextPrimary,
                        inactiveTrackColor = GlassTextPrimary.copy(alpha = 0.25f)
                    )
                )
                Text(
                    text = formatDuration(durationMs),
                    color = GlassTextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(46.dp),
                    textAlign = TextAlign.End
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                IconButton(onClick = onPrevious) {
                    Icon(
                        YtmIcons.SkipPrevious,
                        contentDescription = "Previous",
                        tint = GlassTextPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier
                        .size(52.dp)
                        .background(Color.White.copy(alpha = 0.20f), CircleShape)
                ) {
                    Icon(
                        imageVector = if (isPlaying) YtmIcons.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = GlassTextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onNext) {
                    Icon(
                        YtmIcons.SkipNext,
                        contentDescription = "Next",
                        tint = GlassTextPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                // Queue shortcut — same glass pill language as the mini-player's button.
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onQueueClick)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        YtmIcons.QueueMusic,
                        contentDescription = null,
                        tint = GlassTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Queue", color = GlassTextPrimary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/**
 * Auto-scrolling synced lyrics. The active line scales up and brightens via
 * `animateFloatAsState` / `animateColorAsState` (inactive lines dim and soften), and
 * every line is tappable to seek the player straight to its timestamp.
 */
@Composable
private fun SyncedLyrics(
    lines: List<LyricLine>,
    positionMs: State<Long>,
    onSeek: (Long) -> Unit
) {
    val listState = rememberLazyListState()

    // Index of the line containing the current playback position (binary search over
    // the parsed timestamps; recomputed only when the 500 ms position tick lands).
    val currentLine = remember(lines, positionMs.value) {
        val position = positionMs.value
        if (lines.isEmpty() || position < lines[0].timeMs) {
            -1
        } else if (position >= lines.last().timeMs) {
            lines.size - 1
        } else {
            var low = 0
            var high = lines.size - 1
            while (low < high) {
                val mid = (low + high + 1) / 2
                if (lines[mid].timeMs <= position) low = mid else high = mid - 1
            }
            low
        }
    }

    // Follow playback smoothly — but never yank the list while the user is scrolling
    // it themselves (they get ~4 s of control before auto-follow resumes).
    var manualScrollUntil by remember { mutableLongStateOf(0L) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                manualScrollUntil = System.currentTimeMillis() + 4_000
            }
        }
    }
    LaunchedEffect(currentLine) {
        if (currentLine >= 0 && !listState.isScrollInProgress &&
            System.currentTimeMillis() >= manualScrollUntil
        ) {
            listState.animateScrollToItem((currentLine - 2).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(lines) { index, line ->
            val isActive = index == currentLine
            // Smooth scale + colour transitions as playback advances.
            val scale by animateFloatAsState(
                targetValue = if (isActive) 1.06f else 0.94f,
                animationSpec = tween(durationMillis = 350),
                label = "lyricScale"
            )
            val lineColor by animateColorAsState(
                targetValue = if (isActive) {
                    GlassTextPrimary
                } else {
                    // 0.6 alpha keeps the "dimmed" look while staying readable
                    // (and GlassTextPrimary flips with the light/dark glass theme).
                    GlassTextPrimary.copy(alpha = 0.6f)
                },
                animationSpec = tween(durationMillis = 350),
                label = "lyricColor"
            )
            Text(
                text = line.text,
                color = lineColor,
                fontSize = 23.sp,
                lineHeight = 30.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        // Keep the growing line's hit area stable for tap-to-seek.
                        alpha = if (line.text.isBlank()) 0f else 1f
                    }
                    .fillMaxWidth()
                    .clickable { onSeek(line.timeMs) },
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Unsynced (or "Full" mode) lyrics: just the text, softly scrolling on the glass canvas. */
@Composable
private fun StaticLyrics(lines: List<String>) {
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(lines) { _, line ->
            Text(
                text = line,
                color = GlassTextPrimary.copy(alpha = 0.8f),
                fontSize = 21.sp,
                lineHeight = 28.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Centre-stage message (loading / instrumental / not found) in the lyrics glass theme. */
@Composable
private fun GlassMessageState(
    title: String,
    body: String? = null,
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
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                color = GlassTextPrimary,
                strokeWidth = 3.dp
            )
            Spacer(Modifier.height(16.dp))
        }
        Text(title, color = GlassTextPrimary, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                body,
                color = GlassTextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
        if (actionLabel != null) {
            Spacer(Modifier.height(20.dp))
            // Glass pill action — same language as the docked controls' Queue button.
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(actionLabel, color = GlassTextPrimary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
