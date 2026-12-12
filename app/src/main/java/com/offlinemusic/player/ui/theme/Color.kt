package com.offlinemusic.player.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Adaptive glass palette presets. Velvet Aurora and Prism Glass use dark canvases; Ceramic
 * Mist keeps the same roles on a warm near-white canvas. The active accent follows album art.
 * Screens never pick a palette themselves — they read the `Ytm*` accessors at the bottom, which follow the user's choice
 * (see [ThemeSettings] and [OfflineMusicTheme]).
 */
data class YtmPalette(
    val background: Color,      // app canvas
    val surface: Color,         // sheets, mini-player, cards
    val surfaceVariant: Color,  // chips, inputs, pressed states
    val surfaceElevated: Color, // highest elevation (menus, dialogs)
    val primaryText: Color,     // titles and primary controls
    val secondaryText: Color,   // supporting copy
    val tertiaryText: Color,    // durations and low-priority metadata
    val accent: Color,          // fallback when no album artwork is available
    val accentText: Color,      // accessible small-text fallback for light surfaces
    val divider: Color,
    val error: Color,           // destructive accents only, never large surfaces
    val success: Color
)

/** Velvet Aurora — deep ink with restrained, translucent surfaces. */
val DarkPalette = YtmPalette(
    background = Color(0xFF090A0F),
    surface = Color(0xF5171921),
    surfaceVariant = Color(0x12FFFFFF),
    surfaceElevated = Color(0xF51D2029),
    primaryText = Color(0xFFF8FAFC),
    secondaryText = Color(0xFF9AA2B4),
    tertiaryText = Color(0xFF747D91),
    accent = Color(0xFFE0A458),
    accentText = Color(0xFFF1B96F),
    divider = Color(0x24FFFFFF),
    error = Color(0xFFFF6B70),
    success = Color(0xFF4ADE80)
)

/** Ceramic Mist — warm alabaster surfaces and ink-colored type. */
val LightPalette = YtmPalette(
    background = Color(0xFFF4F2EE),
    surface = Color(0xF7FFFEFC),
    surfaceVariant = Color(0x0F18181B),
    surfaceElevated = Color(0xFFFAF8F5),
    primaryText = Color(0xFF18181B),
    secondaryText = Color(0xFF52525B),
    tertiaryText = Color(0xFF85858C),
    accent = Color(0xFFB76E26),
    accentText = Color(0xFF995616),
    divider = Color(0x1718181B),
    error = Color(0xFFC5221F),
    success = Color(0xFF188038)
)

/** Prism Glass — smoky slate with cool, iridescent surfaces. */
val PrismPalette = YtmPalette(
    background = Color(0xFF121622),
    surface = Color(0xF51B2130),
    surfaceVariant = Color(0x1CFFFFFF),
    surfaceElevated = Color(0xF51D2637),
    primaryText = Color(0xFFFFFFFF),
    secondaryText = Color(0xFFB4BFD4),
    tertiaryText = Color(0xFF8390A8),
    accent = Color(0xFF9B8AFF),
    accentText = Color(0xFFB6A9FF),
    divider = Color(0x2EFFFFFF),
    error = Color(0xFFFF718A),
    success = Color(0xFF58D6A1)
)


/** The palette in effect; provided by [OfflineMusicTheme]. */
val LocalYtmPalette = staticCompositionLocalOf { DarkPalette }

/** Vibrant artwork swatch for the active song; falls back to Velvet Aurora's amber. */
val LocalAlbumAccent = staticCompositionLocalOf { DarkPalette.accent }

/** Pick the named visual preset while preserving Follow system's light/dark behavior. */
fun paletteFor(mode: com.offlinemusic.player.data.model.ThemeMode, darkTheme: Boolean): YtmPalette = when (mode) {
    com.offlinemusic.player.data.model.ThemeMode.SYSTEM -> if (darkTheme) DarkPalette else LightPalette
    com.offlinemusic.player.data.model.ThemeMode.DARK -> DarkPalette
    com.offlinemusic.player.data.model.ThemeMode.LIGHT -> LightPalette
    com.offlinemusic.player.data.model.ThemeMode.PRISM -> PrismPalette
}

// Theme-aware accessors — the names every screen already uses. Each is a composable getter
// that reads the palette in effect, so switching theme recolours the whole app at once.
val YtmBackground: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.background

val YtmSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.surface

val YtmSurfaceVariant: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.surfaceVariant

val YtmSurfaceElevated: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.surfaceElevated

val YtmPrimaryText: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.primaryText

val YtmSecondaryText: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.secondaryText

val YtmTertiaryText: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.tertiaryText

val YtmAccent: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAlbumAccent.current

val YtmAccentText: Color
    @Composable
    @ReadOnlyComposable
    get() {
        val accent = LocalAlbumAccent.current
        return if (LocalYtmPalette.current.background.luminance() < 0.35f) accent else Color(
            red = accent.red * 0.45f,
            green = accent.green * 0.45f,
            blue = accent.blue * 0.45f
        )
    }

/** High-contrast foreground for vibrant accent controls. */
val YtmOnAccent: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalAlbumAccent.current.luminance() > 0.45f) Color.Black else Color.White

val YtmDivider: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.divider

val YtmError: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.error

val YtmSuccess: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.success

/** Placeholder icon tint inside empty artwork tiles (dimmer than [YtmTertiaryText]). */
val YtmPlaceholderIcon: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalYtmPalette.current.background.luminance() < 0.35f) Color(0xFF777D8B) else Color(0xFF9AA0A6)
