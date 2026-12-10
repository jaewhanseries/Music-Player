package com.offlinemusic.player.ui.viewmodels

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.offlinemusic.player.data.db.LyricsEntity
import com.offlinemusic.player.data.lyrics.LyricLine
import com.offlinemusic.player.data.lyrics.LyricsLookup
import com.offlinemusic.player.data.lyrics.LyricsRepository
import com.offlinemusic.player.data.lyrics.parseLrc
import com.offlinemusic.player.data.lyrics.plainLines
import com.offlinemusic.player.data.model.Track
import com.offlinemusic.player.ui.UiMessage
import com.offlinemusic.player.ui.pluralSongs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What the lyrics screen shows for one song. */
data class LyricsUi(
    val trackId: Long,
    val syncedLines: List<LyricLine> = emptyList(),
    val plainLines: List<String> = emptyList(),
    val instrumental: Boolean = false,
    val notFound: Boolean = false,
    /** A lookup has happened for this song (whether or not anything was found). */
    val fetched: Boolean = false,
    val loading: Boolean = false
) {
    val hasSyncedLyrics: Boolean get() = syncedLines.isNotEmpty()
}

/** Progress of "Get lyrics for all songs". */
data class LyricsBatchState(val done: Int, val total: Int, val found: Int, val currentTitle: String)

