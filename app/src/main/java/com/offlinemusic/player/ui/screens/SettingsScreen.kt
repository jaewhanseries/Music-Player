package com.offlinemusic.player.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.M3U
import com.offlinemusic.player.data.model.PlaylistBackup
import com.offlinemusic.player.data.model.ThemeMode
import com.offlinemusic.player.playback.BackgroundStatus
import com.offlinemusic.player.ui.components.BackgroundPlaybackCard
import com.offlinemusic.player.ui.pluralSongs
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSuccess
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import com.offlinemusic.player.ui.viewmodels.LyricsBatchState

/**
 * Settings page (Home ⋮ → Settings): appearance, playback, lyrics and library switches, all
 * of which act immediately — there is no "save". The same switches stay in the Home ⋮ menu
 * for one-tap access.
 */
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    soundBoostEnabled: Boolean,
    soundBoostSupported: Boolean,
    onToggleSoundBoost: () -> Unit,
    backgroundStatus: BackgroundStatus?,
    backgroundHint: String?,
    onFixNotifications: () -> Unit,
    onFixBattery: () -> Unit,
    lyricsAutoFetch: Boolean,
    lyricsWifiOnly: Boolean,
    lyricsBatch: LyricsBatchState?,
    onToggleLyricsAutoFetch: () -> Unit,
    onToggleLyricsWifiOnly: () -> Unit,
    onStartLyricsBatch: () -> Unit,
    onCancelLyricsBatch: () -> Unit,
    songCount: Int,
    isScanning: Boolean,
    onRescan: () -> Unit,
    sleepTimerLabel: String?,
    onSleepTimerClick: () -> Unit,
    speedLabel: String,
    onSpeedClick: () -> Unit,
    crossfadeLabel: String,
    onCrossfadeClick: () -> Unit,
    hideShortClips: Boolean,
    shortClipCount: Int,
    onToggleHideShortClips: () -> Unit,
    playedCount: Int,
    onClearPlayHistory: () -> Unit,
    equalizerLabel: String,
    equalizerEnabled: Boolean,
    onOpenEqualizer: () -> Unit,
    playlistCount: Int,
    duplicateSummary: String,
    onOpenDuplicates: () -> Unit,
    onOpenFreeMusic: () -> Unit = {},
    // Update notice: asks GitHub for the latest release when the app opens.
    checkForUpdates: Boolean = true,
    onToggleCheckForUpdates: () -> Unit = {},
    onExportPlaylists: (Uri) -> Unit,
    onImportPlaylists: (Uri) -> Unit,
    onExportM3u: (Uri) -> Unit,
    onImportM3u: (Uri) -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    /** Privacy & about → forget the Search tab's recent queries (local only). */
    onClearRecentSearches: () -> Unit,
    /** Privacy & about → forget every cached lyric lookup. */
    onClearLyricsCache: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    // Recents live in private prefs; Settings is re-entered fresh, so one read is enough.
    val recentSearchCount = remember { SearchHistory.load(context).size }
    // System pickers: where to save the export / which file to import.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportPlaylists(uri) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportPlaylists(uri) }
    // .m3u: the playlist format other music apps read and write.
    val exportM3uLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri -> if (uri != null) onExportM3u(uri) }
    val importM3uLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportM3u(uri) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item { DetailTopBar(label = "Settings", onBack = onBack) }

        // ---- Appearance -------------------------------------------------------
        item { SectionLabel("Appearance") }
        item {
            Column {
                ThemeMode.entries.forEach { mode ->
                    RadioRow(
                        title = mode.label,
                        subtitle = when (mode) {
                            ThemeMode.SYSTEM -> "Dark or light, like the phone"
                            ThemeMode.DARK -> "Always dark"
                            ThemeMode.LIGHT -> "Always light"
                        },
                        selected = themeMode == mode,
                        onClick = { onThemeMode(mode) }
                    )
                }
            }
        }

        // ---- Playback ---------------------------------------------------------
        item { SectionLabel("Playback") }
        item {
            SwitchRow(
                title = "Sound boost (2×)",
                subtitle = if (soundBoostSupported) "Louder through a +6 dB software volume boost" else "Not supported on this phone",
                checked = soundBoostEnabled && soundBoostSupported,
                enabled = soundBoostSupported,
                onCheckedChange = onToggleSoundBoost
            )
        }
        item {
            ActionRow(
                title = "Equalizer",
                subtitle = if (equalizerEnabled) "$equalizerLabel · on" else equalizerLabel,
                enabled = true,
                onClick = onOpenEqualizer
            )
        }
        item {
            ActionRow(
                title = "Sleep timer",
                subtitle = sleepTimerLabel ?: "Off — pause after this song or in 5 to 90 minutes",
                enabled = true,
                onClick = onSleepTimerClick
            )
        }
        item {
            ActionRow(
                title = "Playback speed",
                subtitle = if (speedLabel == "Normal") "Normal — pitch stays the same at any speed" else "$speedLabel — pitch stays the same",
                enabled = true,
                onClick = onSpeedClick
            )
        }
        item {
            ActionRow(
                title = "Crossfade",
                subtitle = if (crossfadeLabel == "Off") "Off — each song starts when the previous one ends" else "$crossfadeLabel — songs blend into each other",
                enabled = true,
                onClick = onCrossfadeClick
            )
        }
        item {
            val status = backgroundStatus
            if (status == null || status.allGood) {
                InfoRow(
                    title = "Keep music playing in the background",
                    subtitle = "Notifications and battery settings are fine — music keeps playing when you leave the app."
                )
            } else {
                // Same card as on Home, minus "Not now": Settings is where it gets fixed.
                BackgroundPlaybackCard(
                    status = status,
                    hint = backgroundHint,
                    onFixNotifications = onFixNotifications,
                    onFixBattery = onFixBattery
                )
            }
        }

        // ---- Lyrics -----------------------------------------------------------
        item { SectionLabel("Lyrics") }
        item {
            SwitchRow(
                title = "Find lyrics when a song plays",
                subtitle = "Looked up online once per song, then kept on this phone",
                checked = lyricsAutoFetch,
                onCheckedChange = onToggleLyricsAutoFetch
            )
        }
        item {
            SwitchRow(
                title = "Lyrics over mobile data",
                subtitle = if (lyricsWifiOnly) "Off — only on Wi‑Fi" else "On — may use mobile data",
                checked = !lyricsWifiOnly,
                onCheckedChange = onToggleLyricsWifiOnly
            )
        }
        item {
            val batch = lyricsBatch
            if (batch == null) {
                ActionRow(
                    title = "Get lyrics for all songs",
                    subtitle = "Looks up every song once (needs internet); found lyrics stay in the app",
                    enabled = songCount > 0,
                    onClick = onStartLyricsBatch
                )
            } else {
                BatchProgress(batch = batch, onCancel = onCancelLyricsBatch)
            }
        }

        // ---- Library ----------------------------------------------------------
        item { SectionLabel("Library") }
        item {
            SwitchRow(
                title = "Hide short clips",
                subtitle = when {
                    hideShortClips && shortClipCount > 0 -> "$shortClipCount ${if (shortClipCount == 1) "song" else "songs"} under 60 s hidden"
                    shortClipCount > 0 -> "$shortClipCount ${if (shortClipCount == 1) "song" else "songs"} under 60 s in your library (ringtones, notifications, voice clips)"
                    else -> "Songs under 60 seconds (ringtones, notifications, voice clips)"
                },
                checked = hideShortClips,
                onCheckedChange = onToggleHideShortClips
            )
        }
        item {
            ActionRow(
                title = "Find duplicates",
                subtitle = duplicateSummary,
                enabled = true,
                onClick = onOpenDuplicates
            )
        }
        item {
            ActionRow(
                title = "Free music & downloads",
                subtitle = "Search Jamendo (free, Creative Commons) or download from a link",
                enabled = true,
                onClick = onOpenFreeMusic
            )
        }
        item {
            ActionRow(
                title = "Export playlists",
                subtitle = if (playlistCount == 0) "No playlists yet" else "$playlistCount ${if (playlistCount == 1) "playlist" else "playlists"} → a .json file (keep it somewhere safe)",
                enabled = playlistCount > 0,
                onClick = { exportLauncher.launch(PlaylistBackup.fileName()) }
            )
        }
        item {
            ActionRow(
                title = "Import playlists",
                subtitle = "From a Music export (.json) — songs are matched to the files on this phone",
                enabled = true,
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }
            )
        }
        item {
            ActionRow(
                title = "Export as .m3u",
                subtitle = if (playlistCount == 0) "No playlists yet" else "For other music apps — every playlist in one .m3u8 file",
                enabled = playlistCount > 0,
                onClick = { exportM3uLauncher.launch(M3U.fileName()) }
            )
        }
        item {
            ActionRow(
                title = "Import .m3u",
                subtitle = "Playlists from other music apps (.m3u / .m3u8) — songs matched by file name, path and tags",
                enabled = true,
                onClick = { importM3uLauncher.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/x-mpegurl", "application/vnd.apple.mpegurl", "text/plain", "application/octet-stream", "*/*")) }
            )
        }
        item {
            ActionRow(
                title = "Clear play history",
                subtitle = if (playedCount == 0) "Nothing played yet — Recently played and Most played on Home fill up as you listen"
                else "$playedCount ${if (playedCount == 1) "song" else "songs"} played so far — clears Recently played and Most played on Home",
                enabled = playedCount > 0,
                onClick = onClearPlayHistory
            )
        }
        item {
            ActionRow(
                title = "Rescan library",
                subtitle = if (isScanning) "Scanning…" else "${pluralSongs(songCount)} on this phone",
                enabled = !isScanning,
                onClick = onRescan,
                trailing = {
                    if (isScanning) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = YtmTertiaryText)
                    }
                }
            )
        }

        // ---- Privacy & about ---------------------------------------------------
        item { SectionLabel("Privacy & about") }
        item {
            SwitchRow(
                title = "Check for updates",
                subtitle = "When Music opens, asks GitHub which version is the latest release",
                checked = checkForUpdates,
                onCheckedChange = onToggleCheckForUpdates
            )
        }
        item {
            ActionRow(
                title = "Privacy policy",
                subtitle = "What Music reads on your phone and what leaves it (lyrics, downloads, the update check)",
                enabled = true,
                onClick = onOpenPrivacy
            )
        }
        item {
            ActionRow(
                title = "Terms of use",
                subtitle = "Plain-language terms: as-is, your own files, lyrics from LRCLIB",
                enabled = true,
                onClick = onOpenTerms
            )
        }
        // ---- Your data on this phone (the "delete on request" controls) --------
        item {
            ActionRow(
                title = "Clear recent searches",
                subtitle = if (recentSearchCount == 0) {
                    "No recent searches saved on this phone"
                } else {
                    "$recentSearchCount ${if (recentSearchCount == 1) "term" else "terms"} saved — the chips under Search"
                },
                enabled = recentSearchCount > 0,
                onClick = onClearRecentSearches
            )
        }
        item {
            ActionRow(
                title = "Clear lyrics cache",
                subtitle = "Forgets lyrics saved on this phone — they're looked up again when a song plays",
                enabled = true,
                onClick = onClearLyricsCache
            )
        }
        item {
            InfoRow(
                title = "What Music can access",
                subtitle = "Music & audio permission: the songs on this phone. Notifications: playback controls. " +
                    "Internet: to look up lyrics on lrclib.net, for Free music and downloads, and one small request to GitHub " +
                    "for the update check — each only when you use it. No account, no ads, no analytics, no tracking — " +
                    "and no SDKs beyond AndroidX, Media3, Room and Coil."
            )
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
                HorizontalDivider()
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Music ${appVersion(context)}",
                    color = YtmTertiaryText,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Your songs never leave the phone. Lyrics are looked up online once and kept in the app.",
                    color = YtmTertiaryText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

// =====================================================================================
//  Rows
// =====================================================================================

/** Title + optional subtitle on the left, a switch on the right; the whole row toggles. */
@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: () -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = { onCheckedChange() })
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TitleColumn(title = title, subtitle = subtitle, enabled = enabled)
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** One option of a group (the theme); a radio button on the right mirrors the selection. */
@Composable
private fun RadioRow(title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TitleColumn(title = title, subtitle = subtitle, enabled = true)
        RadioButton(selected = selected, onClick = null)
    }
}

/** A tappable setting (opens something or runs an action) with a chevron or a custom trailing slot. */
@Composable
private fun ActionRow(
    title: String,
    subtitle: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TitleColumn(title = title, subtitle = subtitle, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        if (trailing != null) {
            trailing()
        } else {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = YtmTertiaryText
            )
        }
    }
}

/** Read-only status line with a green check. */
@Composable
private fun InfoRow(title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TitleColumn(title = title, subtitle = subtitle, enabled = true)
        Spacer(Modifier.width(12.dp))
        Icon(Icons.Filled.Check, contentDescription = null, tint = YtmSuccess)
    }
}

/** Whole-library lyrics lookup progress, with a cancel button. */
@Composable
private fun BatchProgress(batch: LyricsBatchState, onCancel: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Finding lyrics… ${batch.done} of ${pluralSongs(batch.total)} · ${batch.found} found",
            color = YtmPrimaryText,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { if (batch.total == 0) 0f else batch.done.toFloat() / batch.total },
            modifier = Modifier.fillMaxWidth(),
            color = YtmAccentText,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        TextButton(onClick = onCancel) { Text("Cancel", color = YtmPrimaryText) }
    }
}

/** The text half of a row; a [RowScope] extension so it can take the remaining width. */
@Composable
private fun RowScope.TitleColumn(title: String, subtitle: String?, enabled: Boolean) {
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = title,
            color = if (enabled) YtmPrimaryText else YtmTertiaryText,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = YtmSecondaryText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
