/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.songs

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.SetlistItem

/**
 * These rows of a setlist, whatever became of them since, with the song [fileName] put back where [before] held it,
 * now filed as [restoredFileName]: after the nearest song before it that is still there, else in front of the nearest one
 * after it, else at the end. A setlist holding the song again already stays as it is.
 *
 * The breaks before the song stayed in the setlist when it left, so none comes back with it: it stands after those of them
 * that are still there.
 *
 * Null where [before] held other songs and the setlist now holds others than those alone: its title may have been given to a
 * new one since, which the song was never in. One left with no song at all is the one whose songs were all deleted.
 */
internal fun List<SetlistItem>.withSongRestored(before: List<Setlist.Entry>, fileName: String, restoredFileName: String): List<SetlistItem>? {
    if (any { it.names(restoredFileName) }) return this
    val others = before.filterNot { it.names(fileName) }
    if (any { it is SetlistItem.Song } && others.isNotEmpty() && none { item -> others.any { item.names(it.songFileName) } }) return null
    // By its place rather than by its new name, which may be one that another song deleted out of [before] had.
    val index = before.indexOfFirst { it.names(fileName) }.takeIf { it >= 0 } ?: return this
    val previous = before.take(index).asReversed().firstNotNullOfOrNull { neighbor -> indexOfLast { it.names(neighbor.songFileName) }.takeIf { it >= 0 } }
    val next = before.drop(index + 1).firstNotNullOfOrNull { neighbor -> indexOfFirst { it.names(neighbor.songFileName) }.takeIf { it >= 0 } }
    // The start of the breaks standing between the songs on either side of its place.
    val gapStart = previous?.plus(1) ?: (take(next ?: size).indexOfLast { it is SetlistItem.Song } + 1)
    val restored = before[index]
    val breaksBefore = drop(gapStart).zip(restored.breaks).takeWhile { (item, setlistBreak) -> (item as? SetlistItem.Break)?.setlistBreak == setlistBreak }.size
    val position = gapStart + breaksBefore
    return take(position) + SetlistItem.Song(restored.copy(songFileName = restoredFileName, breaks = emptyList())) + drop(position)
}

private fun SetlistItem.names(fileName: String) = this is SetlistItem.Song && entry.names(fileName)

private fun Setlist.Entry.names(fileName: String) = LibraryFiles.isSameLibraryName(songFileName, fileName)
