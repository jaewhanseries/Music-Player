package com.offlinemusic.player.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val OfflineMusicShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Material roles mapped onto a [YtmPalette], so M3 components (dialogs, snacks, tabs) match. */
private fun colorSchemeFor(palette: YtmPalette, dark: Boolean): ColorScheme {
    // Text drawn on the accent / error color: white works in both themes.
    val onAccent = if (dark) palette.primaryText else Color.White
    return (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = palette.primaryText,
        onPrimary = palette.background,
        secondary = palette.secondaryText,
        onSecondary = palette.primaryText,
        tertiary = palette.accent,
        onTertiary = onAccent,
        background = palette.background,
        onBackground = palette.primaryText,
        surface = palette.surface,
        onSurface = palette.primaryText,
        surfaceVariant = palette.surfaceVariant,
        onSurfaceVariant = palette.secondaryText,
        surfaceContainerLowest = palette.background,
        surfaceContainerLow = palette.surface,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.surfaceVariant,
        surfaceContainerHighest = palette.surfaceElevated,
        outline = palette.divider,
        outlineVariant = palette.divider,
        error = palette.error,
        onError = onAccent
    )
}

/**
 * App theme. [darkTheme] is decided by the caller from the user's setting (see
 * [ThemeSettings]) — defaults to the system setting. Also keeps the window itself in step:
 * launch background and status-bar icon colour follow the theme, not the system.
 */
@Composable
fun OfflineMusicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    mode: com.offlinemusic.player.data.model.ThemeMode = if (darkTheme) com.offlinemusic.player.data.model.ThemeMode.DARK else com.offlinemusic.player.data.model.ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(mode, darkTheme)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(palette.background.toArgb()))
            // Light status-bar icons on the dark theme, dark icons on the light one.
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }
    CompositionLocalProvider(LocalYtmPalette provides palette) {
        MaterialTheme(
            colorScheme = colorSchemeFor(palette, darkTheme),
            typography = OfflineMusicTypography,
            shapes = OfflineMusicShapes,
            content = content
        )
    }
}
