package com.offlinemusic.player.ui.viewmodels

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.offlinemusic.player.data.db.AppDatabase
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.db.PlaylistSongCrossRef
import com.offlinemusic.player.data.db.TrackOverrideEntity
import com.offlinemusic.player.data.db.applyOverrides
import com.offlinemusic.player.data.model.Album
import com.offlinemusic.player.data.model.Artist
import com.offlinemusic.player.data.model.BackupPlaylist
import com.offlinemusic.player.data.model.BackupSong
import com.offlinemusic.player.data.model.DuplicateGroup
import com.offlinemusic.player.data.model.PlaylistBackup
import com.offlinemusic.player.data.model.findDuplicates
import com.offlinemusic.player.data.model.M3U
import com.offlinemusic.player.data.model.M3USong
import com.offlinemusic.player.data.model.PlaylistSort
import com.offlinemusic.player.data.model.SHORT_CLIP_MS
import com.offlinemusic.player.data.model.shortClipCount
import com.offlinemusic.player.data.model.withoutShortClips
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.repository.MusicRepository
import com.offlinemusic.player.data.repository.PlaylistRepository
import com.offlinemusic.player.download.DownloadPrefs
import com.offlinemusic.player.ui.UiMessage
import com.offlinemusic.player.ui.components.TrackArtworkCache
import com.offlinemusic.player.ui.pluralSongs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Sort order of the Library tab's Songs list; remembered across launches (see [LibraryViewModel.sortOption]). */
enum class SortOption(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    RECENTLY_ADDED("Recently Added")
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val musicRepository = MusicRepository(application)
    private val database = AppDatabase.create(application)
    val playlistRepository = PlaylistRepository(database)
    private val prefs = application.getSharedPreferences("library_prefs", Context.MODE_PRIVATE)

    /** The Library tab's sort, restored from the last launch; [setSortOption] persists it. */
    private val _sortOption = MutableStateFlow(
        SortOption.entries.firstOrNull { it.name == prefs.getString(KEY_SORT, null) } ?: SortOption.TITLE
    )
    val sortOption: StateFlow<SortOption> = _sortOption

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 16)
    /** Snackbar events ("Added 3 songs to Road trip", undo-able removals, errors). */
    val messages: SharedFlow<UiMessage> = _messages

    private val _tracks = MutableStateFlow<List<Track>>(emptyList())
    val tracks: StateFlow<List<Track>> = _tracks

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    /** The last scan, before the short-clip filter: what [publish] serves as [tracks]. */
    /** The MediaStore scan as read (file tags). */
    private var scannedRaw: List<Track> = emptyList()
    /** The same with the user's song-info edits applied — what every list shows. */
    private var scanned: List<Track> = emptyList()
    private var overrides: Map<Long, TrackOverrideEntity> = emptyMap()

    /** Settings → Library → Hide short clips: songs under [SHORT_CLIP_MS] leave the library. */
    private val _hideShortClips = MutableStateFlow(prefs.getBoolean(KEY_HIDE_SHORT_CLIPS, false))
    val hideShortClips: StateFlow<Boolean> = _hideShortClips

    /** Short clips in the current scan (shown in Settings whether or not they are hidden). */
    private val _shortClipCount = MutableStateFlow(0)
    val shortClipCount: StateFlow<Int> = _shortClipCount

    /** Serves [scanned] minus the short clips when the setting is on. */
    private fun publish() {
        val minMs = if (_hideShortClips.value) SHORT_CLIP_MS else 0L
        _shortClipCount.value = shortClipCount(scanned, SHORT_CLIP_MS) { it.durationMs }
        _tracks.value = withoutShortClips(scanned, minMs) { it.durationMs }
    }

    fun setHideShortClips(enabled: Boolean) {
        _hideShortClips.value = enabled
        prefs.edit().putBoolean(KEY_HIDE_SHORT_CLIPS, enabled).apply()
        publish()
        val n = _shortClipCount.value
        _messages.tryEmit(
            if (enabled) UiMessage("Short clips hidden ($n ${if (n == 1) "song" else "songs"} under 60 s)")
            else UiMessage("Short clips shown again")
        )
    }

    private var scanGeneration = 0

    /** All playlists, the built-in Favorites playlist always first, then most recently updated. */
    val playlists: StateFlow<List<PlaylistEntity>> =
        playlistRepository.observePlaylists()
            .map { list -> list.sortedByDescending { it.isFavorites } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The built-in Favorites playlist (null until it has been created / emitted). */
    val favorites: StateFlow<PlaylistEntity?> =
        playlists.map { list -> list.firstOrNull { it.isFavorites } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val crossRefs: StateFlow<List<PlaylistSongCrossRef>> =
        playlistRepository.observeAllCrossRefs()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** First 4 tracks of each playlist, for the 2x2 cover grid. */
    val playlistCovers: StateFlow<Map<Long, List<Track>>> =
        combine(tracks, crossRefs) { trackList, refs ->
            // Index once (O(n)) instead of `find` per reference (O(n*m)) — keeps large
            // libraries smooth whenever a playlist changes.
            val byId = trackList.associateBy { it.id }
            refs.groupBy { it.playlistId }
                .mapValues { (_, list) ->
                    list.sortedBy { it.position }
                        .mapNotNull { ref -> byId[ref.trackId] }
                        .take(4)
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * How many *user* playlists each track belongs to (trackId → count). Favorites is
     * deliberately excluded so liked songs don't all show a "1" badge in the picker and
     * the "Hide songs already in playlists" filter keeps meaning "other playlists".
     */
    val playlistTrackCounts: StateFlow<Map<Long, Int>> =
        combine(crossRefs, favorites) { refs, favoritesPlaylist ->
            val favoritesId = favoritesPlaylist?.id
            refs.asSequence()
                .filter { it.playlistId != favoritesId }
                .groupingBy { it.trackId }
                .eachCount()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** MediaStore ids of every song in Favorites — drives the ♥ state on rows and Now Playing. */
    val favoriteIds: StateFlow<Set<Long>> =
        combine(crossRefs, favorites) { refs, favoritesPlaylist ->
            val favoritesId = favoritesPlaylist?.id ?: return@combine emptySet()
            refs.asSequence().filter { it.playlistId == favoritesId }.map { it.trackId }.toSet()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init {
        // Make sure the Favorites playlist exists (idempotent; first launch after install
        // or after updating from a version without it).
        launchSafely { playlistRepository.ensureFavoritesPlaylist() }
    }

    /** Every album in the library, alphabetically; tracks inside each album in track order. */
    val albums: StateFlow<List<Album>> =
        tracks.map { list ->
            list.groupBy { it.albumId }
                .map { (id, tracks) -> Album.from(id, tracks) }
                .sortedBy { it.title.lowercase() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Every artist (by track artist tag), alphabetically, with that artist's albums. */
    val artists: StateFlow<List<Artist>> =
        tracks.map { list ->
            val byAlbum = list.groupBy { it.albumId }
            list.groupBy { it.artist }
                .map { (name, tracks) ->
                    val artistAlbums = tracks.map { it.albumId }.distinct()
                        .mapNotNull { albumId -> byAlbum[albumId]?.let { Album.from(albumId, it, name) } }
                        .sortedBy { it.title.lowercase() }
                    Artist(
                        name = name,
                        tracks = tracks.sortedWith(compareBy({ it.album.lowercase() }, { it.trackNumber }, { it.title.lowercase() })),
                        albums = artistAlbums
                    )
                }
                .sortedBy { it.name.lowercase() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
        prefs.edit().putString(KEY_SORT, option.name).apply()
    }

    /**
     * Songs of one playlist in its own order (empty while the library is still scanning):
     * A→Z by title or by artist when the playlist is set to that automatic order, otherwise
     * the stored custom (dragged) order.
     */
    fun playlistTracks(playlist: PlaylistEntity): List<Track> {
        val byId = tracks.value.associateBy { it.id }
        val list = crossRefs.value
            .filter { it.playlistId == playlist.id }
            .sortedBy { it.position }
            .mapNotNull { byId[it.trackId] }
        val order = playlist.sort.automaticOrder()
        return if (order != null) list.sortedWith(order) else list
    }

    fun setPlaylistSort(playlistId: Long, sort: PlaylistSort) {
        launchSafely { playlistRepository.setSortMode(playlistId, sort) }
    }

    /** Id → library row, handed to the repository so new songs land in their alphabetical slot. */
    private fun trackLookup(): (Long) -> Track? {
        val byId = tracks.value.associateBy { it.id }
        return { byId[it] }
    }

    fun playlistIdsForTrack(trackId: Long): Set<Long> =
        crossRefs.value.filter { it.trackId == trackId }.map { it.playlistId }.toSet()

    /**
     * Re-queries MediaStore. Overlapping scans are allowed; only the newest one may
     * publish, so a slow older scan can never overwrite fresher results.
     */
    fun refreshLibrary() {
        launchSafely { rescanNow() }
    }

    /** One scan, applied unless a newer one started meanwhile; suspends until it has run. */
    private suspend fun rescanNow() {
        val generation = ++scanGeneration
        _isScanning.value = true
        try {
            val result = musicRepository.loadTracks()
            val edits = runCatching { database.trackOverrideDao().getAllOnce() }.getOrDefault(emptyList())
            if (generation == scanGeneration) {
                // Tags may have been edited since: which files carry a picture is re-probed.
                TrackArtworkCache.clear()
                scannedRaw = result
                overrides = edits.associateBy { it.trackId }
                scanned = applyOverrides(result, edits, { it.id }, { it.title }, { it.artist }, { it.album }) { t, title, artist, album -> t.copy(title = title, artist = artist, album = album) }
                publish()
            }
        } finally {
            if (generation == scanGeneration) _isScanning.value = false
        }
    }

    /**
     * A download finished: re-read MediaStore so the new file is in every list, then put it in
     * the **Downloads** playlist (created on first use). The scanner can lag a little behind
     * the file, so the lookup is retried for a few seconds before giving up quietly — the
     * file is on the phone either way.
     */
    fun onDownloaded(mediaId: Long) {
        launchSafely {
            var found: Track? = null
            for (attempt in 0 until 8) {
                rescanNow()
                found = tracks.value.firstOrNull { it.id == mediaId }
                if (found != null) break
                delay(500)
            }
            val track = found ?: return@launchSafely
            playlistRepository.addSongToPlaylist(ensurePlaylistNamed(DownloadPrefs.DOWNLOADS_PLAYLIST), track.id, trackLookup())
        }
    }

    /** The id of the playlist called [name], created when it does not exist yet. */
    private suspend fun ensurePlaylistNamed(name: String): Long {
        playlists.value.firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { return it.id }
        return playlistRepository.createPlaylist(name)
    }

    fun createPlaylist(
        name: String,
        trackIds: List<Long> = emptyList(),
        onCreated: (Long) -> Unit = {}
    ) {
        val finalName = name.trim().ifBlank { "Untitled Playlist" }
        launchSafely {
            val id = playlistRepository.createPlaylist(finalName, trackIds, trackLookup())
            _messages.tryEmit(
                UiMessage(
                    if (trackIds.isEmpty()) "Playlist \"$finalName\" created"
                    else "Playlist \"$finalName\" created with ${pluralSongs(trackIds.size)}"
                )
            )
            onCreated(id)
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        val finalName = name.trim()
        if (finalName.isBlank()) return
        launchSafely {
            playlistRepository.renamePlaylist(id, finalName)
            _messages.tryEmit(UiMessage("Renamed to \"$finalName\""))
        }
    }

    fun deletePlaylist(id: Long, name: String) {
        launchSafely {
            playlistRepository.deletePlaylist(id)
            _messages.tryEmit(UiMessage("Playlist \"$name\" deleted"))
        }
    }

    fun addToPlaylist(playlistId: Long, playlistName: String, track: Track) {
        launchSafely {
            val already = playlistRepository.getTrackIdsOnce(playlistId).contains(track.id)
            if (already) {
                _messages.tryEmit(UiMessage("\"${track.title}\" is already in $playlistName"))
            } else {
                playlistRepository.addSongToPlaylist(playlistId, track.id, trackLookup())
                _messages.tryEmit(UiMessage("Added \"${track.title}\" to $playlistName"))
            }
        }
    }

    fun addTracksToPlaylist(playlistId: Long, playlistName: String, trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        launchSafely {
            val before = playlistRepository.getTrackIdsOnce(playlistId).size
            playlistRepository.addSongsToPlaylist(playlistId, trackIds, trackLookup())
            val added = playlistRepository.getTrackIdsOnce(playlistId).size - before
            _messages.tryEmit(
                UiMessage(
                    when {
                        added <= 0 -> "Those songs are already in $playlistName"
                        else -> "Added ${pluralSongs(added)} to $playlistName"
                    }
                )
            )
        }
    }

    /**
     * Adds [track] to Favorites or removes it. Adding shows a short confirmation; removing
     * offers Undo (restores the song at its previous position in Favorites).
     */
    fun toggleFavorite(track: Track) {
        val favoritesId = favorites.value?.id
        val previousPosition = crossRefs.value
            .firstOrNull { it.playlistId == favoritesId && it.trackId == track.id }
            ?.position
        launchSafely {
            val id = playlistRepository.ensureFavoritesPlaylist()
            if (playlistRepository.getTrackIdsOnce(id).contains(track.id)) {
                playlistRepository.removeSongFromPlaylist(id, track.id)
                _messages.tryEmit(
                    UiMessage(
                        text = "Removed \"${track.title}\" from Favorites",
                        actionLabel = "Undo",
                        onAction = {
                            launchSafely {
                                playlistRepository.addSongAt(id, track.id, previousPosition ?: Int.MAX_VALUE / 2)
                            }
                        }
                    )
                )
            } else {
                playlistRepository.addSongToPlaylist(id, track.id, trackLookup())
                _messages.tryEmit(UiMessage("Added \"${track.title}\" to Favorites"))
            }
        }
    }

    /** Persists the order chosen by dragging songs in a playlist. */
    fun reorderPlaylist(playlistId: Long, orderedTrackIds: List<Long>) {
        if (orderedTrackIds.size < 2) return
        launchSafely { playlistRepository.reorderPlaylist(playlistId, orderedTrackIds) }
    }

    /** Removes a song and offers Undo (restores it at its original position). */
    fun removeFromPlaylist(playlistId: Long, trackId: Long, playlistName: String, trackTitle: String) {
        val ref = crossRefs.value.firstOrNull { it.playlistId == playlistId && it.trackId == trackId }
        launchSafely {
            playlistRepository.removeSongFromPlaylist(playlistId, trackId)
            _messages.tryEmit(
                UiMessage(
                    text = "Removed \"$trackTitle\" from $playlistName",
                    actionLabel = "Undo",
                    onAction = {
                        launchSafely {
                            playlistRepository.addSongAt(playlistId, trackId, ref?.position ?: Int.MAX_VALUE / 2)
                        }
                    }
                )
            )
        }
    }

    // ---- Backup: export / import playlists as JSON (Settings → Library) -------------------

    /** Writes every playlist (Favorites first) to [uri], picked with the system save dialog. */
    fun exportPlaylists(uri: Uri) {
        launchSafely {
            val byId = tracks.value.associateBy { it.id }
            val refs = crossRefs.value
            val backup = playlists.value
                .sortedByDescending { it.isFavorites }
                .map { playlist ->
                    BackupPlaylist(
                        name = playlist.name,
                        favorites = playlist.isFavorites,
                        sort = playlist.sort,
                        songs = refs.filter { it.playlistId == playlist.id }
                            .sortedBy { it.position }
                            .mapNotNull { byId[it.trackId] }
                            .map { BackupSong(it.title, it.artist, it.album, it.durationMs, it.sizeBytes, it.folderPath) }
                    )
                }
            val json = PlaylistBackup.encode(backup)
            val written = runCatching {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } != null
            }.getOrDefault(false)
            _messages.tryEmit(
                if (written) UiMessage("Exported ${backup.size} ${if (backup.size == 1) "playlist" else "playlists"}")
                else UiMessage("Could not write the file", isError = true)
            )
        }
    }

    /**
     * Reads a Music export from [uri] and adds its playlists: Favorites merges into the
     * built-in one, a playlist with an existing name merges into that one, others are created.
     * Songs are matched against the files on this phone (see [PlaylistBackup.match]); songs
     * that are not here are counted and reported, never invented.
     */
    fun importPlaylists(uri: Uri) {
        launchSafely {
            val json = runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            val decoded = json?.let { PlaylistBackup.decode(it) }
            if (decoded == null) {
                _messages.tryEmit(UiMessage("That file is not a Music playlist export", isError = true))
                return@launchSafely
            }
            val library = tracks.value
            val byId = library.associateBy { it.id }
            var playlistsAdded = 0
            var songsAdded = 0
            var songsMissing = 0
            for (backup in decoded) {
                val targetId = if (backup.favorites) {
                    playlistRepository.ensureFavoritesPlaylist()
                } else {
                    val existing = playlists.value.firstOrNull { !it.isFavorites && it.name.equals(backup.name, ignoreCase = true) }
                    existing?.id ?: playlistRepository.createPlaylist(backup.name).also { playlistsAdded++ }
                }
                val matched = backup.songs.mapNotNull { song ->
                    PlaylistBackup.match(song, library, { it.title }, { it.artist }, { it.durationMs }, { it.sizeBytes })
                }
                songsMissing += backup.songs.size - matched.size
                val ids = matched.map { it.id }.distinct()
                if (ids.isNotEmpty()) {
                    val before = playlistRepository.getTrackIdsOnce(targetId).size
                    playlistRepository.addSongsToPlaylist(targetId, ids) { id -> byId[id] }
                    songsAdded += (playlistRepository.getTrackIdsOnce(targetId).size - before).coerceAtLeast(0)
                }
                if (!backup.favorites) playlistRepository.setSortMode(targetId, backup.sort)
            }
            val missingNote = if (songsMissing > 0) ", $songsMissing ${if (songsMissing == 1) "song" else "songs"} not on this phone" else ""
            _messages.tryEmit(
                UiMessage("Imported ${decoded.size} ${if (decoded.size == 1) "playlist" else "playlists"} · $songsAdded ${if (songsAdded == 1) "song" else "songs"} added$missingNote")
            )
        }
    }

    // ---- Backup: export / import playlists as .m3u (Settings → Library) -----------------

    /** Every playlist in one .m3u8 file — the format other music apps read (see [M3U.encode]). */
    fun exportM3u(uri: Uri) {
        launchSafely {
            val byId = tracks.value.associateBy { it.id }
            val refs = crossRefs.value
            val playlistsOut = playlists.value
                .sortedByDescending { it.isFavorites }
                .map { playlist ->
                    playlist.name to refs.filter { it.playlistId == playlist.id }
                        .sortedBy { it.position }
                        .mapNotNull { byId[it.trackId] }
                        .map { M3USong(it.dataPath, it.title, it.artist, if (it.durationMs > 0) (it.durationMs / 1000L).toInt() else null) }
                }
                .filter { it.second.isNotEmpty() }
            val text = M3U.encode(playlistsOut)
            val written = runCatching {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
            }.getOrDefault(false)
            _messages.tryEmit(
                if (written) UiMessage("Exported ${playlistsOut.size} ${if (playlistsOut.size == 1) "playlist" else "playlists"} as .m3u")
                else UiMessage("Could not write the file", isError = true)
            )
        }
    }

    /**
     * Reads .m3u / .m3u8 files from other players: each `#PLAYLIST:` section (or the whole
     * file when there is none) becomes a playlist, merged into a same-named one; songs are
     * matched against the files on this phone by path, file name and tags (see [M3U.match]).
     */
    fun importM3u(uri: Uri) {
        launchSafely {
            val text = runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                _messages.tryEmit(UiMessage("That file is empty or could not be read", isError = true))
                return@launchSafely
            }
            val fileName = displayNameOf(uri).substringBeforeLast('.', displayNameOf(uri))
            val decoded = M3U.decode(text, fileName.ifBlank { "Imported playlist" })
            if (decoded.isEmpty()) {
                _messages.tryEmit(UiMessage("No songs listed in that .m3u file", isError = true))
                return@launchSafely
            }
            val library = tracks.value
            val byId = library.associateBy { it.id }
            var playlistsAdded = 0
            var songsAdded = 0
            var songsMissing = 0
            for (entry in decoded) {
                val name = entry.name?.takeIf { it.isNotBlank() } ?: fileName.ifBlank { "Imported playlist" }
                val targetId = playlists.value.firstOrNull { !it.isFavorites && it.name.equals(name, ignoreCase = true) }?.id
                    ?: playlistRepository.createPlaylist(name).also { playlistsAdded++ }
                val matched = entry.songs.mapNotNull { song ->
                    M3U.match(song, library, { it.id }, { it.dataPath }, { it.title }, { it.artist }, { it.durationMs })
                }
                songsMissing += entry.songs.size - matched.size
                val ids = matched.map { it.id }.distinct()
                if (ids.isNotEmpty()) {
                    val before = playlistRepository.getTrackIdsOnce(targetId).size
                    playlistRepository.addSongsToPlaylist(targetId, ids) { id -> byId[id] }
                    songsAdded += (playlistRepository.getTrackIdsOnce(targetId).size - before).coerceAtLeast(0)
                }
            }
            val missingNote = if (songsMissing > 0) ", $songsMissing ${if (songsMissing == 1) "song" else "songs"} not on this phone" else ""
            _messages.tryEmit(
                UiMessage("Imported ${decoded.size} ${if (decoded.size == 1) "playlist" else "playlists"} · $songsAdded ${if (songsAdded == 1) "song" else "songs"} added$missingNote")
            )
        }
    }

    // ---- Song info edits (Song info → Edit); app-level, the audio file is never changed ----

    /** Whether the user has corrected this song's names in the app. */
    fun isOverridden(trackId: Long): Boolean = overrides.containsKey(trackId)

    /** The song as the file's own tags say (before any correction in the app); null when not in the library. */
    fun rawTrack(trackId: Long): Track? = scannedRaw.firstOrNull { it.id == trackId }

    /** Shows a message that did not originate in this ViewModel (e.g. the file-tag write flow). */
    fun notify(message: UiMessage) {
        _messages.tryEmit(message)
    }

    /** Saves the corrected names (blank fields keep the file's tag) and refreshes every list at once. */
    fun setTrackOverride(track: Track, title: String, artist: String, album: String) {
        launchSafely {
            val entity = TrackOverrideEntity(
                trackId = track.id,
                title = title.trim().ifBlank { null },
                artist = artist.trim().ifBlank { null },
                album = album.trim().ifBlank { null }
            )
            database.trackOverrideDao().upsert(entity)
            overrides = overrides + (track.id to entity)
            scanned = applyOverrides(scannedRaw, overrides.values, { it.id }, { it.title }, { it.artist }, { it.album }) { t, title, artist, album -> t.copy(title = title, artist = artist, album = album) }
            publish()
            _messages.tryEmit(UiMessage("Song info updated in Music (the file itself is unchanged)"))
        }
    }

    /** Back to the file's own tags. */
    fun clearTrackOverride(trackId: Long) {
        launchSafely {
            database.trackOverrideDao().delete(trackId)
            overrides = overrides - trackId
            scanned = applyOverrides(scannedRaw, overrides.values, { it.id }, { it.title }, { it.artist }, { it.album }) { t, title, artist, album -> t.copy(title = title, artist = artist, album = album) }
            publish()
            _messages.tryEmit(UiMessage("Using the file's own tags again"))
        }
    }

    private fun displayNameOf(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        val name = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        return name ?: uri.lastPathSegment ?: ""
    }

    // ---- Duplicate finder (Settings → Library) ------------------------------------------

    /** Groups of songs that exist twice or more; empty while the library is empty. */
    fun duplicateGroups(): List<DuplicateGroup<Track>> =
        findDuplicates(tracks.value, { it.title }, { it.artist }, { it.durationMs }, { it.sizeBytes })

    private fun launchSafely(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(UiMessage("Something went wrong: ${e.message ?: "unknown error"}", isError = true))
            }
        }
    }

    private companion object {
        const val KEY_SORT = "sort"
        const val KEY_HIDE_SHORT_CLIPS = "hide_short_clips"
    }
}
