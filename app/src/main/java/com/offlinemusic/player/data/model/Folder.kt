package com.offlinemusic.player.data.model

import android.net.Uri

/**
 * One folder — the directory its files live in (MediaStore `DATA`'s parent path, see
 * [Track.folderPath]) — and the songs inside it. Derived from the scanned tracks, no Room
 * table needed, like [Album]. Folders are flat (leaf directories), so
 * "Music/Rock/Album" and "Music/Jazz" are two sibling entries.
 */
data class Folder(
    val path: String,
    /** The folder's songs, already in title order. */
    val tracks: List<Track>
) {
    /** Leaf directory name; [UNKNOWN_NAME] when MediaStore gave no path. */
    val name: String get() = folderName(path)

    /** Path without the storage root — "Music/The Weeknd/After Hours"; empty for the root itself. */
    val displayPath: String get() = displayPath(path)

    /** The folders above this one — "Music/The Weeknd" — so a row can show it under the name. */
    val parentPath: String get() = displayPath.substringBeforeLast('/', "")

    val durationMs: Long get() = tracks.sumOf { it.durationMs }

    /** A track to take cover art from (prefers one that actually has art); null when empty. */
    val coverTrack: Track? get() = tracks.firstOrNull { it.artworkUri != Uri.EMPTY } ?: tracks.firstOrNull()

    companion object {
        const val UNKNOWN_NAME = "Unknown folder"

        /** Groups every track by its folder; folders A→Z, songs by title. */
        fun from(tracks: List<Track>): List<Folder> =
            groupByFolder(tracks) { it.folderPath }
                .map { (path, songs) -> Folder(path, songs.sortedWith(PlaylistSort.byTitle())) }
    }
}

/**
 * Leaf name of a directory path. The internal storage root ("/storage/emulated/0") reads as
 * "Internal storage"; an empty path (no MediaStore path) reads as [Folder.UNKNOWN_NAME].
 */
fun folderName(path: String): String {
    val leaf = path.trimEnd('/').substringAfterLast('/')
    return when {
        leaf.isEmpty() -> Folder.UNKNOWN_NAME
        leaf == "0" && path.startsWith("/storage/emulated/") -> "Internal storage"
        else -> leaf
    }
}

/**
 * Drops the storage prefix so the path is short enough for a list row:
 * "/storage/emulated/0/Music/Rock" → "Music/Rock", "/storage/1234-5678/Music" → "Music".
 * Empty for a storage root, so the UI can hide the line.
 */
fun displayPath(path: String): String {
    val trimmed = path.trimEnd('/')
    val belowRoot = when {
        // "/storage/emulated/0/Music" → body "0/Music" → "Music"; body "0" (the root) → nothing.
        trimmed.startsWith("/storage/emulated/") -> trimmed.removePrefix("/storage/emulated/")
        trimmed.startsWith("/storage/") -> trimmed.removePrefix("/storage/")
        trimmed.startsWith("/sdcard/") -> return trimmed.removePrefix("/sdcard/")
        else -> return trimmed.trimStart('/')
    }
    return if ('/' in belowRoot) belowRoot.substringAfter('/') else ""
}

/**
 * Groups [items] by folder path, preserving each item's input order inside its folder.
 * Folders sort A→Z by [folderName] (case-insensitive); the path-less "" group goes last so
 * "Unknown folder" never sits on top of the list. Pure — unit-tested on plain strings.
 */
fun <T> groupByFolder(items: List<T>, pathOf: (T) -> String): List<Pair<String, List<T>>> {
    val byPath = LinkedHashMap<String, MutableList<T>>()
    for (item in items) {
        byPath.getOrPut(pathOf(item)) { mutableListOf() }.add(item)
    }
    return byPath.entries
        .sortedWith(
            compareBy(
                { it.key.isEmpty() },
                { PlaylistSort.titleKey(folderName(it.key)) }
            )
        )
        .map { it.key to it.value.toList() }
}
