package com.offlinemusic.player.ui.components

import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.pluralSongs
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurface
import com.offlinemusic.player.ui.theme.YtmDivider
import com.offlinemusic.player.ui.theme.YtmTertiaryText

/**
 * "Add to playlist" for a single song: tick one or more existing playlists, or start a
 * new playlist that already contains this song. [existingPlaylistIds] is recomputed by
 * the caller on every playlist change, so ticks reflect the database instantly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: Track,
    playlists: List<PlaylistEntity>,
    playlistCovers: Map<Long, List<Track>>,
    playlistCounts: Map<Long, Int>,
    existingPlaylistIds: Set<Long>,
    onToggle: (playlistId: Long, checked: Boolean) -> Unit,
    onNewPlaylistClick: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = YtmSurface
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val listMaxHeight = maxHeight * 0.6f
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = "Add to playlist",
                    color = YtmPrimaryText,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = track.title,
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onNewPlaylistClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = YtmPrimaryText)
                    Spacer(Modifier.width(8.dp))
                    Text("+ New Playlist", color = YtmPrimaryText)
                }
                if (playlists.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(YtmIcons.PlaylistAdd, contentDescription = null, tint = YtmTertiaryText, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No playlists yet", color = YtmPrimaryText)
                        Text("Create one above to start organising.", color = YtmSecondaryText, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = listMaxHeight)
                    ) {
                        items(playlists, key = { it.id }) { playlist ->
                            val checked = playlist.id in existingPlaylistIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggle(playlist.id, !checked) }
                                    .heightIn(min = 60.dp)
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlaylistCoverGrid(
                                    tracks = playlistCovers[playlist.id].orEmpty(),
                                    modifier = Modifier.size(44.dp),
                                    cornerRadius = 8.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        playlist.name,
                                        color = YtmPrimaryText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        pluralSongs(playlistCounts[playlist.id] ?: 0),
                                        color = YtmSecondaryText,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { onToggle(playlist.id, it) },
                                    colors = CheckboxDefaults.colors(checkedColor = YtmAccent)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Current queue; tapping a row jumps to it, ✕ removes that entry, and "Clear upcoming"
 * drops everything after the current song. Rows are intentionally not keyed by track id —
 * "Play Next" may queue the same song more than once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<Track>,
    currentIndex: Int,
    isPlaying: Boolean,
    onPlayIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit = {},
    onClearUpcoming: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = YtmSurface.copy(alpha = 0.96f),
        scrimColor = Color.Black.copy(alpha = 0.55f),
        shape = sheetShape,
        modifier = Modifier.border(1.dp, YtmDivider.copy(alpha = 0.75f), sheetShape)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val listMaxHeight = maxHeight * 0.7f
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Queue",
                        color = YtmPrimaryText,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    Text(
                        text = if (currentIndex in queue.indices) "${currentIndex + 1} / ${queue.size}" else pluralSongs(queue.size),
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (currentIndex in queue.indices && currentIndex < queue.lastIndex) {
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = onClearUpcoming,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.textButtonColors(contentColor = YtmSecondaryText)
                        ) {
                            Text("Clear upcoming", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                val queueScroll = androidx.compose.foundation.lazy.rememberLazyListState(currentIndex.coerceAtLeast(0))
                if (currentIndex in queue.indices) {
                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                    TextButton(onClick = { scope.launch { queueScroll.scrollToItem(currentIndex) } }) {
                        Text("Now playing · ${queue[currentIndex].title}", color = YtmPrimaryText, maxLines = 1)
                    }
                }
                LazyColumn(
                    state = queueScroll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = listMaxHeight)
                ) {
                    items(queue.size) { index ->
                        val track = queue[index]
                        val isCurrent = index == currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlayIndex(index) }
                                .heightIn(min = 60.dp)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(track = track, modifier = Modifier.size(44.dp), cornerRadius = 8.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isCurrent) {
                                        NowPlayingBars(isPlaying = isPlaying, modifier = Modifier.padding(end = 6.dp))
                                    }
                                    Text(
                                        track.title,
                                        color = if (isCurrent) YtmAccentText else YtmPrimaryText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                                Text(
                                    track.artist,
                                    color = YtmSecondaryText,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(track.durationLabel, color = YtmTertiaryText, style = MaterialTheme.typography.labelMedium)
                            IconButton(onClick = { onRemoveIndex(index) }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove ${track.title} from queue",
                                    tint = YtmTertiaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
