package com.offlinemusic.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.data.model.hasEmbeddedPicture
import com.offlinemusic.player.data.model.formatSize
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmError
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceElevated

/** Text-input dialog used to name / rename a playlist. */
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
        icon = { Icon(YtmIcons.PlaylistAdd, contentDescription = null, tint = YtmPrimaryText) },
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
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
        containerColor = YtmSurfaceElevated
    )
}

/** Yes/No confirmation (used for "Delete playlist?"). */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    icon: ImageVector? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = if (icon != null) {
            { Icon(icon, contentDescription = null, tint = if (destructive) YtmError else YtmPrimaryText) }
        } else {
            null
        },
        title = { Text(title) },
        text = { Text(text, color = YtmSecondaryText) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (destructive) YtmError else YtmPrimaryText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        containerColor = YtmSurfaceElevated
    )
}

/** Read-only details of a track (path, format, size, …). */
@Composable
fun SongInfoDialog(track: Track, onDismiss: () -> Unit) {
    val context = LocalContext.current
    // What the song's picture is: its own (from the file's tags) or the album's shared one.
    var artworkNote by remember(track.id) { mutableStateOf("checking…") }
    LaunchedEffect(track.id) {
        artworkNote = withContext(Dispatchers.IO) {
            when (hasEmbeddedPicture(context, track.uri)) {
                true -> "Own picture in the file"
                false -> "None in the file — shows the album's picture"
                null -> "File could not be read"
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Song info") },
        text = {
            Column {
                InfoLine("Title", track.title)
                InfoLine("Artist", track.artist)
                InfoLine("Album", track.album)
                InfoLine("Artwork", artworkNote)
                InfoLine("Duration", formatDuration(track.durationMs))
                InfoLine("Folder", track.folderPath.ifBlank { "—" })
                InfoLine("Type", track.mimeType.ifBlank { "—" })
                InfoLine("Size", formatSize(track.sizeBytes))
                InfoLine("Track ID", track.id.toString())
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        containerColor = YtmSurfaceElevated
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = YtmAccent,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(84.dp)
        )
        Text(
            text = value,
            color = YtmPrimaryText,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}
