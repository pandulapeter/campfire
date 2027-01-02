/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.keepingSongs

/**
 * The deletions among these that name the song now called [newFileName], naming it by that. A deletion's [fileName] is
 * the song of that name at the time: the first one deleted from then on, or the library's own where none was.
 *
 * One that already names another song by [newFileName], a deleted one whose name was free, names only one of the two from
 * then on, since of two by one name nothing would tell which plays how: a song's own deletion keeps how that song was
 * played, and any other the song that has the name now.
 *
 * @param restoredId The deletion of the song, where it is one coming back, null for the library's own. It takes the name itself, so
 *   that a restore cut short after the file was written finds that file again instead of writing another beside it.
 */
internal fun List<RecentlyDeleted>.followingRename(fileName: String, newFileName: String, restoredId: String?): List<RecentlyDeleted> {
    val namesakes = filterIsInstance<RecentlyDeleted.Song>().filter { LibraryFiles.isSameLibraryName(it.song.fileName, fileName) }
    fun Setlist.Entry.names(name: String) = LibraryFiles.isSameLibraryName(songFileName, name)
    fun Setlist.Entry.isNamesake() = names(newFileName) && !names(fileName)
    fun List<Setlist.Entry>.renamed(isNamesakeKept: Boolean = false) = when {
        isNamesakeKept && any { it.isNamesake() } -> filterNot { it.names(fileName) }
        any { it.names(fileName) } -> filterNot { it.isNamesake() }.map { if (it.names(fileName)) it.copy(songFileName = newFileName) else it }
        else -> this
    }
    // The namesake leaves by way of the setlist, so that the breaks before it stay where they stood.
    fun Setlist.renamed() = keepingSongs { entry -> !entry.isNamesake() || entries.none { it.names(fileName) } }.let { it.copy(entries = it.entries.renamed()) }
    return mapNotNull { entry ->
        val named = namesakes.filter { it.deletedAt >= entry.deletedAt }.minByOrNull { it.deletedAt }
        val renamed = when {
            entry.id == restoredId && entry is RecentlyDeleted.Song -> entry.copy(
                song = entry.song.copy(fileName = newFileName, setlists = entry.song.setlists.map { it.copy(entries = it.entries.renamed()) }),
            )
            named?.id != restoredId -> entry
            entry is RecentlyDeleted.Setlist -> entry.copy(setlist = entry.setlist.renamed())
            entry is RecentlyDeleted.Song -> {
                val isItsName = LibraryFiles.isSameLibraryName(entry.song.fileName, newFileName)
                entry.copy(song = entry.song.copy(setlists = entry.song.setlists.map { it.copy(entries = it.entries.renamed(isNamesakeKept = isItsName)) }))
            }
            else -> entry
        }
        renamed.takeIf { it != entry }
    }
}

/**
 * The deleted setlists among these, or of [ids] alone, whose entry of the library's own song [songFileName] [transform]
 * changes, as it leaves them. As with [followingRename], one names a deleted song of that name where there is one since.
 */
internal fun List<RecentlyDeleted>.withEntriesUpdated(songFileName: String, ids: Set<String>?, transform: (Setlist.Entry) -> Setlist.Entry): List<RecentlyDeleted.Setlist> {
    val lastNamesake = filterIsInstance<RecentlyDeleted.Song>().filter { LibraryFiles.isSameLibraryName(it.song.fileName, songFileName) }.maxOfOrNull { it.deletedAt }
    return filterIsInstance<RecentlyDeleted.Setlist>()
        .filter { (ids == null || it.id in ids) && (lastNamesake == null || it.deletedAt > lastNamesake) }
        .mapNotNull { entry ->
            val entries = entry.setlist.entries.map { if (LibraryFiles.isSameLibraryName(it.songFileName, songFileName)) transform(it) else it }
            entry.copy(setlist = entry.setlist.copy(entries = entries)).takeIf { it != entry }
        }
}

/**
 * The deleted songs among these with a place in the setlist now filed as [newFileName], naming it by that from [now] on,
 * or without the place where that is null: the setlist is gone for good. A place names the first setlist deleted under its
 * name since that was the setlist's, or the library's own where none was. One of the library's own by [newFileName] is of a
 * setlist that a sync run took, since the name was free, and goes too.
 *
 * @param deletionId The deletion of the setlist, where it is one coming back or going for good, null for the library's own.
 */
internal fun List<RecentlyDeleted>.followingSetlist(fileName: String, newFileName: String?, deletionId: String?, now: Long): List<RecentlyDeleted> =
    filterIsInstance<RecentlyDeleted.Song>().mapNotNull { entry ->
        val places = entry.song.setlists.mapNotNull { place ->
            fun isNamed(name: String) = LibraryFiles.isSameLibraryName(place.setlistFileName, name)
            when {
                isNamed(fileName) && deletionOf(place, entry)?.id == deletionId -> newFileName?.let { place.copy(setlistFileName = it, since = now) }
                deletionId == null && newFileName != null && isNamed(newFileName) && !isNamed(fileName) && deletionOf(place, entry) == null -> null
                else -> place
            }
        }
        entry.copy(song = entry.song.copy(setlists = places)).takeIf { it != entry }
    }

/**
 * The deleted songs that [place] of [restoredId] names beside it, with what each keeps of that setlist's entries as
 * [transform] leaves it. Where the restored song stood to one that the place does not name, nothing says.
 */
internal fun List<RecentlyDeleted>.withPlacesUpdated(
    place: DeletedSong.Place,
    restoredId: String,
    transform: (List<Setlist.Entry>) -> List<Setlist.Entry>?,
): List<RecentlyDeleted> {
    val songs = filterIsInstance<RecentlyDeleted.Song>()
    val restored = songs.firstOrNull { it.id == restoredId } ?: return emptyList()
    val deletionId = deletionOf(place, restored)?.id
    val beside = place.entries.mapNotNullTo(mutableSetOf()) { named ->
        songs.filter { it.deletedAt >= restored.deletedAt && LibraryFiles.isSameLibraryName(it.song.fileName, named.songFileName) }.minByOrNull { it.deletedAt }?.id
    }
    return songs.filter { it.id != restoredId && it.id in beside }.mapNotNull { entry ->
        val places = entry.song.setlists.map { other ->
            val isSameSetlist = LibraryFiles.isSameLibraryName(other.setlistFileName, place.setlistFileName) && deletionOf(other, entry)?.id == deletionId
            if (isSameSetlist) transform(other.entries)?.let { other.copy(entries = it) } ?: other else other
        }
        entry.copy(song = entry.song.copy(setlists = places)).takeIf { it != entry }
    }
}

/** The deletion of the setlist that [place] of [song] is in: the first under its name since that was the setlist's, null for the library's own. */
private fun List<RecentlyDeleted>.deletionOf(place: DeletedSong.Place, song: RecentlyDeleted.Song): RecentlyDeleted.Setlist? {
    val since = place.since ?: song.deletedAt
    return filterIsInstance<RecentlyDeleted.Setlist>()
        .filter { it.deletedAt >= since && LibraryFiles.isSameLibraryName(it.setlist.fileName, place.setlistFileName) }
        .minByOrNull { it.deletedAt }
}
