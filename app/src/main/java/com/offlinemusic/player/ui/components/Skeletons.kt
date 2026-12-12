package com.offlinemusic.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.offlinemusic.player.ui.theme.LocalYtmPalette
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Base/highlight follow the theme: a shade darker / lighter than the chips colour.
private val SkeletonBase: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalYtmPalette.current.background.luminance() < 0.35f) Color(0xFF202431) else Color(0xFFE9E6E0)

private val SkeletonHighlight: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalYtmPalette.current.background.luminance() < 0.35f) Color(0xFF303746) else Color(0xFFF5F2ED)

/** A shimmering placeholder block — used while the library is being scanned. */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier, cornerRadius: Dp = 6.dp) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_300, easing = LinearEasing)
        ),
        label = "progress"
    )
    val brush = Brush.linearGradient(
        colors = listOf(SkeletonBase, SkeletonHighlight, SkeletonBase),
        start = Offset(progress * 800f, 0f),
        end = Offset((progress + 1f) * 800f, 300f)
    )
    Box(modifier = modifier.clip(RoundedCornerShape(cornerRadius)).background(brush))
}

/** Skeleton with the same geometry as [SongRow]. */
@Composable
fun SongRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShimmerBox(Modifier.size(48.dp), cornerRadius = 8.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            ShimmerBox(Modifier.fillMaxWidth(0.55f).height(14.dp))
            Spacer(Modifier.height(8.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.32f).height(12.dp))
        }
    }
}

@Composable
fun SongListSkeleton(rows: Int = 8, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        repeat(rows) { SongRowSkeleton() }
    }
}
