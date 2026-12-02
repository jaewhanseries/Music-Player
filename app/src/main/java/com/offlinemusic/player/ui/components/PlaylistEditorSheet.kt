package com.offlinemusic.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.pluralSongs
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmBackground
import com.offlinemusic.player.ui.theme.YtmDivider
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurface
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant
import com.offlinemusic.player.ui.theme.YtmTertiaryText

/** What the [PlaylistEditorSheet] should do when the user confirms. */
sealed interface PlaylistEditorTarget {
    /** Create a brand-new playlist, optionally with these tracks pre-selected. */
    data class Create(val preselectedTrackIds: Set<Long> = emptySet()) : PlaylistEditorTarget

    /** Add songs to an existing playlist. */
    data class AddSongs(val playlistId: Long, val playlistName: String) : PlaylistEditorTarget
}

/**
 * Song picker shared by "New playlist" and "Add songs".
 *
 * - **Select all / Deselect all** (tri-state) applies to the visible, selectable rows — so it
 *   respects the current search and the filter below.
 * - **Hide songs already in playlists** removes every track that belongs to any *other*
 *   playlist from the list and from the selection, which is the quickest way to organise the
 *   songs that are not in any playlist yet.
 * - Songs that already belong to other playlists carry a small accent badge with the
 *   playlist count, so membership is visible before adding. Songs already in the target
 *   playlist (add mode) are shown ticked and disabled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistEditorSheet(
    target: PlaylistEditorTarget,
    tracks: List<Track>,
    tracksInTarget: Set<Long>,
    playlistCountByTrack: Map<Long, Int>,
    existingPlaylistNames: List<String>,
    onCreatePlaylist: (name: String, trackIds: List<Long>) -> Unit,
    onAddSongs: (playlistId: Long, trackIds: List<Long>) -> Unit,
    onDismiss: () -> Unit
) {
    val isCreate = target is PlaylistEditorTarget.Create
    // Reject names that already exist (case-insensitive) — including the built-in "Favorites".
    val trimmedName = name.trim()
    val nameTaken = isCreate && trimmedName.isNotEmpty() &&
        existingPlaylistNames.any { it.equals(trimmedName, ignoreCase = true) }
    val targetPlaylistId = (target as? PlaylistEditorTarget.AddSongs)?.playlistId
    val targetPlaylistName = (target as? PlaylistEditorTarget.AddSongs)?.playlistName.orEmpty()
    val focusManager = LocalFocusManager.current

    var name by remember(target) {
        mutableStateOf(if (isCreate) suggestPlaylistName(existingPlaylistNames) else targetPlaylistName)
    }
    var query by remember(target) { mutableStateOf("") }
    var hideInOtherPlaylists by remember(target) { mutableStateOf(false) }
    var selected by remember(target) {
        mutableStateOf((target as? PlaylistEditorTarget.Create)?.preselectedTrackIds ?: emptySet())
    }

    // Track ids that belong to at least one playlist other than the one being edited.
    val idsInOtherPlaylists: Set<Long> = remember(playlistCountByTrack, tracksInTarget) {
        playlistCountByTrack
            .filter { (trackId, count) -> count - (if (trackId in tracksInTarget) 1 else 0) > 0 }
            .keys
    }

    val q = query.trim()
    val visibleTracks = remember(tracks, q, hideInOtherPlaylists, idsInOtherPlaylists) {
        tracks.filter { track ->
            (!hideInOtherPlaylists || track.id !in idsInOtherPlaylists) &&
                (q.isEmpty() ||
                    track.title.contains(q, ignoreCase = true) ||
                    track.artist.contains(q, ignoreCase = true) ||
                    track.album.contains(q, ignoreCase = true))
        }
    }
    val selectableIds = remember(visibleTracks, tracksInTarget) {
        visibleTracks.map { it.id }.filterNot { it in tracksInTarget }.toSet()
    }
    val selectedInList = selected.count { it in selectableIds }
    val allSelected = selectableIds.isNotEmpty() && selected.containsAll(selectableIds)
    val toggleState = when {
        allSelected -> ToggleableState.On
        selectedInList > 0 -> ToggleableState.Indeterminate
        else -> ToggleableState.Off
    }

    fun toggleSelectAll() {
        selected = if (allSelected) selected - selectableIds else selected + selectableIds
    }

    fun setHideInOtherPlaylists(hide: Boolean) {
        hideInOtherPlaylists = hide
        // Un-check everything that the filter is about to hide.
        if (hide) selected = selected - idsInOtherPlaylists
    }

    val orderedSelectedIds: () -> List<Long> = { tracks.filter { it.id in selected }.map { it.id } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = YtmSurface
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val listMaxHeight = maxHeight * 0.5f
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        text = if (isCreate) "New playlist" else "Add to $targetPlaylistName",
                        color = YtmPrimaryText,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(12.dp))

                    if (isCreate) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { if (it.length <= 60) name = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Playlist name") },
                            singleLine = true,
                            isError = nameTaken,
                            supportingText = if (nameTaken) {
                                { Text("A playlist with this name already exists") }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            trailingIcon = {
                                if (name.isNotEmpty()) {
                                    IconButton(onClick = { name = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear name")
                                    }
                                }
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search songs") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true
                    )
                    Spacer(Modifier.height(12.dp))

                    TogglePill(
                        selected = hideInOtherPlaylists,
                        onClick = { setHideInOtherPlaylists(!hideInOtherPlaylists) },
                        icon = YtmIcons.PlaylistAdd,
                        label = "Hide songs already in playlists"
                    )
                    Spacer(Modifier.height(12.dp))

                    // Select all / deselect all — whole row is the touch target (48 dp+).
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = selectableIds.isNotEmpty()) { toggleSelectAll() }
                            .heightIn(min = 52.dp)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TriStateCheckbox(
                            state = toggleState,
                            onClick = if (selectableIds.isEmpty()) null else ({ toggleSelectAll() }),
                            colors = CheckboxDefaults.colors(checkedColor = YtmAccent)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (allSelected) "Deselect all" else "Select all",
                                color = if (selectableIds.isEmpty()) YtmTertiaryText else YtmPrimaryText,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "$selectedInList selected · ${visibleTracks.size} shown" +
                                    if (hideInOtherPlaylists) " · filtered" else "",
                                color = YtmSecondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    HorizontalDivider(color = YtmDivider)
                }

                Spacer(Modifier.height(4.dp))

                if (visibleTracks.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (hideInOtherPlaylists && q.isEmpty()) YtmIcons.PlaylistPlay else YtmIcons.MusicOff,
                            contentDescription = null,
                            tint = YtmTertiaryText,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = when {
                                q.isNotEmpty() -> "No songs match \"$q\""
                                hideInOtherPlaylists -> "Every song is already in a playlist"
                                else -> "No music found"
                            },
                            color = YtmPrimaryText,
                            textAlign = TextAlign.Center
                        )
                        if (hideInOtherPlaylists && q.isEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Turn the filter off to see all songs.",
                                color = YtmSecondaryText,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = listMaxHeight)
                    ) {
                        items(visibleTracks, key = { it.id }) { track ->
                            val inTarget = track.id in tracksInTarget
                            val otherCount = (playlistCountByTrack[track.id] ?: 0) - (if (inTarget) 1 else 0)
                            SongPickerRow(
                                track = track,
                                checked = track.id in selected,
                                enabled = !inTarget,
                                alreadyAdded = inTarget,
                                otherPlaylistCount = otherCount,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + track.id else selected - track.id
                                }
                            )
                        }
                    }
                }

                Surface(color = YtmSurface) {
                    Button(
                        onClick = {
                            val ids = orderedSelectedIds()
                            if (isCreate) {
                                onCreatePlaylist(name.trim(), ids)
                            } else {
                                targetPlaylistId?.let { onAddSongs(it, ids) }
                            }
                        },
                        enabled = if (isCreate) (trimmedName.isNotEmpty() && !nameTaken) else selected.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = YtmPrimaryText,
                            contentColor = Color.Black,
                            disabledContainerColor = YtmSurfaceVariant,
                            disabledContentColor = YtmTertiaryText
                        )
                    ) {
                        Text(
                            text = when {
                                isCreate && selected.isEmpty() -> "Create playlist"
                                isCreate -> "Create playlist · ${pluralSongs(selected.size)}"
                                else -> "Add ${pluralSongs(selected.size)}"
                            }
                        )
                    }
                }
            }
        }
    }
}

/** One row of the picker: checkbox, artwork, title/artist (+ playlist badge), duration. */
@Composable
private fun SongPickerRow(
    track: Track,
    checked: Boolean,
    enabled: Boolean,
    alreadyAdded: Boolean,
    otherPlaylistCount: Int,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.6f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .heightIn(min = 60.dp)
            .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = if (enabled) ({ onCheckedChange(it) }) else null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = YtmAccent)
        )
        Spacer(Modifier.width(4.dp))
        TrackArtwork(track = track, modifier = Modifier.size(44.dp), cornerRadius = 6.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = YtmPrimaryText,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.artist,
                    color = YtmSecondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (otherPlaylistCount > 0) {
                    Spacer(Modifier.width(8.dp))
                    PlaylistCountBadge(count = otherPlaylistCount)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (alreadyAdded) "Added" else track.durationLabel,
            color = if (alreadyAdded) YtmAccent else YtmTertiaryText,
            style = MaterialTheme.typography.labelMedium
        )
    }
}

/** Chip-like toggle that does not depend on Material chip colour APIs. */
@Composable
private fun TogglePill(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) YtmPrimaryText else YtmSurfaceVariant)
            .clickable(onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) YtmBackground else YtmSecondaryText,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = if (selected) YtmBackground else YtmPrimaryText,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/** "My Playlist", "My Playlist 2", … — first name not taken yet. */
private fun suggestPlaylistName(existing: List<String>): String {
    val taken = existing.map { it.trim().lowercase() }.toSet()
    var n = 1
    while (true) {
        val candidate = if (n == 1) "My Playlist" else "My Playlist $n"
        if (candidate.lowercase() !in taken) return candidate
        n++
    }
}
