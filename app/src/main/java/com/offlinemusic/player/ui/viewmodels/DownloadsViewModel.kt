package com.offlinemusic.player.ui.viewmodels

import android.app.Application
import android.net.ConnectivityManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.offlinemusic.player.download.CancelFlag
import com.offlinemusic.player.download.DownloadPrefs
import com.offlinemusic.player.download.DownloadRequest
import com.offlinemusic.player.download.DownloadResult
import com.offlinemusic.player.download.DownloadSupport
import com.offlinemusic.player.download.JamendoApi
import com.offlinemusic.player.download.JamendoSearch
import com.offlinemusic.player.download.JamendoTrack
import com.offlinemusic.player.download.SearchScope
import com.offlinemusic.player.download.SongDownloader
import com.offlinemusic.player.ui.UiMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * "Free music & downloads": Jamendo searches, link downloads and the list of downloads in
 * flight. Work runs in [viewModelScope], so it continues while the user moves between screens
 * (not after the app is killed). A finished download is handed to [LibraryViewModel], which
 * rescans MediaStore and files it under the Downloads playlist.
 */
class DownloadsViewModel(application: Application, private val library: LibraryViewModel) : AndroidViewModel(application) {

    enum class JobState { RUNNING, DONE, FAILED }

    /** One download as the UI shows it; [total] is -1 while the server has not said the size. */
    data class Job(
        val id: Long,
        val title: String,
        val received: Long,
        val total: Long,
        val state: JobState,
        val message: String? = null
    )

    data class SearchState(
        val query: String = "",
        val scope: SearchScope = SearchScope.TITLE,
        val loading: Boolean = false,
        val result: JamendoSearch? = null
    )

    private val _jobs = MutableStateFlow<List<Job>>(emptyList())
    val jobs: StateFlow<List<Job>> = _jobs

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiMessage> = _messages

    val clientId: StateFlow<String> = DownloadPrefs.clientId
    val mobileData: StateFlow<Boolean> = DownloadPrefs.mobileData

    private val flags = ConcurrentHashMap<Long, CancelFlag>()
    private var nextJobId = 1L
    private var searchGeneration = 0

    init {
        DownloadPrefs.load(application)
    }

    fun setClientId(clientId: String) {
        DownloadPrefs.setClientId(getApplication(), clientId)
        _search.value = SearchState()
    }

    fun setMobileData(allowed: Boolean) {
        DownloadPrefs.setMobileData(getApplication(), allowed)
    }

    /** Searches Jamendo; the newest search wins when several overlap. */
    fun search(query: String, scope: SearchScope) {
        val text = query.trim()
        if (text.isEmpty() || clientId.value.isBlank()) {
            _search.value = SearchState(scope = scope)
            return
        }
        _search.value = SearchState(query = text, scope = scope, loading = true)
        val generation = ++searchGeneration
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { JamendoApi.search(clientId.value, text, scope) }
            if (generation == searchGeneration) _search.value = SearchState(query = text, scope = scope, loading = false, result = result)
        }
    }

    /** Downloads a Jamendo result the artist allows; credit is written into the file's tags. */
    fun downloadJamendo(track: JamendoTrack) {
        if (!track.downloadAllowed || track.downloadUrl.isBlank()) return
        if (!allowedOnThisNetwork()) return
        start(
            title = track.title,
            request = DownloadRequest(
                url = track.downloadUrl,
                baseName = DownloadSupport.baseNameFor(track.title),
                extension = "mp3",
                folder = DownloadPrefs.JAMENDO_FOLDER,
                title = track.title,
                artist = track.artist.ifBlank { null },
                album = track.album.ifBlank { null },
                comment = DownloadSupport.creditComment(track)
            )
        )
    }

    /** Downloads a direct link (or the first link inside pasted / shared text). */
    fun downloadLink(text: String) {
        val link = DownloadSupport.firstUrlIn(text) ?: text.trim()
        if (!DownloadSupport.isHttpUrl(link)) {
            _messages.tryEmit(UiMessage("Paste a direct http(s) link to an audio file.", isError = true))
            return
        }
        if (!allowedOnThisNetwork()) return
        val nameFromLink = link.substringBefore('?').substringBefore('#').substringAfterLast('/').substringBeforeLast('.')
        val title = DownloadSupport.baseNameFor(nameFromLink)
        start(
            title = title,
            request = DownloadRequest(
                url = link,
                baseName = title,
                extension = DownloadSupport.audioExtensionOf(link),
                folder = DownloadPrefs.LINK_FOLDER
            )
        )
    }

    fun cancel(jobId: Long) {
        flags[jobId]?.cancel()
    }

    /** Removes a finished job from the list. */
    fun dismiss(jobId: Long) {
        _jobs.update { jobs -> jobs.filterNot { it.id == jobId } }
    }

    private fun allowedOnThisNetwork(): Boolean {
        val manager = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
        if (manager?.isActiveNetworkMetered == true && !mobileData.value) {
            _messages.tryEmit(UiMessage("Downloads are Wi‑Fi only. Allow mobile data under Free music settings."))
            return false
        }
        return true
    }

    private fun start(title: String, request: DownloadRequest) {
        val id = nextJobId++
        val flag = CancelFlag()
        flags[id] = flag
        _jobs.update { jobs -> listOf(Job(id, title, 0, -1, JobState.RUNNING)) + jobs }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                SongDownloader.download(getApplication(), request, flag) { received, total ->
                    _jobs.update { jobs -> jobs.map { if (it.id == id) it.copy(received = received, total = total) else it } }
                }
            }
            flags.remove(id)
            when (result) {
                is DownloadResult.Saved -> {
                    finish(id, JobState.DONE, null)
                    library.onDownloaded(result.mediaId)
                    _messages.tryEmit(UiMessage("Downloaded “$title” — in your library and in Downloads."))
                }
                is DownloadResult.Failed -> {
                    finish(id, JobState.FAILED, result.reason)
                    if (result.reason != SongDownloader.CANCELLED) _messages.tryEmit(UiMessage(result.reason, isError = true))
                }
            }
        }
    }

    /** Keeps the running jobs on top and the last few finished ones below. */
    private fun finish(id: Long, state: JobState, message: String?) {
        _jobs.update { jobs ->
            val updated = jobs.map { if (it.id == id) it.copy(state = state, message = message) else it }
            val finished = updated.filter { it.state != JobState.RUNNING }.takeLast(FINISHED_KEPT)
            updated.filter { it.state == JobState.RUNNING } + finished.reversed()
        }
    }

    private companion object {
        const val FINISHED_KEPT = 3
    }
}
