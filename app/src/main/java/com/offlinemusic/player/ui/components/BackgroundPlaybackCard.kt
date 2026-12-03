package com.offlinemusic.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.playback.BackgroundStatus
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurface
import com.offlinemusic.player.ui.theme.YtmTertiaryText

/**
 * Home card shown only when something on this phone is likely to stop background playback:
 * notifications blocked, or the app under battery optimization. Each line has a button that
 * opens the matching system screen; [hint] carries the brand-specific extra steps. The
 * "Not now" button hides the card on Home; Settings passes no [onDismiss] because that is
 * where the fix lives.
 */
@Composable
fun BackgroundPlaybackCard(
    status: BackgroundStatus,
    hint: String?,
    onFixNotifications: () -> Unit,
    onFixBattery: () -> Unit,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        color = YtmSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = YtmAccent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Keep music playing in the background",
                    color = YtmPrimaryText,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Spacer(Modifier.height(8.dp))
            if (!status.notificationsEnabled) {
                FixRow(
                    text = "Notifications are off. Without them Android is more likely to stop the music when you leave the app.",
                    action = "Allow",
                    onClick = onFixNotifications
                )
            }
            if (!status.batteryUnrestricted) {
                FixRow(
                    text = "Battery optimization may stop Music while the screen is off.",
                    action = "Unrestrict",
                    onClick = onFixBattery
                )
            }
            if (hint != null) {
                Spacer(Modifier.height(6.dp))
                Text(hint, color = YtmTertiaryText, style = MaterialTheme.typography.bodySmall)
            }
            if (onDismiss != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Not now", color = YtmSecondaryText) }
                }
            }
        }
    }
}

@Composable
private fun FixRow(text: String, action: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = YtmSecondaryText,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Button(onClick = onClick) { Text(action) }
    }
}
