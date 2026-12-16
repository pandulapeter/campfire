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
import kotlin.time.Duration.Companion.seconds

/**
 * What an import opens once it is over, see [itemToOpen].
 */
sealed interface LibraryItemToOpen {

    /** The library's own song, by its file name, opened on its details screen. */
    data class Song(val fileName: String) : LibraryItemToOpen

    /** The library's own setlist, by its file name, scrolled to on the setlists screen. */
    data class Setlist(val fileName: String) : LibraryItemToOpen
}

/**
 * What an import of [plan] that ended in [result] opens: the one song or setlist the library already held as it is
 * ([opensLibraryItem]), the setlist a link brought, or the one song asked for ([songToOpen]). A link's setlist is opened
 * only where nothing of the link was left out, which the import screen lists instead.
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
    val setlistFileName = when {
        opensLibraryItem -> plan.librarySetlist?.fileName?.takeIf { !result.isFailed }
        request.sharedLinkKey != null && result.isClean && !isLeft -> plan.setlists.singleOrNull()?.let { setlist ->
            // Written under the name the result tells, or found in the library as it is while some of its songs were not.
            result.importedSetlistFileNames.singleOrNull() ?: setlist.fileName.takeIf { setlist.status == ImportPlan.Status.IDENTICAL }
        }
        else -> null
    }
    return setlistFileName?.let(LibraryItemToOpen::Setlist) ?: songToOpen(
        plan = plan,
        result = result,
        shouldOpenSong = request.shouldOpenSong || request.isNewSongFromText || opensLibraryItem,
        isConvertedSongOpened = request.isNewSongFromText || opensLibraryItem,
    )?.let(LibraryItemToOpen::Song)
}

/**
 * How long the song an import wrote is waited for in the library lookup before it is opened (or its preview becomes its
 * screen); one synced away meanwhile is never opened out of nowhere much later.
 */
internal val SONG_LOOKUP_TIMEOUT = 10.seconds
