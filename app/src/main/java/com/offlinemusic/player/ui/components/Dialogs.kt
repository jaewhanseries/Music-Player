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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.offlinemusic.player.ringtone.RingtoneSetter
import androidx.annotation.RawRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.formatDuration
import com.offlinemusic.player.data.model.hasEmbeddedPicture
import com.offlinemusic.player.data.model.formatSize
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmError
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceElevated
import com.offlinemusic.player.ui.theme.YtmTertiaryText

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
/**
 * Song details. [onEdit] (when given) turns the dialog into an editor for the names — the
 * corrections live in the app, the audio file is never modified (see [EditSongInfoDialog]).
 */
@Composable
fun SongInfoDialog(
    track: Track,
    overridden: Boolean = false,
    onEdit: (() -> Unit)? = null,
    onReset: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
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
                InfoLine("File", track.dataPath.substringAfterLast('/').ifBlank { "—" })
                InfoLine("Track ID", track.id.toString())
                if (overridden) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Names edited in Music — the file's own tags are unchanged.",
                        color = YtmTertiaryText,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        },
        confirmButton = {
            if (onEdit != null) {
                Row {
                    if (overridden && onReset != null) {
                        TextButton(onClick = onReset) { Text("Use file's tags", color = YtmSecondaryText) }
                    }
                    TextButton(onClick = onEdit) { Text("Edit") }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        containerColor = YtmSurfaceElevated
    )
}

/** Correct title / artist / album as shown in Music (and used for lyrics lookups); blank = keep the file's tag. */
@Composable
fun EditSongInfoDialog(
    track: Track,
    initialTitle: String,
    initialArtist: String,
    initialAlbum: String,
    /** MP3 on Android 10+: offers to write the names into the file's own tags as well. */
    canWriteFile: Boolean = false,
    onSave: (title: String, artist: String, album: String, writeFile: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(track.id) { mutableStateOf(initialTitle) }
    var artist by remember(track.id) { mutableStateOf(initialArtist) }
    var album by remember(track.id) { mutableStateOf(initialAlbum) }
    var writeFile by remember(track.id) { mutableStateOf(canWriteFile) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit song info") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (writeFile) {
                        "Shown in Music and written into the MP3's own tags, so other apps see it too. Android asks you to allow the change to the file."
                    } else {
                        "Shown in Music and used to find lyrics. The audio file itself is not changed."
                    },
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Artist") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = album, onValueChange = { album = it }, label = { Text("Album") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(
                    text = "Leave a field empty to use the file's own tag for it.",
                    color = YtmTertiaryText,
                    style = MaterialTheme.typography.labelMedium
                )
                if (canWriteFile) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = writeFile, role = Role.Switch, onValueChange = { writeFile = it })
                            .heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Also update the file's tags",
                            color = YtmPrimaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = writeFile, onCheckedChange = null)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, artist, album, writeFile && canWriteFile) },
                enabled = title.isNotBlank() || artist.isNotBlank() || album.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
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
            color = YtmAccentText,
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

// =====================================================================================
//  Legal texts (privacy policy / terms), rendered from the Markdown bundled in res/raw
// =====================================================================================

/** A paragraph of a legal text after [legalBlocks]: a heading or a body line. */
internal sealed interface LegalBlock {
    data class Heading(val text: String, val level: Int) : LegalBlock
    data class Body(val text: String) : LegalBlock
}

/**
 * Splits the small Markdown subset the legal texts use into blocks: `#` / `##` headings,
 * `- ` bullets (rendered with a "•"), numbered lines kept as written, `---` ignored
 * (drawn as a divider instead). `**bold**` markers stay in the text for [boldSpans].
 */
internal fun legalBlocks(markdown: String): List<LegalBlock> =
    markdown.lineSequence()
        .map { it.trimEnd() }
        .filter { it.isNotBlank() && it != "---" }
        .map { line ->
            when {
                line.startsWith("## ") -> LegalBlock.Heading(line.removePrefix("## ").trim(), 2)
                line.startsWith("# ") -> LegalBlock.Heading(line.removePrefix("# ").trim(), 1)
                line.startsWith("- ") -> LegalBlock.Body("• " + line.removePrefix("- ").trim())
                else -> LegalBlock.Body(line.trim())
            }
        }
        .toList()

/** `**bold**` segments of [text] become bold spans; the markers themselves are not shown. */
internal fun boldSpans(text: String): androidx.compose.ui.text.AnnotatedString = buildAnnotatedString {
    var rest = text
    while (true) {
        val start = rest.indexOf("**")
        if (start < 0) {
            append(rest)
            break
        }
        val end = rest.indexOf("**", start + 2)
        if (end < 0) {
            append(rest)
            break
        }
        append(rest.substring(0, start))
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(rest.substring(start + 2, end)) }
        rest = rest.substring(end + 2)
    }
}

