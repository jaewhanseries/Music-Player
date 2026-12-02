package com.offlinemusic.player.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.diagnostics.CrashLog
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceElevated
import com.offlinemusic.player.ui.theme.YtmTertiaryText

/**
 * Shown on the launch after a crash: what happened, with a one-tap copy so the report can be
 * pasted into a chat. The report is deleted once it is copied or dismissed.
 */
@Composable
fun LastCrashDialog() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var report by remember { mutableStateOf(CrashLog.read(context)) }
    val current = report ?: return

    AlertDialog(
        onDismissRequest = {
            CrashLog.clear(context)
            report = null
        },
        title = { Text("Music closed unexpectedly", color = YtmPrimaryText) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Last time, the app stopped because of this error. Copy it and paste it into the chat so it can be fixed.",
                    color = YtmSecondaryText
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = current,
                    color = YtmTertiaryText,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(current))
                CrashLog.clear(context)
                report = null
            }) {
                Text("Copy & close")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                CrashLog.clear(context)
                report = null
            }) {
                Text("Close")
            }
        },
        containerColor = YtmSurfaceElevated
    )
}
