package com.offlinemusic.player.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.Track

/**
 * [AmbientGlassBackground] + [BlurredArtworkBackdrop]: the animated dual radial-gradient
 * mesh that tints the whole app with the playing track's colours, plus the blurred
 * album-art backdrop used by full-screen overlays.
 */

/**
 * The animated ambient mesh behind the whole app: a base canvas plus two radial glows
 * (primary top-left, secondary bottom-right) driven by [glassColors]. Provides
 * [LocalGlassColors] to everything inside so glass components need no parameter plumbing.
 */
@Composable
fun AmbientGlassBackground(
    glassColors: GlassColors,
    darkMode: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val baseColor = if (darkMode) Color(0xFF0B0E14) else Color(0xFFF3F5F9)
    androidx.compose.runtime.CompositionLocalProvider(LocalGlassColors provides glassColors) {
        // maxWidth/maxHeight only exist inside BoxWithConstraintsScope (the content
        // lambda), so the base colour stays on the modifier and the two radial glows
        // live on an inner Box composed within the scope.
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(baseColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                glassColors.primaryGlow.copy(alpha = if (darkMode) 0.55f else 0.30f),
                                Color.Transparent
                            ),
                            center = Offset(maxWidth.value * 0.30f, maxHeight.value * 0.22f),
                            radius = maxWidth.value * 1.1f
                        )
                    )
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                glassColors.secondaryGlow.copy(alpha = if (darkMode) 0.65f else 0.25f),
                                baseColor.copy(alpha = 0.85f)
                            ),
                            center = Offset(maxWidth.value * 0.85f, maxHeight.value * 0.85f),
                            radius = maxWidth.value * 1.4f
                        )
                    ),
                content = content
            )
        }
    }
}

/**
 * Blur for glass backdrops. `Modifier.blur` uses a RenderEffect on Android 12+; on older
 * APIs it is a no-op, so callers pair it with a translucent scrim (see the lyrics screen)
 * which carries the readability on its own.
 */
fun Modifier.glassBlur(radius: Dp): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) this.blur(radius) else this

/** Blurred album-art backdrop for full-screen overlays (Now Playing / Lyrics). */
@Composable
fun BlurredArtworkBackdrop(track: Track, scrimTopAlpha: Float = 0.55f, scrimBottomAlpha: Float = 0.92f) {
    val glass = LocalGlassColors.current
    val base = if (glass.textPrimary == Color.White) Color(0xFF0B0E14) else Color(0xFFF3F5F9)
    Box(modifier = Modifier.fillMaxSize()) {
        val bitmap = remember(track.id) { mutableStateOf<Bitmap?>(null) }
        val context = LocalContext.current
        LaunchedEffect(track.id) {
            bitmap.value = loadArtworkBitmap(context, track)
        }
        bitmap.value?.let { art ->
            androidx.compose.foundation.Image(
                bitmap = art.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .glassBlur(48.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            base.copy(alpha = scrimTopAlpha),
                            base.copy(alpha = scrimBottomAlpha)
                        )
                    )
                )
        )
        // A whisper of the extracted glow at the top keeps the art's colour in the mix.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            glass.primaryGlow.copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        center = Offset(300f, 200f),
                        radius = 900f
                    )
                )
        )
    }
}
