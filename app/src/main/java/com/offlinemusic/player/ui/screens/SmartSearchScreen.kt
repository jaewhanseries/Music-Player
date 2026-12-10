package com.offlinemusic.player.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.Album
import com.offlinemusic.player.data.model.Artist
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.displayArtist
import com.offlinemusic.player.data.model.displayTitle
import com.offlinemusic.player.data.model.findLyricMatch
import com.offlinemusic.player.data.model.isUnknownArtist
import com.offlinemusic.player.ui.components.PlaylistCoverGrid
import com.offlinemusic.player.ui.components.SongMenuAction
import com.offlinemusic.player.ui.components.SongRow
import com.offlinemusic.player.ui.components.TrackArtwork
import com.offlinemusic.player.ui.pluralAlbums
import com.offlinemusic.player.ui.pluralArtists
import com.offlinemusic.player.ui.pluralSongs
import com.offlinemusic.player.ui.theme.GlassSurface
import com.offlinemusic.player.ui.theme.GlassTextPrimary
import com.offlinemusic.player.ui.theme.GlassTextSecondary
import com.offlinemusic.player.ui.theme.LocalGlassColors
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmIcons
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

/** Result categories behind the horizontal filter chips. */
enum class SearchFilter(val label: String) {
    All("All"),
    Songs("Songs"),
    Artists("Artists"),
    Playlists("Playlists"),
    InLyrics("In Lyrics")
}

/** One in-lyric match: the song plus the lyric line that contains the query. */
private data class LyricHit(val track: Track, val line: String)

