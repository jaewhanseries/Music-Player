package com.offlinemusic.player.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * One palette, two looks. Dark is the app's default (YouTube Music-inspired); light is the
 * same roles on a near-white canvas with the same red accent. Screens never pick a palette
 * themselves — they read the `Ytm*` accessors at the bottom, which follow the user's choice
 * (see [ThemeSettings] and [OfflineMusicTheme]).
 */
data class YtmPalette(
    val background: Color,      // app canvas
    val surface: Color,         // sheets, mini-player, cards
    val surfaceVariant: Color,  // chips, inputs, pressed states
    val surfaceElevated: Color, // highest elevation (menus, dialogs)
    val primaryText: Color,     // ≥ 15:1 on every surface above
    val secondaryText: Color,   // ≥ 7:1 on every surface above
    val tertiaryText: Color,    // ≥ 4.5:1 — durations, meta only
    val accent: Color,          // brand red: now-playing, favorites, progress
    val accentText: Color,      // the accent as SMALL TEXT: same red, darker on light surfaces (≥ 4.5:1)
    val divider: Color,
    val error: Color,           // destructive accents only, never large surfaces
    val success: Color
)

/** Dark palette — the default look. */
val DarkPalette = YtmPalette(
    background = Color(0xFF030303),
    surface = Color(0xFF121212),
    surfaceVariant = Color(0xFF1E1E1E),
    surfaceElevated = Color(0xFF262626),
    primaryText = Color(0xFFFFFFFF),
    secondaryText = Color(0xFFB3B3B3), // was AAAAAA
    tertiaryText = Color(0xFF909090), // 4.7:1 on menus (#262626)
    accent = Color(0xFFFF0033),
    accentText = Color(0xFFFF4D6A), // 4.7:1 on menus, 5.9:1 on surfaces
    divider = Color(0xFF2A2A2A),
    error = Color(0xFFFF4444),
    success = Color(0xFF4ADE80)
)

/** Light palette — same roles, near-white canvas, same accent. */
val LightPalette = YtmPalette(
    background = Color(0xFFF7F7F7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEFEFEF),
    surfaceElevated = Color(0xFFFFFFFF),
    primaryText = Color(0xFF111111), // 17:1 on white
    secondaryText = Color(0xFF5C5C5C), // 7:1 on white
    tertiaryText = Color(0xFF6B6B6B), // 4.6:1 on chips, 5:1 on the canvas
    accent = Color(0xFFFF0033),
    accentText = Color(0xFFC8102E), // 5.1:1 on chips, 5.9:1 on white
    divider = Color(0xFFE0E0E0),
    error = Color(0xFFC5221F), // 5:1 on chips
    success = Color(0xFF188038) // 4.7:1 on the canvas
)

/** The palette in effect; provided by [OfflineMusicTheme]. */
val LocalYtmPalette = staticCompositionLocalOf { DarkPalette }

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
    get() = LocalYtmPalette.current.accent

val YtmAccentText: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalYtmPalette.current.accentText

/** Text/icons drawn ON the accent (red) — white in both themes (4:1 on #FF0033). */
val YtmAccentWhite: Color
    @Composable
    @ReadOnlyComposable
    get() = Color.White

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
