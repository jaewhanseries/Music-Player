package com.offlinemusic.player.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.displayArtist
import com.offlinemusic.player.data.model.displayTitle
import com.offlinemusic.player.data.model.isUnknownArtist
import com.offlinemusic.player.ui.pluralSongs
import com.offlinemusic.player.ui.theme.GlassSurface
import com.offlinemusic.player.ui.theme.GlassTextPrimary
import com.offlinemusic.player.ui.theme.GlassTextSecondary
import com.offlinemusic.player.ui.theme.LocalGlassColors
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import kotlinx.coroutines.CoroutineScope

/**
 * One queue entry: a stable token (the row's absolute index in the ViewModel queue when
 * the list was built — deliberately *not* the track id, because "Play Next" may queue the
 * same song more than once) plus the track itself.
 */
private data class QueueRow(val token: Int, val track: Track)

/**
 * Up Next drawer as a frosted-glass [ModalBottomSheet].
 *
 * - **NOW PLAYING** — a highlighted glass card with the animated equalizer bars.
 * - **UP NEXT** — scrollable rows: tap to jump, long-press to drag-reorder, swipe left
 *   to remove, plus a "Clear" pill that drops everything after the current song.
 *
 * Reordering runs against a local `SnapshotStateList` while the finger is down (so the
 * LazyColumn never rebuilds under the drag) and persists the final position via [onMove]
 * on release. Rows are keyed by their queue index, never by track id — duplicates.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun QueueBottomSheet(
    queue: List<Track>,
    currentIndex: Int,
    isPlaying: Boolean,
    onPlayIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit = {},
    onMove: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onClearUpcoming: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val glass = LocalGlassColors.current
    val currentTrack = queue.getOrNull(currentIndex)
    val hasUpcoming = currentIndex in queue.indices && currentIndex < queue.lastIndex
    // First absolute index of the up-next region (the row right after the current song).
    val upNextStart = currentIndex + 1

    // Local copy of the up-next region. A SnapshotStateList (not a plain List parameter)
    // keeps a stable identity, so the long-press gesture handlers — which are only
    // re-attached when their pointerInput keys change — always read the live order.
    val rows = remember(queue, currentIndex) {
        mutableStateListOf<QueueRow>().apply {
            queue.drop(upNextStart).forEachIndexed { offset, track ->
                add(QueueRow(token = upNextStart + offset, track = track))
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        dragHandle = { GlassSheetDragHandle() }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val listMaxHeight = maxHeight * 0.62f
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                // 1 dp hairline: bright top edge fading into the bottom edge — glass rim.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Brush.verticalGradient(listOf(glass.borderTop, glass.borderBottom)))
                )
                Spacer(Modifier.height(10.dp))

                // ---- Header: title, count, Clear pill --------------------------------
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Queue",
                        color = GlassTextPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    Text(
                        text = pluralSongs(queue.size),
                        color = GlassTextSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (hasUpcoming) {
                        Spacer(Modifier.width(10.dp))
                        // "Clear" pill in the sheet's glass chip language.
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable { onClearUpcoming() }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Clear",
                                color = GlassTextPrimary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                // ---- NOW PLAYING ------------------------------------------------------
                Text(
                    text = "NOW PLAYING",
                    color = GlassTextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .padding(start = 4.dp, bottom = 6.dp)
                        .semantics { heading() }
                )
                if (currentTrack != null) {
                    GlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(
                                track = currentTrack,
                                modifier = Modifier.size(44.dp),
                                cornerRadius = 10.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NowPlayingBars(
                                        isPlaying = isPlaying,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    Text(
                                        text = currentTrack.displayTitle,
                                        color = YtmAccent,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                                Text(
                                    text = currentTrack.displayArtist,
                                    color = if (currentTrack.isUnknownArtist) YtmTertiaryText else GlassTextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = currentTrack.durationLabel,
                                color = GlassTextSecondary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))

                // ---- UP NEXT ----------------------------------------------------------
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "UP NEXT",
                        color = GlassTextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp, bottom = 6.dp)
                            .semantics { heading() }
                    )
                    Text(
                        text = "Long-press to reorder · swipe to remove",
                        color = GlassTextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                if (rows.isEmpty()) {
                    Text(
                        text = "Nothing up next.",
                        color = GlassTextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                    )
                } else {
                    val listState = rememberLazyListState()
                    val scope = rememberCoroutineScope()
                    val haptics = LocalHapticFeedback.current
                    val dragState = rememberReorderDragState()

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = listMaxHeight),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(rows, key = { it.token }) { row ->
                            QueueRowItem(
                                row = row,
                                rows = rows,
                                upNextStart = upNextStart,
                                // animateItem()/zIndex need LazyItemScope — only the
                                // items() call site has it, so build it here.
                                itemModifier = if (dragState.draggingKey == row.token) {
                                    Modifier.zIndex(1f)
                                } else {
                                    Modifier.animateItem()
                                },
                                dragState = dragState,
                                listState = listState,
                                scope = scope,
                                haptics = haptics,
                                onPlayIndex = onPlayIndex,
                                onRemoveIndex = onRemoveIndex,
                                onMove = onMove
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** One swipeable, long-press-draggable queue row. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun QueueRowItem(
    row: QueueRow,
    rows: androidx.compose.runtime.snapshots.SnapshotStateList<QueueRow>,
    upNextStart: Int,
    itemModifier: Modifier,
    dragState: ReorderDragState,
    listState: LazyListState,
    scope: CoroutineScope,
    haptics: HapticFeedback,
    onPlayIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit
) {
    val track = row.track
    val isDragging = dragState.draggingKey == row.token

    // Live list reorder while dragging; the ViewModel is only told on release.
    fun moveItem(fromKey: Any, toKey: Any) {
        if (fromKey !is Int || toKey !is Int) return
        val from = rows.indexOfFirst { it.token == fromKey }
        val to = rows.indexOfFirst { it.token == toKey }
        if (from < 0 || to < 0 || from == to) return
        rows.add(to, rows.removeAt(from))
    }

    // Swipe-left removal, mirroring PlaylistDetailScreen: settle at EndToStart → remove
    // by the row's queue index and reset so an undo/re-add can be swiped again.
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onRemoveIndex(row.token)
            dismissState.reset()
        }
    }

    val rowModifier = Modifier
        .graphicsLayer { translationY = if (isDragging) dragState.dragOffsetY else 0f }
        .shadow(if (isDragging) 12.dp else 0.dp, RoundedCornerShape(14.dp))
        .background(
            if (isDragging) Color.White.copy(alpha = 0.16f) else Color.Transparent,
            RoundedCornerShape(14.dp)
        )

    SwipeToDismissBox(
        state = dismissState,
        // While dragging, the row snaps to its slot instead of sliding away.
        modifier = itemModifier,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = GlassTextPrimary)
            }
        },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = !dragState.isDragging
    ) {
        Row(
            modifier = rowModifier
                .fillMaxWidth()
                .reorderDragHandle(
                    state = dragState,
                    key = row.token,
                    listState = listState,
                    scope = scope,
                    haptics = haptics,
                    onMove = ::moveItem,
                    onDragStopped = {
                        // Adjacent swaps during the drag equal one move from the token's
                        // original absolute index to its final slot in the full queue.
                        val from = row.token
                        val localIndex = rows.indexOfFirst { it.token == row.token }
                        if (localIndex >= 0) {
                            val to = upNextStart + localIndex
                            if (to != from) onMove(from, to)
                        }
                    }
                )
                .clickable { onPlayIndex(row.token) }
                .padding(horizontal = 8.dp, vertical = 6.dp),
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
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.displayArtist,
                    color = if (track.isUnknownArtist) YtmTertiaryText else GlassTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = track.durationLabel,
                color = GlassTextSecondary,
                style = MaterialTheme.typography.labelMedium
            )
            // Drag affordance — long-press anywhere on the row to reorder. The
            // description tells TalkBack users the gesture exists.
            Icon(
                YtmIcons.QueueMusic,
                contentDescription = "Reorder ${track.displayTitle}",
                tint = GlassTextSecondary.copy(alpha = 0.55f),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(16.dp)
            )
            IconButton(onClick = { onRemoveIndex(row.token) }) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Remove ${track.displayTitle} from queue",
                    tint = YtmTertiaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Neutral glass drag handle for the sheet's top edge. */
@Composable
private fun GlassSheetDragHandle() {
    val glass = LocalGlassColors.current
    Box(
        modifier = Modifier
            .padding(top = 10.dp, bottom = 4.dp)
            .width(36.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(glass.borderTop.copy(alpha = 0.6f))
    )
}
