package com.offlinemusic.player.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.PlaylistSort
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.ui.components.PlaylistCoverGrid
import com.offlinemusic.player.ui.components.SongMenuAction
import com.offlinemusic.player.ui.components.SongRow
import com.offlinemusic.player.ui.components.rememberReorderDragState
import com.offlinemusic.player.ui.components.reorderDragHandle
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmBackground
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceElevated
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistEntity,
    tracksInOrder: List<Track>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    onToggleFavorite: (Track) -> Unit,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: (Track, SongMenuAction) -> Unit,
    onRemoveTrack: (Track) -> Unit,
    onAddSongsClick: () -> Unit,
    /** New order after a drag; the owner persists it. */
    onReorder: (orderedTrackIds: List<Long>) -> Unit = {},
    /** Sort switched via the header's "Sort" menu (automatic A→Z or custom order). */
    onSortChange: (PlaylistSort) -> Unit = {}
) {
    // Local copy that can be reordered instantly while dragging; reset whenever the
    // persisted order (from the database) changes.
    var order by remember(tracksInOrder) { mutableStateOf(tracksInOrder) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val dragState = rememberReorderDragState()

    fun moveItem(fromKey: Any, toKey: Any) {
        if (fromKey !is Long || toKey !is Long) return // header items aren't reorderable
        val from = order.indexOfFirst { it.id == fromKey }
        val to = order.indexOfFirst { it.id == toKey }
        if (from < 0 || to < 0 || from == to) return
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    val totalDurationMs = remember(tracksInOrder) { tracksInOrder.sumOf { it.durationMs } }
    val songCountLabel = if (tracksInOrder.size == 1) "1 song" else "${tracksInOrder.size} songs"

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 16.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = YtmPrimaryText)
                }
                Text("Playlist", color = YtmSecondaryText, style = MaterialTheme.typography.labelLarge)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlaylistCoverGrid(
                    tracks = tracksInOrder.take(4),
                    modifier = Modifier.size(176.dp),
                    cornerRadius = 16.dp
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = playlist.name,
                    color = YtmPrimaryText,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (totalDurationMs > 0) "$songCountLabel · ${formatDuration(totalDurationMs)}" else songCountLabel,
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onPlayAll,
                        enabled = tracksInOrder.isNotEmpty(),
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
                        enabled = tracksInOrder.isNotEmpty(),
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
                if (playlist.isFavorites) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Tap ♥ on any song to add it here",
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.labelMedium
                    )
                } else {
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onAddSongsClick,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = YtmSurfaceVariant, contentColor = YtmPrimaryText),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = YtmPrimaryText, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add songs", color = YtmPrimaryText)
                }
                }
                Spacer(Modifier.height(4.dp))
                PlaylistSortMenu(sort = playlist.sort, onSortChange = onSortChange)
            }
            Spacer(Modifier.height(16.dp))
        }

        if (tracksInOrder.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        if (playlist.isFavorites) YtmIcons.HeartOutline else YtmIcons.PlaylistAdd,
                        contentDescription = null,
                        tint = YtmSecondaryText,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (playlist.isFavorites) "No favorites yet" else "No songs yet",
                        color = YtmPrimaryText,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (playlist.isFavorites) "Tap ♥ on any song — in a list or in Now Playing — and it will appear here."
                        else "Add songs from your library, or swipe a song left to remove it later.",
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                    if (!playlist.isFavorites) {
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = onAddSongsClick) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = YtmPrimaryText)
                            Spacer(Modifier.width(6.dp))
                            Text("Add songs", color = YtmPrimaryText)
                        }
                    }
                }
            }
        } else {
            item {
                Text(
                    text = when {
                        playlist.sort == PlaylistSort.TITLE -> "Sorted A→Z by title · swipe a song left to remove it"
                        playlist.sort == PlaylistSort.ARTIST -> "Sorted A→Z by artist · swipe a song left to remove it"
                        playlist.isFavorites -> "Touch & hold a song to drag it into a new order · swipe left or tap ♥ to remove it"
                        else -> "Swipe a song left to remove it · touch & hold a song to drag it into a new order"
                    },
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            items(order, key = { it.id }) { track ->
                val dismissState = rememberSwipeToDismissBoxState()
                LaunchedEffect(dismissState.currentValue) {
                    if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
                        onRemoveTrack(track)
                        // Reset so the same row can be re-added and swiped again.
                        dismissState.reset()
                    }
                }
                val isDragging = dragState.draggingKey == track.id
                val customOrder = playlist.sort == PlaylistSort.CUSTOM
                val rowModifier = Modifier
                    .graphicsLayer { translationY = if (isDragging) dragState.dragOffsetY else 0f }
                    .shadow(if (isDragging) 12.dp else 0.dp, RoundedCornerShape(12.dp))
                    .background(if (isDragging) YtmSurfaceVariant else Color.Transparent, RoundedCornerShape(12.dp))
                SwipeToDismissBox(
                    state = dismissState,
                    // While dragging, the row must snap to its new slot (translation is applied
                    // separately) and draw above its neighbours.
                    modifier = if (isDragging) Modifier.zIndex(1f) else Modifier.animateItem(),
                    // Neutral surface behind the sliding row — no alarm colour for a reversible action
                    // (the message at the bottom offers Undo).
                    backgroundContent = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(YtmSurfaceElevated)
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = YtmPrimaryText)
                        }
                    },
                    enableDismissFromStartToEnd = false,
                    enableDismissFromEndToStart = !dragState.isDragging
                ) {
                    SongRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying,
                        onClick = { onTrackClick(track) },
                        onMenuAction = { onTrackMenu(track, it) },
                        isFavorite = track.id in favoriteIds,
                        onToggleFavorite = { onToggleFavorite(track) },
                        // Dragging only makes sense in Custom order; a Title-sorted playlist is A→Z.
                        modifier = if (customOrder) rowModifier.reorderDragHandle(
                            state = dragState,
                            key = track.id,
                            listState = listState,
                            scope = scope,
                            haptics = haptics,
                            onMove = { fromKey, toKey -> moveItem(fromKey, toKey) },
                            onDragStopped = { onReorder(order.map { it.id }) }
                        ) else rowModifier
                    )
                }
            }
        }
    }
}

/** "Sort: Title ▾" — switches the playlist between automatic A→Z order (title or artist) and its custom order. */
@Composable
private fun PlaylistSortMenu(sort: PlaylistSort, onSortChange: (PlaylistSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clickable { expanded = true }
                .heightIn(min = 40.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sort", color = YtmSecondaryText, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(6.dp))
            Text(sort.label, color = YtmPrimaryText, style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Sort by", tint = YtmPrimaryText)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = YtmSurfaceElevated
        ) {
            PlaylistSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    trailingIcon = if (option == sort) ({
                        Icon(Icons.Filled.Check, contentDescription = null, tint = YtmAccent)
                    }) else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSortChange(option)
                    }
                )
            }
        }
    }
}
