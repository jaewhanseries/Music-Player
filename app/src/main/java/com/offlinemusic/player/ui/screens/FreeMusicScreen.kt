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
import com.offlinemusic.player.download.DownloadPrefs
import com.offlinemusic.player.download.Jamendo
import com.offlinemusic.player.download.JamendoSearch
import com.offlinemusic.player.download.JamendoTrack
import com.offlinemusic.player.download.SearchScope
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
 * Home ⋮ → "Free music & downloads": paste a link to an audio file, or search Jamendo
 * (Creative Commons songs by independent artists) and keep what you like. Downloads run in
 * the [DownloadsViewModel] and continue while the user is elsewhere in the app.
 */
@Composable
fun FreeMusicScreen(
    downloadsViewModel: DownloadsViewModel,
    /** A link shared to Music (Android share sheet); pre-fills the link box. */
    initialLink: String?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clientId by downloadsViewModel.clientId.collectAsStateWithLifecycle()
    val mobileData by downloadsViewModel.mobileData.collectAsStateWithLifecycle()
    val jobs by downloadsViewModel.jobs.collectAsStateWithLifecycle()
    val search by downloadsViewModel.search.collectAsStateWithLifecycle()

    var linkText by rememberSaveable { mutableStateOf(initialLink ?: "") }
    var query by rememberSaveable { mutableStateOf("") }
    var scopeName by rememberSaveable { mutableStateOf(SearchScope.TITLE.name) }
    val scope = SearchScope.entries.firstOrNull { it.name == scopeName } ?: SearchScope.TITLE
    var showIdDialog by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(initialLink) { if (!initialLink.isNullOrBlank()) linkText = initialLink }

    val supported = DownloadPrefs.supported()
    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item { DetailTopBar(label = "Free music & downloads", onBack = onBack) }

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

        item { SectionLabel("Free music (Jamendo)") }
        if (clientId.isBlank()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BodyText(
                        "Search half a million songs by independent artists, published under Creative Commons — free to keep. " +
                            "Jamendo asks for a free Client ID per app: register yours once (about five minutes), then type it here. " +
                            "It stays on this phone."
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showIdDialog = true }) { Text("Enter Client ID") }
                        TextButton(onClick = { openUrl(Jamendo.DEVELOPER_PORTAL) }) { Text("Get one (free)") }
                    }
                }
            }
        } else {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search Jamendo") },
                    placeholder = { Text(if (scope == SearchScope.GENRE) "e.g. jazz, chill" else "Song title, artist") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { downloadsViewModel.search(query, scope) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
            }
            item {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchScope.entries.forEach { option ->
                        FilterChip(
                            selected = option == scope,
                            onClick = {
                                scopeName = option.name
                                if (query.isNotBlank()) downloadsViewModel.search(query, option)
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
            }
            val result = search.result
            when {
                search.loading -> item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center
                    ) { CircularProgressIndicator(modifier = Modifier.size(28.dp), color = YtmPrimaryText, strokeWidth = 3.dp) }
                }
                result is JamendoSearch.Failed -> item { BodyText(result.reason, error = true) }
                result is JamendoSearch.Found && result.tracks.isEmpty() -> item { BodyText("No songs on Jamendo match “${search.query}”. Try the title alone, or fewer words.") }
                result is JamendoSearch.Found -> {
                    item { CountRow("${result.tracks.size} ${if (result.tracks.size == 1) "song" else "songs"} · best match first") }
                    items(result.tracks, key = { "jamendo-${it.id}" }) { track ->
                        val running = jobs.any { it.state == DownloadsViewModel.JobState.RUNNING && it.title == track.title }
                        JamendoRow(
                            track = track,
                            downloading = running,
                            onDownload = { downloadsViewModel.downloadJamendo(track) },
                            onOpen = { if (track.pageUrl.isNotBlank()) openUrl(track.pageUrl) }
                        )
                    }
                }
                else -> item {
                    BodyText(
                        "Results show a licence badge (e.g. CC BY-NC-SA). Download only what the artist allows — the credit is written " +
                            "into the file's tags so it travels with the song. Saved to Music/Jamendo."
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
        if (clientId.isNotBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showIdDialog = true }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Jamendo Client ID", color = YtmPrimaryText, style = MaterialTheme.typography.bodyLarge)
                        Text(masked(clientId) + " · tap to change or remove", color = YtmSecondaryText, style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = YtmTertiaryText)
                }
            }
        }
    }

    if (showIdDialog) {
        ClientIdDialog(
            current = clientId,
            onSave = {
                downloadsViewModel.setClientId(it)
                showIdDialog = false
            },
            onRemove = {
                downloadsViewModel.setClientId("")
                showIdDialog = false
            },
            onOpenPortal = { openUrl(Jamendo.DEVELOPER_PORTAL) },
            onDismiss = { showIdDialog = false }
        )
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

/** A Jamendo result: cover, title, artist · length · licence, and download / open. */
@Composable
private fun JamendoRow(track: JamendoTrack, downloading: Boolean, onDownload: () -> Unit, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(YtmSurfaceVariant)
        ) {
            if (track.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = track.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(track.title, color = YtmPrimaryText, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = listOf(track.artist, formatDuration(track.durationSec * 1000L), track.licenseName).filter { it.isNotBlank() }.joinToString(" · "),
                color = YtmSecondaryText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (track.downloadAllowed) {
            TextButton(onClick = onDownload, enabled = !downloading) { Text(if (downloading) "…" else "Download", color = YtmAccentText) }
        } else if (track.pageUrl.isNotBlank()) {
            TextButton(onClick = onOpen) { Text("Open", color = YtmSecondaryText) }
        }
    }
}

@Composable
private fun ClientIdDialog(current: String, onSave: (String) -> Unit, onRemove: () -> Unit, onOpenPortal: () -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Jamendo Client ID") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "From devportal.jamendo.com → your application “Music” → Client ID (a short code like b6747d04). It is kept on this phone only.",
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Client ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = onOpenPortal) { Text("Open devportal.jamendo.com", color = YtmAccentText) }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text.trim()) }, enabled = text.isNotBlank()) { Text("Save") } },
        dismissButton = {
            Row {
                if (current.isNotBlank()) TextButton(onClick = onRemove) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
        containerColor = YtmSurfaceElevated
    )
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

/** "d25f…87" — enough to recognise the key, not enough to copy it from a screenshot. */
private fun masked(id: String): String = when {
    id.length <= 4 -> "••••"
    id.length <= 8 -> id.take(2) + "…" + id.takeLast(2)
    else -> id.take(4) + "…" + id.takeLast(2)
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}
