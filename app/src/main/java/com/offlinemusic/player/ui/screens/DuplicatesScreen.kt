package com.offlinemusic.player.ui.screens

import android.app.Activity
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.DuplicateGroup
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.bitrateKbps
import com.offlinemusic.player.data.model.displayPath
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.data.model.formatSize
import com.offlinemusic.player.ui.components.TrackArtwork
import com.offlinemusic.player.ui.pluralSongs
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmError
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSuccess
import com.offlinemusic.player.ui.theme.YtmTertiaryText

/**
 * Settings → Library → Find duplicates: every song that exists twice or more, grouped, with
 * where each copy lives, its size and bitrate, the largest copy marked *Best quality*. Tap a
 * copy to play it; the bin moves a copy to the system trash (Android 11+ asks you to confirm —
 * the app never deletes a file on its own). [onRescan] runs after a copy is gone.
 */
@Composable
fun DuplicatesScreen(
    groups: List<DuplicateGroup<Track>>,
    isScanning: Boolean,
    currentTrackId: Long?,
    isPlaying: Boolean,
    onTrackClick: (Track) -> Unit,
    onRescan: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val trashLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) onRescan()
    }
    val canTrash = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item { DetailTopBar(label = "Duplicates", onBack = onBack) }
        val copyCount = groups.sumOf { it.copies.size }
        when {
            groups.isEmpty() && isScanning -> Unit
            groups.isEmpty() -> item {
                EmptyState(
                    icon = YtmIcons.MusicNote,
                    title = "No duplicates",
                    body = "Every song in your library exists once. Rescan after copying files over to check again."
                )
            }
            else -> {
                item {
                    CountRow("${groups.size} ${if (groups.size == 1) "group" else "groups"} · ${pluralSongs(copyCount)}")
                }
                groups.forEach { group ->
                    item(key = "group-${group.title}-${group.artist}") {
                        GroupHeader(group = group)
                    }
                    items(group.copies, key = { "copy-${it.id}" }) { track ->
                        DuplicateRow(
                            track = track,
                            isBest = track.id == group.copies.first().id && group.copies.size > 1,
                            isCurrent = track.id == currentTrackId,
                            isPlaying = isPlaying,
                            onClick = { onTrackClick(track) },
                            onTrash = if (canTrash) {
                                {
                                    // System dialog: "Allow Music to move this file to the trash?"
                                    val request = runCatching {
                                        MediaStore.createTrashRequest(context.contentResolver, listOf(track.uri), true)
                                    }.getOrNull()
                                    if (request != null) trashLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                                }
                            } else {
                                null
                            }
                        )
                    }
                    item(key = "gap-${group.title}-${group.artist}") { Spacer(Modifier.height(8.dp)) }
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(group: DuplicateGroup<Track>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)
    ) {
        Text(
            text = group.title,
            color = YtmPrimaryText,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${group.artist} · ${group.copies.size} copies",
            color = YtmSecondaryText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DuplicateRow(
    track: Track,
    isBest: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onTrash: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(track = track, modifier = Modifier.size(44.dp), cornerRadius = 8.dp)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.folderPath.substringAfterLast('/').ifBlank { "Unknown folder" },
                    color = if (isCurrent) YtmAccentText else YtmPrimaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isBest) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Best quality",
                        color = YtmSuccess,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .background(YtmSuccess.copy(alpha = 0.14f), RoundedCornerShape(50))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            val kbps = bitrateKbps(track.sizeBytes, track.durationMs)
            val details = buildList {
                add(displayPath(track.folderPath).ifBlank { track.folderPath.ifBlank { "On this device" } })
                add(formatSize(track.sizeBytes))
                add(formatDuration(track.durationMs))
                if (kbps > 0) add("$kbps kbit/s")
            }
            Text(
                text = details.joinToString(" · "),
                color = YtmTertiaryText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onTrash != null) {
            IconButton(onClick = onTrash) {
                Icon(Icons.Filled.Delete, contentDescription = "Move this copy to the trash", tint = YtmError)
            }
        } else {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = YtmTertiaryText)
        }
    }
}
