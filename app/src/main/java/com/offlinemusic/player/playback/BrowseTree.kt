package com.offlinemusic.player.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.ControllerInfo
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.CallbackToFutureAdapter
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.offlinemusic.player.data.db.AppDatabase
import com.offlinemusic.player.data.db.PlaylistEntity
import com.offlinemusic.player.data.model.Album
import com.offlinemusic.player.data.model.Artist
import com.offlinemusic.player.data.model.Folder
import com.offlinemusic.player.data.model.PlaylistSort
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.data.model.folderName
import com.offlinemusic.player.data.repository.MusicRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Browse tree for external browsers (Android Auto, Wear OS, other media apps) — the same
 * library the app shows, as a `MediaLibraryService` tree:
 *
 *     root ── Songs (every song) · Albums ── album/<id> ── songs · Artists ── artist/<name> ── songs
 *           · Playlists ── playlist/<id> ── songs · Folders ── folder/<path> ── songs
 *
 * Every container is also playable: [onSetMediaItems] expands it into its songs, so tapping an
 * album in a car starts the album. Songs keep the plain MediaStore id as `mediaId` — the same
 * ids the app's own queue uses — so whatever started playback, the mini-player and Now Playing
 * resolve it. Queries run on a background dispatcher and come back as Guava futures; the
 * MediaStore scan is cached for 30 s so browsing a tree does not rescan per tap.
 */
