package com.offlinemusic.player.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.data.model.formatSize
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: Track,
    playlists: List<PlaylistEntity>,
    existingPlaylistIds: Set<Long>,
    onToggle: (playlistId: Long, checked: Boolean) -> Unit,
    onNewPlaylistClick: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = YtmSurfaceVariant
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val listMaxHeight = maxHeight * 0.6f
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("Add to playlist", color = YtmPrimaryText)
            Text(track.title, color = YtmSecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onNewPlaylistClick, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = YtmPrimaryText)
                Spacer(Modifier.width(8.dp))
                Text("+ New Playlist", color = YtmPrimaryText)
            }
            LazyColumn(modifier = Modifier.heightIn(max = listMaxHeight)) {
                items(playlists, key = { it.id }) { playlist ->
                    val checked = playlist.id in existingPlaylistIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(playlist.id, !checked) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggle(playlist.id, it) },
                            colors = CheckboxDefaults.colors(checkedColor = YtmAccent)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(playlist.name, color = YtmPrimaryText, modifier = Modifier.weight(1f))
                        if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = YtmAccent)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSongsSheet(
    allTracks: List<Track>,
    existingTrackIds: Set<Long>,
    onAdd: (selectedIds: List<Long>) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val filtered = remember(query, allTracks) {
        if (query.isBlank()) allTracks
        else allTracks.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.album.contains(query, ignoreCase = true)
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = YtmSurfaceVariant
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val songsMaxHeight = maxHeight * 0.55f
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("Add songs", color = YtmPrimaryText)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search songs") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = songsMaxHeight)) {
                items(filtered, key = { it.id }) { track ->
                    val isExisting = track.id in existingTrackIds
                    val isChecked = track.id in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isExisting) {
                                selected = if (isChecked) selected - track.id else selected + track.id
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked || isExisting,
                            enabled = !isExisting,
                            onCheckedChange = {
                                if (!isExisting) selected = if (isChecked) selected - track.id else selected + track.id
                            },
                            colors = CheckboxDefaults.colors(checkedColor = YtmAccent)
                        )
                        Spacer(Modifier.width(8.dp))
                        TrackArtwork(track = track, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, color = YtmPrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = YtmSecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isExisting) Text("Added", color = YtmSecondaryText)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onAdd(selected.toList()) },
                enabled = selected.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = YtmPrimaryText,
                    contentColor = androidx.compose.ui.graphics.Color.Black
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Add ${selected.size} song${if (selected.size == 1) "" else "s"}")
            }
            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<Track>,
    currentIndex: Int,
    onPlayIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = YtmSurfaceVariant
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val queueMaxHeight = maxHeight * 0.7f
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("Queue", color = YtmPrimaryText)
            Spacer(Modifier.height(12.dp))
            LazyColumn(modifier = Modifier.heightIn(max = queueMaxHeight)) {
                items(queue.size) { index ->
                    val track = queue[index]
                    val isCurrent = index == currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayIndex(index) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(track = track, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                track.title,
                                color = if (isCurrent) YtmAccent else YtmPrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(track.artist, color = YtmSecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

@Composable
fun PlaylistNameDialog(
    title: String,
    initialName: String = "",
    confirmLabel: String = "Save",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = YtmPrimaryText) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Playlist name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        containerColor = YtmSurfaceVariant
    )
}

@Composable
fun SongInfoDialog(track: Track, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Song info", color = YtmPrimaryText) },
        text = {
            Column {
                InfoLine("Title", track.title)
                InfoLine("Artist", track.artist)
                InfoLine("Album", track.album)
                InfoLine("Duration", formatDuration(track.durationMs))
                InfoLine("Folder", track.folderPath.ifBlank { "—" })
                InfoLine("Type", track.mimeType.ifBlank { "—" })
                InfoLine("Size", formatSize(track.sizeBytes))
                InfoLine("Track ID", track.id.toString())
                InfoLine("URI", track.uri.toString())
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        containerColor = YtmSurfaceVariant
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 4.dp)) {
        Text("$label: ", color = YtmSecondaryText, modifier = Modifier.weight(1f))
        Text(value, color = YtmPrimaryText, modifier = Modifier.weight(2f))
    }
}

