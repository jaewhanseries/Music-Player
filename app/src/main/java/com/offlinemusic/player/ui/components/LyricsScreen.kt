package com.offlinemusic.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.lyrics.LyricLine
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.theme.YtmBackground
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import com.offlinemusic.player.ui.viewmodels.LyricsUi

/**
 * Full-screen lyrics for the current song. Timed lyrics keep the line being sung highlighted
 * and centred (tap any line to jump there); plain lyrics scroll as text. [positionMs] is a
 * [State] on purpose: the 500 ms ticker recomposes only this screen, not the app.
 */
@Composable
fun LyricsScreen(
    track: Track,
    lyrics: LyricsUi,
    positionMs: State<Long>,
    onClose: () -> Unit,
    onSeek: (Long) -> Unit,
    onFetch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(YtmBackground)
            .systemBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Close", tint = YtmPrimaryText)
            }
            Text(
                text = "Lyrics",
                color = YtmSecondaryText,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            IconButton(onClick = onFetch) {
                Icon(Icons.Filled.Refresh, contentDescription = "Look up lyrics again", tint = YtmPrimaryText)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArtwork(track = track, modifier = Modifier.size(56.dp), cornerRadius = 10.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = YtmPrimaryText,
                    style = MaterialTheme.typography.titleMedium,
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

        when {
            // Only show the spinner when there is nothing to show yet; a refresh keeps the
            // current lyrics on screen.
            lyrics.loading && !lyrics.fetched -> MessageState(title = "Finding lyrics…", body = null, loading = true)
            lyrics.instrumental -> MessageState(title = "Instrumental", body = "This song has no lyrics.")
            lyrics.notFound -> MessageState(
                title = "No lyrics found",
                body = "The lyrics database has nothing that matches this song yet.",
                actionLabel = "Try again",
                onAction = onFetch
            )
            !lyrics.fetched -> MessageState(
                title = "Lyrics not looked up yet",
                body = "Search the lyrics database for this song. It needs a connection once; the result is saved on this phone.",
                actionLabel = "Find lyrics",
                onAction = onFetch
            )
            lyrics.hasSyncedLyrics -> SyncedLyrics(lines = lyrics.syncedLines, positionMs = positionMs, onSeek = onSeek)
            lyrics.plainLines.isNotEmpty() -> PlainLyrics(lines = lyrics.plainLines)
            else -> MessageState(title = "No lyrics", body = "Nothing to show for this song.", actionLabel = "Try again", onAction = onFetch)
        }
    }
}

/** Timed lyrics: the current line is highlighted and kept near the top; tap a line to seek. */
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
    LaunchedEffect(currentLine) {
        if (currentLine >= 0 && !listState.isScrollInProgress && System.currentTimeMillis() >= manualScrollUntil) {
            listState.animateScrollToItem((currentLine - 2).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
    ) {
        itemsIndexed(lines) { index, line ->
            val active = index == currentLine
            Text(
                text = line.text,
                color = if (active) YtmPrimaryText else YtmTertiaryText,
                style = if (active) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSeek(line.timeMs) }
                    .padding(vertical = 10.dp)
            )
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
                color = YtmSecondaryText,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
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