// Media3 marks parts of the session API @UnstableApi; opting in silences lint's UnsafeOptInUsageError.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class BrowseTree(context: Context) : MediaLibrarySession.Callback {

    private val appContext = context.applicationContext
    private val repository = MusicRepository(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var cachedTracks: List<Track>? = null
    private var cachedAtMs = 0L

    fun close() = scope.cancel()

    // ---- Library queries (background) -------------------------------------------------

    private suspend fun tracks(): List<Track> {
        val cached = cachedTracks
        if (cached != null && System.currentTimeMillis() - cachedAtMs < CACHE_MS) return cached
        return repository.loadTracks().also {
            cachedTracks = it
            cachedAtMs = System.currentTimeMillis()
        }
    }

    private fun albums(tracks: List<Track>): List<Album> =
        tracks.groupBy { it.albumId }.map { (id, list) -> Album.from(id, list) }.sortedBy { it.title.lowercase() }

    private fun artists(tracks: List<Track>): List<Artist> =
        tracks.groupBy { it.artist }
            .map { (name, list) ->
                Artist(
                    name = name,
                    tracks = list,
                    albums = list.groupBy { it.albumId }.map { (id, songs) -> Album.from(id, songs) }.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }

    private fun folders(tracks: List<Track>): List<Folder> = Folder.from(tracks)

    /** Songs of one playlist in stored order; empty for an unknown id. */
    private suspend fun playlistTracks(playlistId: Long, tracks: List<Track>): List<Track> {
        val byId = tracks.associateBy { it.id }
        val ids = runCatching { AppDatabase.create(appContext).playlistDao().getTrackIdsOnce(playlistId) }.getOrDefault(emptyList())
        return ids.mapNotNull { byId[it] }
    }

    private fun allTracksSorted(tracks: List<Track>): List<Track> = tracks.sortedWith(PlaylistSort.byTitle())

    /** Children of a container id, in tree order. */
    private suspend fun childrenOf(parentId: String): List<MediaItem>? = when {
        parentId == ROOT -> listOf(
            container("songs", "Songs", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, null, null),
            container("albums", "Albums", MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS, null, null),
            container("artists", "Artists", MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS, null, null),
            container("playlists", "Playlists", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS, null, null),
            container("folders", "Folders", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, null, null)
        )
        parentId == "songs" -> allTracksSorted(tracks()).map(::songItem)
        parentId == "albums" -> albums(tracks()).map { albumItem(it) }
        parentId == "artists" -> artists(tracks()).map { artistItem(it) }
        parentId == "folders" -> folders(tracks()).map { folderItem(it) }
        parentId == "playlists" -> playlists().map { playlistItem(it) }
        parentId.startsWith("album/") -> tracks().filter { it.albumId == parentId.removePrefix("album/").toLongOrNull() }
            .sortedWith(compareBy({ it.trackNumber }, { it.title.lowercase() })).map(::songItem)
        parentId.startsWith("artist/") -> tracks().filter { it.artist == parentId.removePrefix("artist/") }
            .sortedWith(compareBy({ it.album.lowercase() }, { it.trackNumber })).map(::songItem)
        parentId.startsWith("playlist/") -> playlistTracks(parentId.removePrefix("playlist/").toLongOrNull() ?: -1L, tracks()).map(::songItem)
        parentId.startsWith("folder/") -> tracks().filter { it.folderPath == parentId.removePrefix("folder/") }
            .sortedWith(PlaylistSort.byTitle()).map(::songItem)
        else -> null
    }

    private suspend fun playlists() = runCatching { AppDatabase.create(appContext).playlistDao().getAllOnce() }.getOrDefault(emptyList())

    /** The one item an id stands for (songs and containers alike), or null. */
    private suspend fun itemFor(mediaId: String): MediaItem? {
        mediaId.toLongOrNull()?.let { id -> return tracks().find { it.id == id }?.let(::songItem) }
        return when {
            mediaId == ROOT -> rootItem()
            mediaId == "songs" || mediaId == "albums" || mediaId == "artists" || mediaId == "playlists" || mediaId == "folders" ->
                childrenOf(ROOT)?.find { it.mediaId == mediaId }
            mediaId.startsWith("album/") -> albums(tracks()).find { "album/${it.id}" == mediaId }?.let { albumItem(it) }
            mediaId.startsWith("artist/") -> artists(tracks()).find { "artist/${it.name}" == mediaId }?.let { artistItem(it) }
            mediaId.startsWith("playlist/") -> playlists().find { "playlist/${it.id}" == mediaId }?.let { playlistItem(it) }
            mediaId.startsWith("folder/") -> folders(tracks()).find { "folder/${it.path}" == mediaId }?.let { folderItem(it) }
            else -> null
        }
    }

    /** What [onAddMediaItems] / [onSetMediaItems] should queue for an id: the song, or a container's songs. */
    private suspend fun playableFor(mediaId: String): List<MediaItem> {
        mediaId.toLongOrNull()?.let { id -> return tracks().find { it.id == id }?.let { listOf(songItem(it)) } ?: emptyList() }
        val children = childrenOf(mediaId) ?: return emptyList()
        return if (children.all { it.mediaMetadata.isPlayable == true && it.mediaMetadata.isBrowsable != true }) children else emptyList()
    }

    // ---- MediaLibrarySession.Callback ------------------------------------------------

    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: ControllerInfo,
        params: androidx.media3.session.LibraryParams?
    ): ListenableFuture<LibraryResult<MediaItem>> =
        Futures.immediateFuture(LibraryResult.ofItem(rootItem(), params))

    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: androidx.media3.session.LibraryParams?
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        // We always return the whole level at once, so later pages are empty.
        if (page > 0) return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of<MediaItem>(), params))
        return listFuture(params) { childrenOf(parentId) }
    }

    override fun onGetItem(
        session: MediaLibrarySession,
        browser: ControllerInfo,
        mediaId: String
    ): ListenableFuture<LibraryResult<MediaItem>> = CallbackToFutureAdapter.getFuture { completer ->
        scope.launch {
            val item = runCatching { itemFor(mediaId) }.getOrNull()
            completer.set(if (item != null) LibraryResult.ofItem(item, null) else LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
        }
        "BrowseTree.getItem"
    }

    override fun onSearch(
        session: MediaLibrarySession,
        browser: ControllerInfo,
        query: String,
        params: androidx.media3.session.LibraryParams?
    ): ListenableFuture<LibraryResult<Void>> = Futures.immediateFuture(LibraryResult.ofVoid(params))

    override fun onGetSearchResult(
        session: MediaLibrarySession,
        browser: ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: androidx.media3.session.LibraryParams?
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        if (page > 0) return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of<MediaItem>(), params))
        val needle = PlaylistSort.titleKey(query.trim())
        return listFuture(params) {
            if (needle.isEmpty()) {
                emptyList()
            } else {
                val tracks = tracks()
                val matchedAlbums = albums(tracks).filter { PlaylistSort.titleKey(it.title).contains(needle) }.map { albumItem(it) }
                val matchedSongs = allTracksSorted(tracks)
                    .filter { PlaylistSort.titleKey(it.title).contains(needle) || PlaylistSort.titleKey(it.artist).contains(needle) }
                    .map(::songItem)
                matchedAlbums + matchedSongs
            }
        }
    }

    /** Controllers send items without their URI (Media3 strips it); put it back by mediaId. */
    override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: ControllerInfo,
        mediaItems: List<MediaItem>
    ): ListenableFuture<List<MediaItem>> = CallbackToFutureAdapter.getFuture { completer ->
        scope.launch {
            val resolved = mediaItems.flatMap { runCatching { playableFor(it.mediaId) }.getOrDefault(emptyList()) }
            completer.set(resolved)
        }
        "BrowseTree.addMediaItems"
    }

    /** A container becomes its songs (from the first one); songs keep the requested start. */
    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: ControllerInfo,
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = CallbackToFutureAdapter.getFuture { completer ->
        scope.launch {
            val expanded = runCatching {
                if (mediaItems.size == 1 && mediaItems[0].mediaId.toLongOrNull() == null) {
                    val songs = playableFor(mediaItems[0].mediaId)
                    // Only a container we know expands; an unknown id falls through as-is.
                    if (songs.size > 1) {
                        MediaSession.MediaItemsWithStartPosition(ImmutableList.copyOf(songs), 0, C.TIME_UNSET)
                    } else {
                        MediaSession.MediaItemsWithStartPosition(ImmutableList.copyOf(mediaItems), startIndex, startPositionMs)
                    }
                } else {
                    MediaSession.MediaItemsWithStartPosition(ImmutableList.copyOf(mediaItems), startIndex, startPositionMs)
                }
            }.getOrNull() ?: MediaSession.MediaItemsWithStartPosition(ImmutableList.copyOf(mediaItems), startIndex, startPositionMs)
            completer.set(expanded)
        }
        "BrowseTree.setMediaItems"
    }

    // ---- Item builders ----------------------------------------------------------------

    private fun <T> listFuture(
        params: androidx.media3.session.LibraryParams?,
        block: suspend () -> List<MediaItem>?
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = CallbackToFutureAdapter.getFuture { completer ->
        scope.launch {
            val children = runCatching { block() }.getOrNull()
            completer.set(
                if (children == null) LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                else LibraryResult.ofItemList(ImmutableList.copyOf(children), params)
            )
        }
        "BrowseTree.children"
    }

    private fun rootItem(): MediaItem = MediaItem.Builder()
        .setMediaId(ROOT)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle("Music")
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                .build()
        )
        .build()

    private fun container(id: String, title: String, mediaType: Int, subtitle: String?, artwork: Uri?): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(subtitle)
                    .setArtworkUri(artwork)
                    .setIsBrowsable(true)
                    .setIsPlayable(true)
                    .setMediaType(mediaType)
                    .build()
            )
            .build()

    /** Same item the app queues (URI + tags + plain id), flagged as a playable leaf. */
    private fun songItem(track: Track): MediaItem {
        val base = track.toMediaItem()
        return base.buildUpon()
            .setMediaMetadata(
                base.mediaMetadata.buildUpon()
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .build()
            )
            .build()
    }

    private fun albumItem(album: Album): MediaItem {
        val cover = album.coverTrack
        val art = cover?.let { it.artworkUri.takeIf { u -> u != Uri.EMPTY } ?: it.albumArtworkUri.takeIf { u -> u != Uri.EMPTY } }
        return container("album/${album.id}", album.title, MediaMetadata.MEDIA_TYPE_ALBUM, album.artist, art)
    }

    private fun artistItem(artist: Artist): MediaItem {
        val cover = artist.coverTrack
        val art = cover?.let { it.artworkUri.takeIf { u -> u != Uri.EMPTY } ?: it.albumArtworkUri.takeIf { u -> u != Uri.EMPTY } }
        val count = if (artist.tracks.size == 1) "1 song" else "${artist.tracks.size} songs"
        return container("artist/${artist.name}", artist.name, MediaMetadata.MEDIA_TYPE_ARTIST, count, art)
    }

    private fun playlistItem(playlist: PlaylistEntity): MediaItem =
        container("playlist/${playlist.id}", playlist.name, MediaMetadata.MEDIA_TYPE_PLAYLIST, null, null)

    private fun folderItem(folder: Folder): MediaItem {
        val art = folder.coverTrack?.let { it.artworkUri.takeIf { u -> u != Uri.EMPTY } }
        return container("folder/${folder.path}", folderName(folder.path), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, folder.displayPath, art)
    }

    private companion object {
        const val ROOT = "root"
        const val CACHE_MS = 30_000L
    }
}
