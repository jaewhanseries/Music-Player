package com.offlinemusic.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = YtmAccentWhite,
    onPrimary = YtmBackground,
    secondary = YtmSecondaryText,
    onSecondary = YtmPrimaryText,
    tertiary = YtmAccent,
    background = YtmBackground,
    onBackground = YtmPrimaryText,
    surface = YtmSurface,
    onSurface = YtmPrimaryText,
    surfaceVariant = YtmSurfaceVariant,
    onSurfaceVariant = YtmSecondaryText,
    error = YtmError,
    onError = YtmPrimaryText
)

@Composable
fun OfflineMusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = OfflineMusicTypography,
        content = content
    )
}
