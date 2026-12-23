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
    val was = before.map { if (it.names(fileName)) it.copy(songFileName = restoredFileName) else it }
    return was.foldIndexed(this) { index, entries, entry ->
        if (!entry.names(restoredFileName)) return@foldIndexed entries
        val previous = was.take(index).asReversed().firstNotNullOfOrNull { neighbor -> entries.indexOfLast { it.names(neighbor.songFileName) }.takeIf { it >= 0 } }
        val next = was.drop(index + 1).firstNotNullOfOrNull { neighbor -> entries.indexOfFirst { it.names(neighbor.songFileName) }.takeIf { it >= 0 } }
        val position = previous?.plus(1) ?: next ?: entries.size
        entries.take(position) + entry + entries.drop(position)
    }
}

private fun Setlist.Entry.names(fileName: String) = LibraryFiles.isSameLibraryName(songFileName, fileName)
