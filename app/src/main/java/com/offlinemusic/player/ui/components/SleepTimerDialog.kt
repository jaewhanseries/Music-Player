package com.offlinemusic.player.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.playback.SleepTimer
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceElevated
import com.offlinemusic.player.ui.theme.YtmTertiaryText

/** What the user picked in the sleep-timer dialog. */
sealed interface SleepTimerChoice {
    data object AfterCurrentTrack : SleepTimerChoice
    data class Minutes(val minutes: Int) : SleepTimerChoice
}

/**
 * "Sleep timer": pause after the current song or after 5–90 minutes. Shows what is running
 * (with the time left) and offers "Turn off". One choice starts the timer and closes.
 */
@Composable
fun SleepTimerDialog(
    afterCurrentTrack: Boolean,
    remainingMs: Long?,
    chosenMinutes: Int?,
    onSelect: (SleepTimerChoice) -> Unit,
    onTurnOff: () -> Unit,
    onDismiss: () -> Unit
) {
    val active = afterCurrentTrack || remainingMs != null
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(YtmIcons.Timer, contentDescription = null, tint = if (active) YtmAccent else YtmPrimaryText) },
        title = { Text("Sleep timer") },
        text = {
            Column {
                if (active) {
                    Text(
                        text = when {
                            afterCurrentTrack -> "Music pauses when this song ends."
                            else -> "Music pauses in ${SleepTimer.formatRemaining(remainingMs ?: 0L)}."
                        },
                        color = YtmAccentText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                TimerOption(
                    label = "End of current song",
                    subtitle = "Pauses instead of starting the next one",
                    selected = afterCurrentTrack,
                    onClick = { onSelect(SleepTimerChoice.AfterCurrentTrack) }
                )
                Spacer(Modifier.height(4.dp))
                SleepTimer.DURATIONS_MINUTES.forEach { minutes ->
                    TimerOption(
                        label = SleepTimer.minutesLabel(minutes),
                        subtitle = null,
                        selected = chosenMinutes == minutes,
                        onClick = { onSelect(SleepTimerChoice.Minutes(minutes)) }
                    )
                }
            }
        },
        confirmButton = {
            if (active) {
                TextButton(onClick = onTurnOff) { Text("Turn off", color = YtmPrimaryText) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = YtmSecondaryText) }
        },
        containerColor = YtmSurfaceElevated
    )
}

/**
 * The Now Playing line for a running timer — "Sleeps in 12:34" or "Sleeps after this song" —
 * re-evaluated every second while the clock runs; null when no timer is set.
 */
@Composable
fun rememberSleepTimerLabel(remainingMs: Long?, afterCurrentTrack: Boolean): String? {
    if (!afterCurrentTrack && remainingMs == null) return null
    return if (afterCurrentTrack) "Sleeps after this song" else "Sleeps in ${SleepTimer.formatRemaining(remainingMs ?: 0L)}"
}

@Composable
private fun TimerOption(label: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = YtmPrimaryText, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, color = YtmTertiaryText, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
