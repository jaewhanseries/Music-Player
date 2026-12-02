package com.offlinemusic.player.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColors = darkColorScheme(
    primary = YtmPrimaryText,
    onPrimary = YtmBackground,
    secondary = YtmSecondaryText,
    onSecondary = YtmPrimaryText,
    tertiary = YtmAccent,
    onTertiary = YtmPrimaryText,
    background = YtmBackground,
    onBackground = YtmPrimaryText,
    surface = YtmSurface,
    onSurface = YtmPrimaryText,
    surfaceVariant = YtmSurfaceVariant,
    onSurfaceVariant = YtmSecondaryText,
    surfaceContainerLowest = YtmBackground,
    surfaceContainerLow = YtmSurface,
    surfaceContainer = YtmSurface,
    surfaceContainerHigh = YtmSurfaceVariant,
    surfaceContainerHighest = YtmSurfaceElevated,
    outline = YtmDivider,
    outlineVariant = YtmDivider,
    error = YtmError,
    onError = YtmPrimaryText
)

private val OfflineMusicShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OfflineMusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = OfflineMusicTypography,
        shapes = OfflineMusicShapes,
        content = content
    )
}
