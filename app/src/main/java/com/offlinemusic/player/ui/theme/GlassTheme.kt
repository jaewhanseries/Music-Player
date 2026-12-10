package com.offlinemusic.player.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import com.offlinemusic.player.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The adaptive glass design system.
 *
 * [rememberDynamicGlassColors] extracts the vibrant + muted colours of the currently
 * playing track's artwork with the Palette API; [AmbientGlassBackground] paints them as a
 * smooth dual radial-gradient mesh behind the whole app; [GlassSurface] is the reusable
 * frosted-glass container (translucent fill, 1 dp vertical-gradient hairline border,
 * soft shadow) used by the floating mini-player, navigation pill, lyrics controls and
 * queue sheet. Both the deep **Obsidian Glass** dark mode and the luminous **Light Frost**
 * light mode are derived from the same extracted colours.
 */
data class GlassColors(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val surfaceFill: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

/** The glass colours in effect; provided by [AmbientGlassBackground]. */
val LocalGlassColors = staticCompositionLocalOf {
    GlassColors(
        primaryGlow = Color(0xFF3A4F7A),
        secondaryGlow = Color(0xFF1E293B),
        surfaceFill = Color.White.copy(alpha = 0.11f),
        borderTop = Color.White.copy(alpha = 0.32f),
        borderBottom = Color.White.copy(alpha = 0.06f),
        textPrimary = Color.White,
        textSecondary = Color.White.copy(alpha = 0.65f)
    )
}

val GlassPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalGlassColors.current.primaryGlow

val GlassSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalGlassColors.current.secondaryGlow

val GlassSurfaceFill: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalGlassColors.current.surfaceFill

val GlassTextPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalGlassColors.current.textPrimary

val GlassTextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalGlassColors.current.textSecondary

/**
 * Glass colours for [track]'s artwork, animated so the background cross-fades when the
 * song changes instead of snapping. Falls back to the defaults when the track has no
 * artwork (or it can't be decoded) — the mesh simply stays in its neutral state.
 */
@Composable
fun rememberDynamicGlassColors(track: Track?, darkMode: Boolean = true): GlassColors {
    val context = LocalContext.current
    var extractedPrimary by remember { mutableStateOf(Color(0xFF3A4F7A)) }
    var extractedSecondary by remember { mutableStateOf(Color(0xFF1E293B)) }

    LaunchedEffect(track?.id) {
        if (track == null) return@LaunchedEffect
        val bitmap = loadArtworkBitmap(context, track) ?: return@LaunchedEffect
        val palette = withContext(Dispatchers.Default) {
            // The bitmap is already ≤128 px per side (decodeSampled), so Palette can
            // run synchronously on a background dispatcher without a resize pass.
            Palette.from(bitmap).generate()
        }
        palette.getVibrantColor(0xFF3A4F7A.toInt()).let { extractedPrimary = Color(it) }
        palette.getDarkMutedColor(0xFF141824.toInt()).let { extractedSecondary = Color(it) }
        // getVibrantColor can return the fallback for washed-out art; the dominant
        // swatch is a better glow in that case.
        if (extractedPrimary == Color(0xFF3A4F7A)) {
            palette.dominantSwatch?.rgb?.let { extractedPrimary = Color(it) }
        }
    }

    val animatedPrimary by animateColorAsState(
        targetValue = extractedPrimary,
        animationSpec = tween(durationMillis = 800),
        label = "primaryGlow"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = extractedSecondary,
        animationSpec = tween(durationMillis = 800),
        label = "secondaryGlow"
    )

    return if (darkMode) {
        GlassColors(
            primaryGlow = animatedPrimary,
            secondaryGlow = animatedSecondary,
            surfaceFill = Color.White.copy(alpha = 0.11f),
            borderTop = Color.White.copy(alpha = 0.32f),
            borderBottom = Color.White.copy(alpha = 0.06f),
            textPrimary = Color.White,
            textSecondary = Color.White.copy(alpha = 0.65f)
        )
    } else {
        GlassColors(
            primaryGlow = animatedPrimary.copy(alpha = 0.35f),
            secondaryGlow = animatedSecondary.copy(alpha = 0.20f),
            surfaceFill = Color.White.copy(alpha = 0.68f),
            borderTop = Color.White.copy(alpha = 0.90f),
            borderBottom = Color.Black.copy(alpha = 0.08f),
            textPrimary = Color(0xFF111827),
            textSecondary = Color(0xFF4B5563)
        )
    }
}

/**
 * Decodes a small copy of the track's artwork (the file's own picture first, then the
 * album's — the same fallback chain as [com.offlinemusic.player.ui.components.TrackArtwork])
 * for Palette extraction. Down-sampled to ~128 px so a full-size cover is never decoded
 * just to read two colours.
 */
internal suspend fun loadArtworkBitmap(context: Context, track: Track): Bitmap? =
    withContext(Dispatchers.IO) {
        val candidates = listOf(track.artworkUri, track.albumArtworkUri)
            .filter { it != Uri.EMPTY }
        for (uri in candidates) {
            val bitmap = decodeSampled(context, uri) ?: continue
            return@withContext bitmap
        }
        null
    }

private fun decodeSampled(context: Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > 128 || bounds.outHeight / sampleSize > 128) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}

/**
 * Reusable frosted-glass container: translucent fill, a 1 dp vertical-gradient hairline
 * border (bright top edge, subtle bottom edge — the "light catching the rim" look),
 * rounded corners and a soft ambient shadow.
 */
@Composable
fun GlassSurface(
    glassColors: GlassColors,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val glassBorder = Brush.verticalGradient(
        listOf(glassColors.borderTop, glassColors.borderBottom)
    )
    Box(
        modifier = modifier
            .shadow(
                16.dp,
                shape,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.25f)
            )
            .clip(shape)
            .background(glassColors.surfaceFill)
            .border(borderWidth, glassBorder, shape),
        content = content
    )
}

/** [GlassSurface] reading the ambient colours from [LocalGlassColors] — the common case. */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        glassColors = LocalGlassColors.current,
        modifier = modifier,
        shape = shape,
        borderWidth = borderWidth,
        content = content
    )
}

