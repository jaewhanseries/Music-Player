package com.offlinemusic.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceVariant

internal enum class Sleeve { Classic, Vinyl, Poster }

@Composable
internal fun PlayerSleeve(track: Track, playing: Boolean, size: Dp) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("player_style", 0) }
    var style by remember {
        mutableStateOf(Sleeve.entries.find { it.name == prefs.getString("sleeve", null) } ?: Sleeve.Classic)
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        when (style) {
            Sleeve.Classic -> TrackArtwork(track, Modifier.fillMaxSize(), 20.dp)
            Sleeve.Vinyl -> Vinyl(track, playing)
            Sleeve.Poster -> Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))) {
                TrackArtwork(track, Modifier.fillMaxSize(), 0.dp)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = .94f))
                )))
                Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    Text(track.artist.uppercase(), color = Color.White, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                    Text(track.title, color = Color.White, fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    SleevePicker { style = it }
}

@Composable
internal fun SleevePicker(onChange: (Sleeve) -> Unit = {}) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("player_style", 0) }
    var style by remember {
        mutableStateOf(Sleeve.entries.find { it.name == prefs.getString("sleeve", null) } ?: Sleeve.Classic)
    }
    Row(Modifier.selectableGroup().background(YtmSurfaceVariant, CircleShape).padding(3.dp)) {
        Sleeve.entries.forEach { option ->
            val selected = style == option
            Box(Modifier.clip(CircleShape)
                .background(if (selected) YtmPrimaryText else Color.Transparent)
                .selectable(selected, role = Role.RadioButton) {
                    style = option
                    onChange(option)
                    prefs.edit().putString("sleeve", option.name).apply()
                }.heightIn(min = 42.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center
            ) {
                Text(option.name, color = if (selected) YtmSurfaceVariant else YtmPrimaryText,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun Vinyl(track: Track, playing: Boolean) {
    var angle by remember(track.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, track.id) {
        if (!playing) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            withFrameMillis { now ->
                angle = (angle + (now - last) * .045f) % 360f
                last = now
            }
        }
    }
    val accent = YtmAccent
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            val black = Color(0xff111115)
            val shine = Color(0xff48484e)
            drawCircle(Brush.sweepGradient(listOf(black, shine, black, black, shine, black, black)))
            repeat(58) { i ->
                drawCircle(Color.Black.copy(alpha = .48f), r * (.39f + i * .0104f), style = Stroke(r * .004f))
            }
            drawCircle(accent, r * .38f)
        }
        TrackArtwork(track, Modifier.fillMaxSize(.35f).graphicsLayer { rotationZ = angle }, 500.dp)
        Box(Modifier.size(10.dp).background(Color.Black, CircleShape))
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val pivot = Offset(.92f * w, .08f * w)
            val elbow = Offset((if (playing) .87f else .98f) * w, .47f * w)
            val tip = elbow + Offset((if (playing) -.08f else 0f) * w, .09f * w)
            drawLine(Color.LightGray, pivot, elbow, w * .016f)
            drawLine(Color.LightGray, elbow, tip, w * .016f)
            drawCircle(Color.DarkGray, w * .055f, pivot)
            drawCircle(Color.LightGray, w * .032f, pivot)
            drawLine(accent, tip, tip + Offset(-.04f * w, .045f * w), w * .035f)
        }
    }
}
