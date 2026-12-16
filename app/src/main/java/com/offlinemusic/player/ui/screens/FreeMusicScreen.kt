package com.offlinemusic.player.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.download.DownloadPrefs
import com.offlinemusic.player.download.SongDownloader
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmError
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceElevated
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant
import com.offlinemusic.player.ui.theme.YtmSuccess
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import com.offlinemusic.player.ui.viewmodels.DownloadsViewModel

/**
 * Downloads run in [DownloadsViewModel] and continue while the user is elsewhere in the app.
 */
@Composable
fun FreeMusicScreen(
    downloadsViewModel: DownloadsViewModel,
    /** A link shared to Music (Android share sheet); pre-fills the link box. */
    initialLink: String?,
    onBack: () -> Unit
) {
    val mobileData by downloadsViewModel.mobileData.collectAsStateWithLifecycle()
    val jobs by downloadsViewModel.jobs.collectAsStateWithLifecycle()

    var linkText by rememberSaveable { mutableStateOf(initialLink ?: "") }
    LaunchedEffect(initialLink) { if (!initialLink.isNullOrBlank()) linkText = initialLink }

    val supported = DownloadPrefs.supported()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item { DetailTopBar(label = "Downloads", onBack = onBack) }

        if (!supported) {
            item {
                BodyText("Saving into the shared Music folder needs Android 10 or newer. Everything else in Music works as before.")
            }
            return@LazyColumn
        }

        if (jobs.isNotEmpty()) {
            item { SectionLabel("Downloads") }
            items(jobs, key = { "job-${it.id}" }) { job -> JobRow(job = job, onCancel = { downloadsViewModel.cancel(job.id) }, onDismiss = { downloadsViewModel.dismiss(job.id) }) }
        }

        item { SectionLabel("Download from a link") }
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = linkText,
                    onValueChange = { linkText = it },
                    label = { Text("https://…/song.mp3") },
                    placeholder = { Text("Direct link to an audio file") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (linkText.isNotBlank()) downloadsViewModel.downloadLink(linkText) }),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { downloadsViewModel.downloadLink(linkText) },
                        enabled = linkText.isNotBlank()
                    ) { Text("Download") }
                    Text(
                        text = "Saved to Music/Downloads. Must be a direct file link (mp3, m4a, flac, ogg, wav) — a web page will not work.",
                        color = YtmTertiaryText,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item { SectionLabel("Settings") }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = mobileData, role = Role.Switch, onValueChange = { downloadsViewModel.setMobileData(it) })
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Download over mobile data", color = YtmPrimaryText, style = MaterialTheme.typography.bodyLarge)
                    Text("Off: downloads wait for Wi‑Fi", color = YtmSecondaryText, style = MaterialTheme.typography.bodyMedium)
                }
                Switch(checked = mobileData, onCheckedChange = null)
            }
        }
    }
}

/** One download in flight or just finished, newest first. */
@Composable
private fun JobRow(job: DownloadsViewModel.Job, onCancel: () -> Unit, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val (icon, tint) = when (job.state) {
                DownloadsViewModel.JobState.RUNNING -> null to YtmPrimaryText
                DownloadsViewModel.JobState.DONE -> Icons.Filled.Check to YtmSuccess
                DownloadsViewModel.JobState.FAILED -> Icons.Filled.Warning to YtmError
            }
            if (icon != null) Icon(icon, contentDescription = null, tint = tint!!, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = job.title,
                color = YtmPrimaryText,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val status = when (job.state) {
                DownloadsViewModel.JobState.RUNNING -> if (job.total > 0) "${job.received * 100 / job.total}%" else formatBytes(job.received)
                DownloadsViewModel.JobState.DONE -> "Downloaded"
                DownloadsViewModel.JobState.FAILED -> if (job.message == SongDownloader.CANCELLED) "Cancelled" else "Failed"
            }
            Text(status, color = YtmSecondaryText, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(4.dp))
            if (job.state == DownloadsViewModel.JobState.RUNNING) {
                IconButton(onClick = onCancel) { Icon(Icons.Filled.Close, contentDescription = "Cancel download of ${job.title}", tint = YtmSecondaryText) }
            } else {
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = YtmTertiaryText) }
            }
        }
        if (job.state == DownloadsViewModel.JobState.RUNNING) {
            if (job.total > 0) {
                LinearProgressIndicator(
                    progress = { (job.received.toFloat() / job.total).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = YtmAccent,
                    trackColor = YtmSurfaceVariant
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp), color = YtmAccent, trackColor = YtmSurfaceVariant)
            }
        } else if (job.state == DownloadsViewModel.JobState.FAILED && job.message != SongDownloader.CANCELLED) {
            Text(job.message ?: "", color = YtmError, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 26.dp, top = 2.dp))
        }
    }
}

@Composable
private fun BodyText(text: String, error: Boolean = false) {
    Text(
        text = text,
        color = if (error) YtmError else YtmSecondaryText,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}
