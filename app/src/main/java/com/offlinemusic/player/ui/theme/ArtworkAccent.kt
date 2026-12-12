package com.offlinemusic.player.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val FallbackAccent = Color(0xFF6366F1)

/**
 * Publishes a softly animated, vibrant color sampled from the active song's artwork. The
 * normal artwork URI is tried first and the album fallback second; missing art uses Indigo.
 */
@Composable
fun ArtworkAccentProvider(
    artworkUri: Uri?,
    albumArtworkUri: Uri?,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var extracted by remember { mutableStateOf(FallbackAccent) }

    LaunchedEffect(artworkUri, albumArtworkUri) {
        extracted = withContext(Dispatchers.IO) {
            (artworkUri?.takeIf { it != Uri.EMPTY }?.let { extractAccent(context, it) }
                ?: albumArtworkUri?.takeIf { it != Uri.EMPTY }?.let { extractAccent(context, it) }
                ?: FallbackAccent)
        }
    }
    val accent by animateColorAsState(extracted, tween(420), label = "albumAccent")
    CompositionLocalProvider(LocalAlbumAccent provides accent, content = content)
}

private suspend fun extractAccent(context: Context, uri: Uri): Color? {
    return try {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .size(256)
            .allowHardware(false)
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult ?: return null
        val bitmap: Bitmap = result.drawable.toBitmap()
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val swatches = listOfNotNull(
            palette.vibrantSwatch,
            palette.lightVibrantSwatch,
            palette.mutedSwatch,
            palette.lightMutedSwatch,
            palette.darkVibrantSwatch,
            palette.darkMutedSwatch,
            palette.dominantSwatch
        )
        val rgb = swatches.firstOrNull { swatch ->
            Color(
                red = android.graphics.Color.red(swatch.rgb) / 255f,
                green = android.graphics.Color.green(swatch.rgb) / 255f,
                blue = android.graphics.Color.blue(swatch.rgb) / 255f
            ).luminance() in 0.18f..0.72f
        }?.rgb
        rgb?.let { color ->
            Color(
                red = android.graphics.Color.red(color) / 255f,
                green = android.graphics.Color.green(color) / 255f,
                blue = android.graphics.Color.blue(color) / 255f
            )
        }
    } catch (_: Exception) {
        null
    }
}
