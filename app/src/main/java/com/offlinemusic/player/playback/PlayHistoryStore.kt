package com.offlinemusic.player.playback

import android.content.Context
import com.offlinemusic.player.data.model.PlayHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

/**
 * Persists the [PlayHistory] (SharedPreferences `play_history`) and exposes it as a flow, so
 * Home's *Recently played* / *Most played* update the moment a song starts. [record] is called
 * by [PlayerManager] when a track really starts playing; the JSON is written on a background
 * thread (always the latest snapshot, so rapid skipping never interleaves).
 */
object PlayHistoryStore {
    private const val PREFS = "play_history"
    private const val KEY = "history"

    private val _history = MutableStateFlow(PlayHistory.EMPTY)
    val history: StateFlow<PlayHistory> = _history

    private var appContext: Context? = null
    private val io = Executors.newSingleThreadExecutor()

    fun init(context: Context) {
        appContext = context.applicationContext
        _history.value = runCatching {
            PlayHistory.decode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))
        }.getOrNull() ?: PlayHistory.EMPTY
    }

    fun record(trackId: Long) {
        _history.value = _history.value.recorded(trackId, System.currentTimeMillis())
        persist()
    }

    fun clear() {
        _history.value = PlayHistory.EMPTY
        persist()
    }

    private fun persist() {
        val context = appContext ?: return
        io.execute {
            val json = _history.value.encode()
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json).apply()
        }
    }
}