/** Everything the (debounced) query matches across the library. */
private data class SearchMatches(
    val songs: List<Track>,
    val lyrics: List<LyricHit>,
    val artists: List<Artist>,
    val playlists: List<PlaylistEntity>,
    val albums: List<Album>
) {
    companion object {
        val EMPTY = SearchMatches(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    }
}

/**
 * Smart search: a glass search bar over a `StateFlow` pipeline debounced by 250 ms,
 * horizontal filter chips (All / Songs / Artists / Playlists / In Lyrics), persistent
 * recent-search chips, and in-lyric matching — a phrase that only appears inside a
 * song's lyrics still surfaces that song, with the matched line shown as a highlighted
 * italic snippet and a quick "+ Queue" button on the row.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun SmartSearchScreen(
    tracks: List<Track>,
    albums: List<Album>,
    artists: List<Artist>,
    playlists: List<PlaylistEntity>,
    playlistCovers: Map<Long, List<Track>>,
    playlistCounts: Map<Long, Int>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    /** trackId → parsed lyric lines (LyricsViewModel.searchIndex()); empty when none cached. */
    lyricLines: Map<Long, List<String>>,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: (Track, SongMenuAction) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onPlaylistClick: (PlaylistEntity) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(SearchFilter.All) }
    var recents by remember { mutableStateOf(SearchHistory.load(context)) }

    // ---- Reactive search pipeline: query StateFlow → debounce(250) → distinct -------
    val queryFlow = remember { MutableStateFlow("") }
    LaunchedEffect(query) { queryFlow.value = query }
    val debouncedQuery by queryFlow
        .debounce(250L)
        .distinctUntilChanged()
        .collectAsState(initial = "")

    val q = debouncedQuery.trim()

    // Matching runs once per settled query / library change — never per recomposition.
    val matches = remember(q, tracks, albums, artists, playlists, lyricLines) {
        if (q.isEmpty()) {
            SearchMatches.EMPTY
        } else {
            SearchMatches(
                songs = tracks.filter { track ->
                    track.title.contains(q, true) ||
                        track.displayTitle.contains(q, true) ||
                        track.artist.contains(q, true) ||
                        track.displayArtist.contains(q, true) ||
                        track.album.contains(q, true)
                },
                lyrics = buildList {
                    for ((trackId, lines) in lyricLines) {
                        val line = findLyricMatch(lines, q) ?: continue
                        val track = tracks.find { it.id == trackId } ?: continue
                        add(LyricHit(track, line))
                    }
                },
                artists = artists.filter { it.name.contains(q, true) },
                playlists = playlists.filter { it.name.contains(q, true) },
                albums = albums.filter { it.title.contains(q, true) || it.artist.contains(q, true) }
            )
        }
    }

    fun rememberQuery(value: String) {
        recents = SearchHistory.remember(context, recents, value)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // ---- Glass search bar ------------------------------------------------------
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            shape = RoundedCornerShape(50)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = GlassTextSecondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    cursorBrush = SolidColor(GlassTextPrimary),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = GlassTextPrimary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            rememberQuery(query.trim())
                            focusManager.clearFocus()
                        }
                    ),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text(
                                "Songs, artists, playlists, lyrics…",
                                color = GlassTextSecondary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        inner()
                    },
                    modifier = Modifier.weight(1f)
                )
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = GlassTextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // ---- Filter chips -----------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchFilter.entries.forEach { option ->
                FilterChip(
                    label = option.label,
                    selected = filter == option,
                    onClick = { filter = option }
                )
            }
        }

        // ---- Results ----------------------------------------------------------------
        if (q.isEmpty()) {
            if (recents.isEmpty()) {
                // Nothing typed yet and no history: explain what this screen searches.
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = YtmTertiaryText, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Search your library", color = YtmPrimaryText, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Filter ${pluralSongs(tracks.size)}, ${pluralAlbums(albums.size)} and ${pluralArtists(artists.size)} as you type — even inside lyrics.",
                        color = YtmSecondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            } else {
                RecentSearches(
                    recents = recents,
                    onPick = { query = it },
                    onRemove = { term -> recents = SearchHistory.remove(context, recents, term) }
                )
            }
        } else {
            val songHits = when (filter) {
                SearchFilter.InLyrics -> emptyList()
                else -> matches.songs
            }
            val lyricHits = when (filter) {
                SearchFilter.Artists, SearchFilter.Playlists -> emptyList()
                else -> matches.lyrics
            }
            // A song that matched by title AND by lyric appears once in All/Songs
            // (text row first); the In Lyrics chip lists every lyric match instead.
            val lyricOnly = lyricHits.filter { hit -> matches.songs.none { it.id == hit.track.id } }
            val lyricRows = if (filter == SearchFilter.InLyrics) matches.lyrics else lyricOnly

            val nothingAtAll = when (filter) {
                SearchFilter.All ->
                    songHits.isEmpty() && lyricRows.isEmpty() && matches.artists.isEmpty() &&
                        matches.playlists.isEmpty() && matches.albums.isEmpty()
                SearchFilter.Songs -> songHits.isEmpty() && lyricRows.isEmpty()
                SearchFilter.Artists -> matches.artists.isEmpty()
                SearchFilter.Playlists -> matches.playlists.isEmpty()
                SearchFilter.InLyrics -> matches.lyrics.isEmpty()
            }

            if (nothingAtAll) {
                EmptyResults(query = q, hasLyricIndex = lyricLines.isNotEmpty())
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    if (songHits.isNotEmpty() || lyricRows.isNotEmpty()) {
                        item { SectionHeader("Songs") }
                        items(songHits, key = { "t-${it.id}" }) { track ->
                            SongRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isPlaying = isPlaying,
                                onClick = {
                                    rememberQuery(q)
                                    onTrackClick(track)
                                },
                                onMenuAction = { onTrackMenu(track, it) },
                                isFavorite = track.id in favoriteIds,
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToQueueClick = { onAddToQueue(track) }
                            )
                        }
                        items(lyricRows, key = { "lh-${it.track.id}" }) { hit ->
                            LyricHitRow(
                                hit = hit,
                                query = q,
                                isCurrent = hit.track.id == currentTrackId,
                                onClick = {
                                    rememberQuery(q)
                                    onTrackClick(hit.track)
                                },
                                onAddToQueue = { onAddToQueue(hit.track) }
                            )
                        }
                    }
                    if (filter == SearchFilter.All || filter == SearchFilter.Artists) {
                        if (matches.artists.isNotEmpty()) {
                            item { SectionHeader("Artists") }
                            items(matches.artists, key = { "ar-${it.name}" }) { artist ->
                                ArtistRow(
                                    artist = artist,
                                    onClick = {
                                        rememberQuery(q)
                                        onArtistClick(artist)
                                    }
                                )
                            }
                        }
                    }
                    if (filter == SearchFilter.All || filter == SearchFilter.Playlists) {
                        if (matches.playlists.isNotEmpty()) {
                            item { SectionHeader("Playlists") }
                            items(matches.playlists, key = { "p-${it.id}" }) { playlist ->
                                PlaylistRow(
                                    playlist = playlist,
                                    count = playlistCounts[playlist.id] ?: 0,
                                    cover = playlistCovers[playlist.id].orEmpty(),
                                    onClick = {
                                        rememberQuery(q)
                                        onPlaylistClick(playlist)
                                    }
                                )
                            }
                        }
                    }
                    if (filter == SearchFilter.All && matches.albums.isNotEmpty()) {
                        item { SectionHeader("Albums") }
                        items(matches.albums, key = { "al-${it.id}" }) { album ->
                            AlbumRow(album = album) {
                                rememberQuery(q)
                                onAlbumClick(album)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// Pieces
// ---------------------------------------------------------------------------------

/** Horizontal glass pill for the filter row. */
@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val glass = LocalGlassColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent
            )
            .then(
                if (selected) Modifier
                else Modifier.border(1.dp, glass.borderTop, RoundedCornerShape(50))
            )
            // selectable (not just clickable) so TalkBack announces "selected".
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (selected) GlassTextPrimary else GlassTextSecondary,
            style = MaterialTheme.typography.labelMedium
        )
    }
}

/** Section header used between result groups; a TalkBack heading for jumping between groups. */
@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        color = GlassTextSecondary,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .semantics { heading() }
    )
}