/** Scrollable privacy policy / terms, read from a Markdown file in `res/raw` (works offline). */
@Composable
fun LegalDialog(title: String, @RawRes markdownRes: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val blocks = remember(markdownRes) {
        runCatching {
            context.resources.openRawResource(markdownRes).bufferedReader().use { it.readText() }
        }.getOrDefault("").let { legalBlocks(it) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                blocks.forEachIndexed { index, block ->
                    when (block) {
                        is LegalBlock.Heading -> {
                            if (index > 0) HorizontalDivider()
                            Text(
                                text = boldSpans(block.text),
                                color = YtmPrimaryText,
                                style = if (block.level == 1) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall
                            )
                        }
                        is LegalBlock.Body -> Text(text = boldSpans(block.text), color = YtmSecondaryText, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        containerColor = YtmSurfaceElevated
    )
}

// =====================================================================================
//  Pick-one dialog (theme-like radio rows): playback speed, crossfade length
// =====================================================================================

/** One entry of a [ChoiceDialog]. */
data class ChoiceOption<T>(val value: T, val label: String, val subtitle: String? = null)

/** A short list of radio rows in a dialog; a choice applies at once, Close just dismisses. */
@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<ChoiceOption<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    footer: String? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = option.value == selected, role = Role.RadioButton) { onSelect(option.value) }
                            .heightIn(min = 48.dp)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(option.label, color = YtmPrimaryText, style = MaterialTheme.typography.bodyLarge)
                            option.subtitle?.let { Text(it, color = YtmSecondaryText, style = MaterialTheme.typography.labelMedium) }
                        }
                        RadioButton(selected = option.value == selected, onClick = null)
                    }
                }
                footer?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = YtmTertiaryText, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        containerColor = YtmSurfaceElevated
    )
}

// =====================================================================================
//  Use as ringtone / alarm / notification (song ⋮ menu)
// =====================================================================================

/** Where the ringtone flow is; each step's work runs in a LaunchedEffect so the system dialogs' callbacks only move it on. */
private sealed interface RingtoneStep {
    data object Choice : RingtoneStep
    data object AskWriteConsent : RingtoneStep
    data object Flag : RingtoneStep
    data object AskSettingsPermission : RingtoneStep
    data object SetDefault : RingtoneStep
    data object OpenPicker : RingtoneStep
    data class Done(val message: String) : RingtoneStep
}

/**
 * Pick the kind of sound, then "Set": Android's own dialogs do the asking (file write
 * consent on Android 11+, "Modify system settings" once, or the system sound picker). The
 * result is reported in the dialog itself.
 */
@Composable
fun RingtoneDialog(track: Track, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(RingtoneSetter.Kind.RINGTONE) }
    var step by remember { mutableStateOf<RingtoneStep>(RingtoneStep.Choice) }
    var flagged by remember { mutableStateOf(false) }
    val kindLabel = kind.label.lowercase()

    val writeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        step = if (result.resultCode == Activity.RESULT_OK) RingtoneStep.Flag else RingtoneStep.Done("Cancelled — nothing was changed")
    }
    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        step = if (RingtoneSetter.canSetDefault(context)) RingtoneStep.SetDefault else RingtoneStep.OpenPicker
    }
    val pickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        step = if (RingtoneSetter.pickerConfirmed(result.resultCode, result.data)) {
            RingtoneStep.Done("“${track.title}” is your $kindLabel")
        } else {
            RingtoneStep.Done("Cancelled — nothing was changed")
        }
    }

    LaunchedEffect(step) {
        when (step) {
            RingtoneStep.AskWriteConsent -> {
                val sender = RingtoneSetter.writeRequest(context, track.uri)
                if (sender != null) {
                    runCatching { writeLauncher.launch(IntentSenderRequest.Builder(sender).build()) }
                        .onFailure { step = RingtoneStep.Flag }
                } else {
                    step = RingtoneStep.Flag
                }
            }
            RingtoneStep.Flag -> {
                flagged = RingtoneSetter.flag(context, track.uri, kind)
                step = if (RingtoneSetter.canSetDefault(context)) RingtoneStep.SetDefault else RingtoneStep.AskSettingsPermission
            }
            RingtoneStep.AskSettingsPermission -> {
                runCatching { settingsLauncher.launch(RingtoneSetter.writeSettingsIntent(context)) }
                    .onFailure { step = RingtoneStep.OpenPicker }
            }
            RingtoneStep.SetDefault -> {
                step = if (RingtoneSetter.setDefault(context, kind, track.uri)) {
                    RingtoneStep.Done("“${track.title}” is your $kindLabel")
                } else {
                    RingtoneStep.OpenPicker
                }
            }
            RingtoneStep.OpenPicker -> {
                val picker = RingtoneSetter.pickerIntent(context, kind, track.uri)
                if (picker != null && (flagged || !RingtoneSetter.needsWriteRequest())) {
                    runCatching { pickerLauncher.launch(picker) }
                        .onFailure { step = RingtoneStep.Done(pickerFallbackText(kindLabel)) }
                } else {
                    step = RingtoneStep.Done(pickerFallbackText(kindLabel))
                }
            }
            is RingtoneStep.Done -> Unit
            RingtoneStep.Choice -> Unit
        }
    }

    val message = (step as? RingtoneStep.Done)?.message
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (message != null) "Use as…" else "Use “${track.title}” as…") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (message == null) {
                    RingtoneSetter.Kind.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(selected = option == kind, role = Role.RadioButton) { kind = option }
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(option.label, color = YtmPrimaryText, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            RadioButton(selected = option == kind, onClick = null)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Android asks you to confirm. The song file itself is not changed — only its sound category.",
                        color = YtmTertiaryText,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Text(message, color = YtmSecondaryText, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            if (message == null) {
                TextButton(onClick = { step = RingtoneStep.AskWriteConsent }) { Text("Set") }
            } else {
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        },
        dismissButton = {
            if (message == null) TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        containerColor = YtmSurfaceElevated
    )
}

private fun pickerFallbackText(kindLabel: String): String =
    "Your phone would not let Music set the $kindLabel itself. Choose the song under My sounds in the phone's sound settings."
