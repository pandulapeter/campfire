/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.songs

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist

/**
 * These entries of a setlist, whatever became of them since, with the song [fileName] put back where [before] held it,
 * now filed as [restoredFileName]: after the nearest song before it that is still there, else in front of the nearest one
 * after it, else at the end. A setlist holding the song again already stays as it is.
 *
 * Null where [before] held other songs and the setlist now holds others than those alone: its title may have been given to a
 * new one since, which the song was never in. One left with no song at all is the one whose songs were all deleted.
 */
internal fun List<Setlist.Entry>.withSongRestored(before: List<Setlist.Entry>, fileName: String, restoredFileName: String): List<Setlist.Entry>? {
    if (any { it.names(restoredFileName) }) return this
    val others = before.filterNot { it.names(fileName) }
    if (isNotEmpty() && others.isNotEmpty() && none { entry -> others.any { it.names(entry.songFileName) } }) return null
    // By its place rather than by its new name, which may be one that another song deleted out of [before] had.
    val index = before.indexOfFirst { it.names(fileName) }.takeIf { it >= 0 } ?: return this
    val previous = before.take(index).asReversed().firstNotNullOfOrNull { neighbor -> indexOfLast { it.names(neighbor.songFileName) }.takeIf { it >= 0 } }
    val next = before.drop(index + 1).firstNotNullOfOrNull { neighbor -> indexOfFirst { it.names(neighbor.songFileName) }.takeIf { it >= 0 } }
    val position = previous?.plus(1) ?: next ?: size
    return take(position) + before[index].copy(songFileName = restoredFileName) + drop(position)
}

private fun Setlist.Entry.names(fileName: String) = LibraryFiles.isSameLibraryName(songFileName, fileName)
