package com.offlinemusic.player.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.offlinemusic.player.update.AppUpdate
import com.offlinemusic.player.update.UpdateApi
import com.offlinemusic.player.update.UpdateCheck
import com.offlinemusic.player.update.UpdatePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Asks GitHub once per app start whether a newer release exists (when "Check for updates" is
 * on). The card on Home shows [available]; "Later" hides that version until the next one.
 */
class AppUpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val _found = MutableStateFlow<AppUpdate?>(null)

    val checkEnabled: StateFlow<Boolean> = UpdatePrefs.checkEnabled

    /** A newer release the user has not tapped "Later" on. */
    val available: StateFlow<AppUpdate?> =
        combine(_found, UpdatePrefs.dismissedVersion) { found, dismissed -> found?.takeUnless { it.version == dismissed } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        UpdatePrefs.load(application)
        if (UpdatePrefs.checkEnabled.value) check()
    }

    fun check() {
        viewModelScope.launch {
            val latest = withContext(Dispatchers.IO) { runCatching { UpdateApi.fetchLatest() }.getOrNull() }
            val installed = installedVersion()
            _found.value = latest?.takeIf { UpdateCheck.isNewer(installed, it.version) }
        }
    }

    fun setCheckEnabled(enabled: Boolean) {
        UpdatePrefs.setCheckEnabled(getApplication(), enabled)
        if (enabled) check() else _found.value = null
    }

    fun dismiss(update: AppUpdate) {
        UpdatePrefs.dismiss(getApplication(), update.version)
    }

    /** "1.3.1 (build 63)" as Android reports the installed app. */
    private fun installedVersion(): String =
        runCatching { getApplication<Application>().packageManager.getPackageInfo(getApplication<Application>().packageName, 0).versionName }
            .getOrNull().orEmpty()
}
