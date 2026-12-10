package com.offlinemusic.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.displayArtist
import com.offlinemusic.player.data.model.displayTitle
import com.offlinemusic.player.data.model.isUnknownArtist
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmAccentText
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurfaceElevated
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/** Actions offered by a song's ⋮ menu. */
enum class SongMenuAction {
    ADD_TO_PLAYLIST,
    TOGGLE_FAVORITE,
    PLAY_NEXT,
    ADD_TO_QUEUE,
    GO_TO_ALBUM,
    GO_TO_ARTIST,
    SHARE,
    SONG_INFO,
    SET_AS_RINGTONE
}

/**
 * One song in a list. 64 dp minimum height (comfortable touch target), artwork + two
 * text lines + duration, and a ⋮ button whose [DropdownMenu] is anchored to the button
 * itself (a root-level menu would pop up at the top-left corner of the screen).
 */
@Composable
fun SongRow(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMenuAction: (SongMenuAction) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    showDuration: Boolean = true,
    subtitle: String? = null,
    /** Whether the song is in Favorites (only matters when [onToggleFavorite] is provided). */
    isFavorite: Boolean = false,
    /** When provided, a ♥ button is shown on the row that toggles Favorites membership. */
    onToggleFavorite: (() -> Unit)? = null,
    /** When provided, a quick "+ Queue" button is shown before the ⋮ menu (search results). */
    onAddToQueueClick: (() -> Unit)? = null
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(track = track, modifier = Modifier.size(48.dp), cornerRadius = 8.dp)

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCurrent) {
                    NowPlayingBars(isPlaying = isPlaying, modifier = Modifier.padding(end = 6.dp))
                }
                Text(
                    text = track.displayTitle,
                    color = if (isCurrent) YtmAccent else YtmPrimaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            // A missing artist tag renders as a muted "Unknown Artist" instead of the
            // raw "<unknown>" MediaStore placeholder.
            val unknownArtist = subtitle == null && track.isUnknownArtist
            Text(
                text = subtitle ?: track.displayArtist,
                color = if (unknownArtist) YtmTertiaryText else YtmSecondaryText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (showDuration) {
            Text(
                text = track.durationLabel,
                color = YtmTertiaryText,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(end = 4.dp)
            )
        }

        if (onToggleFavorite != null) {
            FavoriteButton(isFavorite = isFavorite, title = track.displayTitle, onClick = onToggleFavorite)
        }

        if (onAddToQueueClick != null) {
            IconButton(onClick = onAddToQueueClick) {
                Icon(
                    YtmIcons.QueueMusic,
                    contentDescription = "Add ${track.displayTitle} to queue",
                    tint = YtmSecondaryText
                )
            }
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = "More options for ${track.displayTitle}",
                    tint = YtmSecondaryText
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = YtmSurfaceElevated
            ) {
                DropdownMenuItem(
                    text = { Text("Add to Playlist") },
                    leadingIcon = { Icon(YtmIcons.PlaylistAdd, contentDescription = null, tint = YtmSecondaryText) },
                    onClick = {
                        menuExpanded = false
                        onMenuAction(SongMenuAction.ADD_TO_PLAYLIST)
                    }
                )
                if (onToggleFavorite != null) {
                    DropdownMenuItem(
                        text = { Text(if (isFavorite) "Remove from Favorites" else "Add to Favorites") },
                        leadingIcon = {
                            Icon(
                                if (isFavorite) YtmIcons.HeartFilled else YtmIcons.HeartOutline,
                                contentDescription = null,
                                tint = if (isFavorite) YtmAccent else YtmSecondaryText
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onMenuAction(SongMenuAction.TOGGLE_FAVORITE)
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Play Next") },
                    leadingIcon = { Icon(YtmIcons.SkipNext, contentDescription = null, tint = YtmSecondaryText) },
                    onClick = {
                        menuExpanded = false
                        onMenuAction(SongMenuAction.PLAY_NEXT)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Add to Queue") },
                    leadingIcon = { Icon(YtmIcons.QueueMusic, contentDescription = null, tint = YtmSecondaryText) },
                    onClick = {
                        menuExpanded = false
                        onMenuAction(SongMenuAction.ADD_TO_QUEUE)
                    }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Go to Album") },
                    leadingIcon = { Icon(YtmIcons.LibraryMusic, contentDescription = null, tint = YtmSecondaryText) },
                    onClick = {
                        menuExpanded = false
                        onMenuAction(SongMenuAction.GO_TO_ALBUM)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Go to Artist") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = YtmSecondaryText) },
                    onClick = {
                        menuExpanded = false
                        onMenuAction(SongMenuAction.GO_TO_ARTIST)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Share") },
                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null, tint = YtmSecondaryText) },
                    onClick = {
                        menuExpanded = false
                        onMenuAction(SongMenuAction.SHARE)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Use as ringtone…") },
                    leadingIcon = { Icon(YtmIcons.Headphones, contentDescription = null, tint = YtmSecondaryText) },
                    onClick = {
                        menuExpanded = false
                        onMenuAction(SongMenuAction.SET_AS_RINGTONE)
                    }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Song Info") },
                    leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null, tint = YtmSecondaryText) },
                    onClick = {
                        menuExpanded = false
                        onMenuAction(SongMenuAction.SONG_INFO)
                    }
                )
            }
        }
    }
}

/**
 * ♥ toggle. Outline + tertiary tint when not favourited; accent-filled with a short "pop"
 * when it becomes a favorite, so the state change is obvious even without a snackbar.
 */
@Composable
fun FavoriteButton(
    isFavorite: Boolean,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Brief scale-up whenever the song becomes a favorite (not on first composition).
    var pop by remember { mutableStateOf(false) }
    var wasFavorite by remember { mutableStateOf(isFavorite) }
    LaunchedEffect(isFavorite) {
        if (isFavorite && !wasFavorite) {
            pop = true
            delay(140)
            pop = false
        }
        wasFavorite = isFavorite
    }
    val scale by animateFloatAsState(
        targetValue = if (pop) 1.3f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "favoritePop"
    )
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = if (isFavorite) YtmIcons.HeartFilled else YtmIcons.HeartOutline,
            contentDescription = if (isFavorite) "Remove $title from Favorites" else "Add $title to Favorites",
            tint = if (isFavorite) YtmAccent else YtmTertiaryText,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        )
    }
}

/**
 * Three bouncing bars shown next to the title of the song that is currently loaded.
 * Animates only while [isPlaying]; otherwise it rests as a static marker.
 */
@Composable
fun NowPlayingBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = YtmAccent
) {
    val transition = rememberInfiniteTransition(label = "nowPlayingBars")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val offsets = floatArrayOf(0f, 0.45f, 0.25f)
    val scales = floatArrayOf(1f, 0.72f, 0.88f)

    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        repeat(3) { index ->
            val t = if (isPlaying) phase + offsets[index] else 0.25f
            val amplitude = (0.35f + 0.65f * (0.5f + 0.5f * sin(t * 2f * PI.toFloat()))).coerceIn(0.2f, 1f)
            Box(
                Modifier
                    .width(3.dp)
                    .height((14f * amplitude * scales[index]).dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(color)
            )
        }
    }
}

/**
 * Subtle pill indicating that a track already belongs to [count] other playlist(s).
 * Used inside the song picker so the user sees playlist membership before adding.
 */
@Composable
fun PlaylistCountBadge(count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(YtmAccent.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            YtmIcons.QueueMusic,
            contentDescription = "In $count ${if (count == 1) "playlist" else "playlists"}",
            tint = YtmAccent,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = count.toString(),
            color = YtmAccentText,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
