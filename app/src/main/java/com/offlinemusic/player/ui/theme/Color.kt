package com.offlinemusic.player.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * One adaptive glass palette, two looks. Dark uses deep obsidian surfaces; light keeps the
 * same roles on a cool near-white canvas. The active accent follows the current album artwork.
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

/** Dark palette — the default look. */
val DarkPalette = YtmPalette(
    background = Color(0xFF0E1015),
    surface = Color(0xF5171A22),
    surfaceVariant = Color(0x14FFFFFF),
    surfaceElevated = Color(0xF51C2029),
    primaryText = Color(0xFFFFFFFF),
    secondaryText = Color(0xFF9BA3B4),
    tertiaryText = Color(0xFF858DA0),
    accent = Color(0xFF6366F1),
    accentText = Color(0xFF818CF8),
    divider = Color(0x24FFFFFF),
    error = Color(0xFFFF4444),
    success = Color(0xFF4ADE80)
)

/** Light palette — same roles, near-white canvas, same accent. */
val LightPalette = YtmPalette(
    background = Color(0xFFF2F4F8),
    surface = Color(0xF7FFFFFF),
    surfaceVariant = Color(0x0F0F172A),
    surfaceElevated = Color(0xF7F8FAFD),
    primaryText = Color(0xFF0F172A),
    secondaryText = Color(0xFF475569),
    tertiaryText = Color(0xFF64748B),
    accent = Color(0xFF6366F1),
    accentText = Color(0xFF4338CA),
    divider = Color(0x170F172A),
    error = Color(0xFFC5221F), // 5:1 on chips
    success = Color(0xFF188038) // 4.7:1 on the canvas
)

/** The palette in effect; provided by [OfflineMusicTheme]. */
val LocalYtmPalette = staticCompositionLocalOf { DarkPalette }

/** Vibrant artwork swatch for the active song; falls back to Electric Indigo. */
val LocalAlbumAccent = staticCompositionLocalOf { Color(0xFF6366F1) }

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
        return if (LocalYtmPalette.current === DarkPalette) accent else Color(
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
    get() = if (LocalYtmPalette.current === DarkPalette) Color(0xFF666666) else Color(0xFF9AA0A6)