/**
 * A song surfaced by its lyrics: title/artist, then the matched line as an italic
 * snippet with the query highlighted, plus a quick "+ Queue" button.
 */
@Composable
private fun LyricHitRow(
    hit: LyricHit,
    query: String,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onAddToQueue: () -> Unit
) {
    val track = hit.track
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 68.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(track = track, modifier = Modifier.size(48.dp), cornerRadius = 10.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.displayTitle,
                color = if (isCurrent) YtmAccent else GlassTextPrimary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.displayArtist,
                color = if (track.isUnknownArtist) YtmTertiaryText else GlassTextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Italic snippet with every query occurrence highlighted in the accent colour.
            Text(
                text = buildAnnotatedString {
                    val lower = hit.line.lowercase()
                    val needle = query.lowercase()
                    var start = 0
                    while (true) {
                        val index = lower.indexOf(needle, start)
                        if (index < 0) {
                            append(hit.line.substring(start))
                            break
                        }
                        append(hit.line.substring(start, index))
                        withStyle(SpanStyle(color = YtmAccent, fontWeight = FontWeight.SemiBold)) {
                            append(hit.line.substring(index, index + needle.length))
                        }
                        start = index + needle.length
                    }
                },
                color = GlassTextSecondary,
                fontSize = 12.sp,
                fontStyle = FontStyle.Italic,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onAddToQueue) {
            Icon(
                YtmIcons.QueueMusic,
                contentDescription = "Add ${track.displayTitle} to queue",
                tint = GlassTextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** Recent-search chips shown while the field is empty (tap to fill, ✕ to forget). */
@Composable
private fun RecentSearches(
    recents: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    if (recents.isEmpty()) return
    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader("Recent searches")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            recents.forEach { term ->
                RecentChip(term = term, onPick = { onPick(term) }, onRemove = { onRemove(term) })
            }
        }
    }
}

@Composable
private fun RecentChip(term: String, onPick: () -> Unit, onRemove: () -> Unit) {
    // The pill itself is not clickable: the label and the ✕ stay separate TalkBack
    // nodes (a merged clickable would swallow the remove action).
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = term,
            color = GlassTextPrimary,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            modifier = Modifier.clickable(onClick = onPick)
        )
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onRemove)
                .padding(4.dp)
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Remove \"$term\" from recent searches",
                tint = GlassTextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** "No results" state with a pointer to the In Lyrics chip. */
@Composable
private fun EmptyResults(query: String, hasLyricIndex: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(YtmIcons.MusicOff, contentDescription = null, tint = YtmTertiaryText, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text("No results for \"$query\"", color = YtmPrimaryText, style = MaterialTheme.typography.titleMedium)
        if (hasLyricIndex) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Try the “In Lyrics” filter — a line from the song may match.",
                color = YtmSecondaryText,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

// ---- Library rows (same shapes as the rest of the app) ---------------------------

@Composable
private fun ArtistRow(artist: Artist, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtistArtwork(artist = artist, modifier = Modifier.size(48.dp), radius = 24.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(artist.name, color = GlassTextPrimary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${pluralAlbums(artist.albums.size)} · ${pluralSongs(artist.tracks.size)}",
                color = GlassTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun PlaylistRow(playlist: PlaylistEntity, count: Int, cover: List<Track>, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlaylistCoverGrid(tracks = cover, modifier = Modifier.size(48.dp), cornerRadius = 8.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(playlist.name, color = GlassTextPrimary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pluralSongs(count), color = GlassTextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AlbumRow(album: Album, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArtwork(album = album, modifier = Modifier.size(56.dp), cornerRadius = 10.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(album.title, color = GlassTextPrimary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${album.artist} · ${pluralSongs(album.tracks.size)}",
                color = GlassTextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---- Recent-search persistence -----------------------------------------------------

/**
 * The Search tab's recent queries, in private SharedPreferences. A small object so
 * Settings → Privacy & about → "Clear recent searches" can wipe the same store.
 */
object SearchHistory {
    private const val PREFS = "smart_search"
    private const val KEY = "recent"
    private const val MAX = 8

    fun load(context: Context): List<String> {
        val raw = prefs(context).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = org.json.JSONArray(raw)
            (0 until array.length()).map { array.getString(it) }
        }.getOrDefault(emptyList())
    }

    /** Adds [value] to the front (deduped, capped at [MAX]) and persists the list. */
    fun remember(context: Context, current: List<String>, value: String): List<String> {
        if (value.isBlank()) return current
        val updated = (listOf(value) + current.filterNot { it.equals(value, ignoreCase = true) })
            .take(MAX)
        save(context, updated)
        return updated
    }

    fun remove(context: Context, current: List<String>, term: String): List<String> {
        val updated = current.filterNot { it == term }
        save(context, updated)
        return updated
    }

    /** Settings → "Clear recent searches". */
    fun clear(context: Context) = save(context, emptyList())

    private fun save(context: Context, recents: List<String>) {
        val json = runCatching { org.json.JSONArray(recents).toString() }.getOrDefault("[]")
        prefs(context).edit().putString(KEY, json).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
