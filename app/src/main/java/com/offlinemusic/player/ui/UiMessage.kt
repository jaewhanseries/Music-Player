package com.offlinemusic.player.ui

/**
 * One-shot message shown to the user as a Material 3 snackbar.
 *
 * ViewModels expose these through a [kotlinx.coroutines.flow.SharedFlow] instead of
 * holding Android UI objects, so nothing leaks and the UI layer decides how to render.
 * An optional [actionLabel] / [onAction] pair (e.g. "Undo") turns the snackbar into a
 * lightweight confirmation with revert.
 */
data class UiMessage(
    val text: String,
    val isError: Boolean = false,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

/** "1 song" / "3 songs" helper for user-facing copy. */
internal fun pluralSongs(count: Int): String = if (count == 1) "$count song" else "$count songs"

internal fun pluralAlbums(count: Int): String = if (count == 1) "$count album" else "$count albums"

internal fun pluralArtists(count: Int): String = if (count == 1) "$count artist" else "$count artists"

internal fun pluralFolders(count: Int): String = if (count == 1) "$count folder" else "$count folders"
