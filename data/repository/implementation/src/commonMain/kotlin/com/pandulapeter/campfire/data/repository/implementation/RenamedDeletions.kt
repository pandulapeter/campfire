/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist

/**
 * The deletions among these that name the song now called [newFileName], naming it by that. A deletion's [fileName] is
 * the song of that name at the time: the first one deleted from then on, or the library's own where none was.
 *
 * @param restoredId The deletion of the song, where it is one coming back, null for the library's own.
 */
internal fun List<RecentlyDeleted>.followingRename(fileName: String, newFileName: String, restoredId: String?): List<RecentlyDeleted> {
    val namesakes = filterIsInstance<RecentlyDeleted.Song>().filter { LibraryFiles.isSameLibraryName(it.song.fileName, fileName) }
    fun List<Setlist.Entry>.renamed() =
        map { if (LibraryFiles.isSameLibraryName(it.songFileName, fileName)) it.copy(songFileName = newFileName) else it }
    return mapNotNull { entry ->
        val named = namesakes.filter { it.deletedAt >= entry.deletedAt }.minByOrNull { it.deletedAt }
        val renamed = when {
            // Its own entries say where it stood, under the name it was deleted with.
            entry.id == restoredId || named?.id != restoredId -> entry
            entry is RecentlyDeleted.Setlist -> entry.copy(setlist = entry.setlist.copy(entries = entry.setlist.entries.renamed()))
            entry is RecentlyDeleted.Song -> entry.copy(song = entry.song.copy(setlists = entry.song.setlists.map { it.copy(entries = it.entries.renamed()) }))
            else -> entry
        }
        renamed.takeIf { it != entry }
    }
}

/**
 * The deleted songs among these with a place in the setlist now filed as [newFileName], naming it by that from [now] on,
 * or without the place where that is null: the setlist is gone for good. A place names the first setlist deleted under its
 * name since that was the setlist's, or the library's own where none was.
 *
 * @param deletionId The deletion of the setlist, where it is one coming back or going for good, null for the library's own.
 */
internal fun List<RecentlyDeleted>.followingSetlist(fileName: String, newFileName: String?, deletionId: String?, now: Long): List<RecentlyDeleted> {
    val namesakes = filterIsInstance<RecentlyDeleted.Setlist>().filter { LibraryFiles.isSameLibraryName(it.setlist.fileName, fileName) }
    return filterIsInstance<RecentlyDeleted.Song>().mapNotNull { entry ->
        val places = entry.song.setlists.mapNotNull { place ->
            val since = place.since ?: entry.deletedAt
            val named = namesakes.filter { it.deletedAt >= since }.minByOrNull { it.deletedAt }
            val isMoved = LibraryFiles.isSameLibraryName(place.setlistFileName, fileName) && named?.id == deletionId
            if (isMoved) newFileName?.let { place.copy(setlistFileName = it, since = now) } else place
        }
        entry.copy(song = entry.song.copy(setlists = places)).takeIf { it != entry }
    }
}
