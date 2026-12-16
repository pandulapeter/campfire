/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import kotlin.time.Duration.Companion.seconds

/**
 * What an import opens once it is over, see [itemToOpen].
 */
sealed interface LibraryItemToOpen {

    /** The library's own song, by its file name, opened on its details screen. */
    data class Song(val fileName: String) : LibraryItemToOpen

    /**
     * The library's own setlist, by its file name, opened and scrolled to on the setlists screen.
     *
     * @param isArchived What the import knows of the setlist, which the lists of the view model may not hold yet.
     */
    data class Setlist(val fileName: String, val isArchived: Boolean) : LibraryItemToOpen
}

/**
 * What an import of [plan] that ended in [result] opens: the one song or setlist the library already held as it is
 * ([opensLibraryItem]), the one setlist it brought ([loneSetlist]), or the one song asked for ([songToOpen]).
 *
 * @param isLeft Whether the import screen was left while the import was written, a choice not to be taken to its setlist.
 */
internal fun itemToOpen(
    plan: ImportPlan,
    result: ImportResult,
    request: ImportRequest,
    opensLibraryItem: Boolean,
    isLeft: Boolean,
): LibraryItemToOpen? {
    val setlist = when {
        result.isFailed || request.isDemoLibrary -> null
        opensLibraryItem -> plan.librarySetlist?.let { LibraryItemToOpen.Setlist(it.fileName, it.setlist.isArchived) }
        isLeft -> null
        else -> plan.loneSetlist?.let { entry ->
            // Under the name the result tells, or in the library as it is while some of its songs were not; null where it was left out.
            val fileName = result.importedSetlistFileNames.singleOrNull() ?: entry.fileName.takeIf { entry.status == ImportPlan.Status.IDENTICAL }
            fileName?.let { LibraryItemToOpen.Setlist(it, entry.setlist.isArchived) }
        }
    }
    return setlist ?: songToOpen(
        plan = plan,
        result = result,
        shouldOpenSong = request.shouldOpenSong || request.isNewSongFromText || opensLibraryItem,
        isConvertedSongOpened = request.isNewSongFromText || opensLibraryItem,
    )?.let(LibraryItemToOpen::Song)
}

/**
 * The one setlist the batch is: whatever songs came with it are its own. One beside songs it does not name is a library's
 * only setlist rather than what was imported.
 */
private val ImportPlan.loneSetlist
    get() = setlists.singleOrNull()?.takeIf { entry ->
        val named = entry.setlist.entries.mapTo(mutableSetOf()) { LibraryFiles.identityKey(it.songFileName) }
        songs.all { song -> song.sourceFileName?.let(LibraryFiles::identityKey) in named }
    }

/**
 * How long the song an import wrote is waited for in the library lookup before it is opened (or its preview becomes its
 * screen); one synced away meanwhile is never opened out of nowhere much later.
 */
internal val SONG_LOOKUP_TIMEOUT = 10.seconds
