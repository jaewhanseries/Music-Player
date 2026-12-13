package com.offlinemusic.player.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.update.AppUpdate
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurface

/**
 * "Music 1.50.1 available" — shown on Home when GitHub has a release newer than the installed
 * one. Download opens the APK (browser download → Android's installer, in place); Later hides
 * the card until the next release.
 */
@Composable
fun UpdateCard(update: AppUpdate, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Surface(
        color = YtmSurface,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = YtmAccentText, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Music ${update.version} available",
                    color = YtmPrimaryText,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Installs over this version — your library, playlists and settings stay as they are.",
                color = YtmSecondaryText,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Later", color = YtmSecondaryText) }
                TextButton(onClick = { update.open(context) }) { Text("Download", color = YtmAccentText) }
            }
        }
    }
}

/** Opens the download in the browser; the release page is the fallback. */
private fun AppUpdate.open(context: android.content.Context) {
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(downloadUrl))
    runCatching { context.startActivity(intent) }
}
