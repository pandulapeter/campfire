/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

/**
 * The setlists a list shows, with whether the songs they were resolved against are the whole library.
 *
 * @param isLibraryRead Carried with the setlists rather than read from `LibraryState.screenData`, because their songs
 *   are indexed on another dispatcher and arrive after the read is over: a list told it was loaded by that would
 *   animate the library landing in it.
 * @param filterKey The folded search query the setlists were narrowed by, empty for none: carried with them for the same
 *   reason, null until any were listed at all, since the list arrives frames after the text is typed, and the list scrolls back to the top when the one
 *   built for another query arrives rather than when the text changes.
 * @param libraryCount The setlists in the library these were listed from, and [unsearchedCount] those of them left
 *   once the archived ones are filtered out, before the search: counted in the same pass as [setlists], so that the
 *   placeholder tells its empty states apart by the list alone and never pairs it with a library that is newer.
 */
data class ListedSetlists(
    val setlists: List<SetlistWithSongs>,
    val isLibraryRead: Boolean,
    val filterKey: String?,
    val libraryCount: Int,
    val unsearchedCount: Int,
) {

    /**
     * The setlist the screen shows open ([SetlistExpansion]): the one being reordered, then one listed alone (a library of
     * one, a search narrowed to one), then the one chosen, while it is listed. A chosen one the search or the archive
     * filter hides leaves none open rather than a guess among the rest, and is open again once it is listed.
     */
    fun openSetlistFileName(expansion: SetlistExpansion, reorderingFileName: String?) =
        reorderingFileName?.takeIf { fileName -> setlists.any { it.setlist.fileName == fileName } }
            ?: setlists.singleOrNull()?.setlist?.fileName
            ?: when (expansion) {
                SetlistExpansion.Unchosen -> setlists.firstOrNull()?.setlist?.fileName
                is SetlistExpansion.Chosen -> expansion.fileName?.takeIf { fileName -> setlists.any { it.setlist.fileName == fileName } }
            }

    /**
     * The setlist Ctrl / Cmd + S shares or exports, as its menu's Share or export does: the open one
     * ([openSetlistFileName]). With none open the key would have to guess, so it does nothing.
     */
    fun shortcutSetlist(expansion: SetlistExpansion, reorderingFileName: String?) =
        openSetlistFileName(expansion, reorderingFileName)?.let { fileName -> setlists.first { it.setlist.fileName == fileName }.setlist }

    companion object {
        val Empty = ListedSetlists(setlists = emptyList(), isLibraryRead = false, filterKey = null, libraryCount = 0, unsearchedCount = 0)
    }
}