/**
 * Lyrics for the current song and the whole-library lookup.
 *
 * Follows the player's [currentTrack]: the lyrics screen reads [currentLyrics], which is
 * re-queried from Room whenever the song changes, so lyrics found by the batch job or an
 * on-play lookup appear on their own. With [autoFetch] on, a song that starts without
 * cached lyrics is looked up in the background.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LyricsViewModel(
    application: Application,
    currentTrack: StateFlow<Track?>
) : AndroidViewModel(application) {

    private val repository = LyricsRepository(application)
    private val prefs = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 16)
    val messages: SharedFlow<UiMessage> = _messages

    private val _autoFetch = MutableStateFlow(prefs.getBoolean(KEY_AUTO_FETCH, true))
    /** Look lyrics up quietly when a song without lyrics starts playing. */
    val autoFetch: StateFlow<Boolean> = _autoFetch

    private val _wifiOnly = MutableStateFlow(prefs.getBoolean(KEY_WIFI_ONLY, true))
    /** Background lookups (on play, whole library) wait for an unmetered connection. */
    val wifiOnly: StateFlow<Boolean> = _wifiOnly

    private val loadingTrackId = MutableStateFlow<Long?>(null)
    private val inFlight = mutableSetOf<Long>()

    val currentLyrics: StateFlow<LyricsUi?> = currentTrack
        .flatMapLatest<Track?, LyricsUi?> { track ->
            if (track == null) {
                flowOf<LyricsUi?>(null)
            } else {
                // Lyrics are a bonus on top of playback: a database hiccup must never reach
                // the collectors (an uncaught exception there would crash the app) — it just
                // reads as "nothing yet".
                repository.observe(track.id)
                    .map<LyricsEntity?, LyricsUi?> { entity -> toUi(track.id, entity) }
                    .catch {
                        Log.w(TAG, "lyrics query failed", it)
                        emit(null)
                    }
            }
        }
        .combine(loadingTrackId) { ui, loadingId ->
            if (ui != null && ui.trackId == loadingId) ui.copy(loading = true) else ui
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _batch = MutableStateFlow<LyricsBatchState?>(null)
    val batch: StateFlow<LyricsBatchState?> = _batch
    private var batchJob: Job? = null

    init {
        viewModelScope.launch {
            currentTrack.collect { track ->
                if (track == null || !_autoFetch.value) return@collect
                val cached = try {
                    repository.cached(track.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Log.w(TAG, "lyrics cache check failed", e)
                    null
                }
                if (cached == null) fetch(track, userInitiated = false)
            }
        }
    }

    fun setAutoFetch(enabled: Boolean) {
        _autoFetch.value = enabled
        prefs.edit().putBoolean(KEY_AUTO_FETCH, enabled).apply()
    }

    fun setWifiOnly(enabled: Boolean) {
        _wifiOnly.value = enabled
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
    }

    /**
     * Cached lyric lines keyed by track id — the index the smart search's "In Lyrics"
     * filter matches phrases against. One Room read; the caller keeps the map for as
     * long as the search screen is up.
     */
    suspend fun searchIndex(): Map<Long, List<String>> = repository.cachedLinesById()

    /**
     * Settings → "Clear lyrics cache": forget every stored lookup. The open lyrics
     * screen reverts to "not looked up yet" (the Room observer re-emits) and the next
     * play looks the song up again if auto-fetch is on.
     */
    fun clearCache() {
        viewModelScope.launch { repository.clearCache() }
    }

    /**
     * Looks up lyrics for [track]. Explicit requests (lyrics screen buttons) use whatever
     * connection is available; background ones respect [wifiOnly] and stay silent.
     */
    fun fetch(track: Track, userInitiated: Boolean = true, force: Boolean = false) {
        if (!userInitiated && !isNetworkAllowed(requireUnmetered = _wifiOnly.value)) return
        if (userInitiated && !isOnline()) {
            _messages.tryEmit(UiMessage("You're offline — finding lyrics needs a connection once", isError = true))
            return
        }
        if (!inFlight.add(track.id)) return
        loadingTrackId.value = track.id
        viewModelScope.launch {
            try {
                val result = repository.getOrFetch(track, force)
                if (userInitiated && result.lookup is LyricsLookup.Unavailable) {
                    _messages.tryEmit(UiMessage("Couldn't reach the lyrics service — try again later", isError = true))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Throwable, not Exception: a lyrics problem of *any* kind (even a class-linking
                // error on an odd device) must never take the app or playback down with it.
                Log.w(TAG, "lyrics lookup failed", e)
                if (userInitiated) {
                    _messages.tryEmit(UiMessage("Couldn't load lyrics: ${e.message ?: "unknown error"}", isError = true))
                }
            } finally {
                inFlight.remove(track.id)
                if (loadingTrackId.value == track.id) loadingTrackId.value = null
            }
        }
    }

    /**
     * Looks up every song that hasn't been looked up yet, one request at a time. Safe to
     * re-run: songs already answered (found or not) are skipped, so a stopped job resumes.
     */
    fun startBatch(tracks: List<Track>) {
        if (_batch.value != null) return
        if (!isNetworkAllowed(requireUnmetered = true)) {
            _messages.tryEmit(
                UiMessage(
                    if (!isOnline()) "You're offline — connect to find lyrics" else "Lyrics downloads are set to Wi‑Fi only",
                    isError = true
                )
            )
            return
        }
        batchJob = viewModelScope.launch {
            var done = 0
            var found = 0
            var stopMessage: String? = null
            try {
                val lookedUp = try {
                    repository.lookedUpTrackIds().toSet()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Log.w(TAG, "lyrics batch: cache read failed", e)
                    emptySet()
                }
                val todo = tracks.filter { it.id !in lookedUp }
                if (todo.isEmpty()) {
                    _messages.tryEmit(UiMessage("Every song has already been looked up"))
                    return@launch
                }
                _batch.value = LyricsBatchState(done = 0, total = todo.size, found = 0, currentTitle = todo.first().title)
                for (track in todo) {
                    if (!isActive) break
                    _batch.value = LyricsBatchState(done = done, total = todo.size, found = found, currentTitle = track.title)
                    // An unexpected failure on one song must not take the whole batch (or app) down.
                    val lookup = try {
                        repository.getOrFetch(track).lookup
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        Log.w(TAG, "lyrics batch: lookup failed", e)
                        LyricsLookup.Unavailable(e.message ?: "error")
                    }
                    when (lookup) {
                        is LyricsLookup.Found -> found++
                        LyricsLookup.NotFound -> Unit
                        is LyricsLookup.Unavailable -> {
                            if (!isOnline()) {
                                stopMessage = "Connection lost — lyrics found for ${pluralSongs(found)}"
                                break
                            }
                            // Service busy: give it a moment before the next song.
                            delay(2_000)
                        }
                    }
                    done++
                    delay(BATCH_DELAY_MS)
                }
            } finally {
                _batch.value = null
                batchJob = null
                val text = stopMessage ?: when {
                    done == 0 -> null
                    isActive -> if (found == 0) "No lyrics found for ${pluralSongs(done)}" else "Lyrics found for ${pluralSongs(found)}"
                    else -> "Stopped — lyrics found for ${pluralSongs(found)}"
                }
                if (text != null) _messages.tryEmit(UiMessage(text, isError = stopMessage != null))
            }
        }
    }

    fun cancelBatch() {
        batchJob?.cancel()
    }

    // ---- network -----------------------------------------------------------------

    private fun isOnline(): Boolean = networkCapabilities() != null

    private fun isNetworkAllowed(requireUnmetered: Boolean): Boolean {
        if (networkCapabilities() == null) return false
        if (!requireUnmetered) return true
        return try {
            val manager = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
            manager == null || !manager.isActiveNetworkMetered
        } catch (e: Throwable) {
            Log.w(TAG, "metered state unavailable", e)
            false
        }
    }

    /** Capabilities of the current network, or null when there is no usable connection. */
    private fun networkCapabilities(): NetworkCapabilities? {
        return try {
            val manager = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
            val network = manager?.activeNetwork
            val capabilities = network?.let { manager.getNetworkCapabilities(it) }
            if (capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                capabilities
            } else {
                null
            }
        } catch (e: Throwable) {
            // OEM-specific ConnectivityManager quirks: treat as "no network" rather than crash.
            Log.w(TAG, "network state unavailable", e)
            null
        }
    }

    private fun toUi(trackId: Long, entity: LyricsEntity?): LyricsUi {
        if (entity == null) return LyricsUi(trackId = trackId)
        return LyricsUi(
            trackId = trackId,
            syncedLines = entity.syncedLyrics?.let { runCatching { parseLrc(it) }.getOrDefault(emptyList()) }.orEmpty(),
            plainLines = entity.plainLyrics?.let { plainLines(it) }.orEmpty(),
            instrumental = entity.instrumental,
            notFound = entity.notFound,
            fetched = true
        )
    }

    private companion object {
        const val TAG = "Lyrics"
        const val PREFS = "lyrics_settings"
        const val KEY_AUTO_FETCH = "auto_fetch"
        const val KEY_WIFI_ONLY = "wifi_only"
        /** LRCLIB asks for 200–500 ms between requests for library-wide scans. */
        const val BATCH_DELAY_MS = 350L
    }
}
