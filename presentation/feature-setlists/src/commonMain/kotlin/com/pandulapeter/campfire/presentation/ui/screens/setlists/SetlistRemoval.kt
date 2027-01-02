/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.setlist.items
import com.pandulapeter.campfire.presentation.ui.components.list.StagedRemoval
import com.pandulapeter.campfire.presentation.ui.state.setlists.ListedSetlists
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistsController

/** The setlists as the screen lists them, a deleted or hidden one, or a song taken out of one, leaving in stages. */
@Composable
internal fun StagedRemoval.shownSetlists(
    setlistsController: SetlistsController,
    listState: LazyGridState,
    isPerformanceModeEnabled: Boolean,
    reorderingFileName: String?,
): ListedSetlists {
    val listedSetlists by setlistsController.setlistsWithSongs.collectAsStateWithLifecycle()
    return shownFor(
        content = listedSetlists,
        listState = listState,
        itemKeys = { it.itemKeys(openFileName = it.openSetlistFileName(setlistsController.setlistExpansion, reorderingFileName), isPerformanceModeEnabled = isPerformanceModeEnabled) },
        // The reorder mode's own rows are the reorderable list's to animate.
        isRemoval = { from, to -> reorderingFileName == null && to.isRemovalFrom(from) },
    )
}

/** The keys of the grid items of these setlists, in the order [SetlistList] emits them. */
internal fun ListedSetlists.itemKeys(openFileName: String?, isPerformanceModeEnabled: Boolean): List<String> = buildList {
    setlists.forEach { setlistWithSongs ->
        val fileName = setlistWithSongs.setlist.fileName
        val isOpen = fileName == openFileName
        add(SetlistItemKey.header(fileName))
        if (setlistWithSongs.hasSummary(isOpen)) add(SetlistItemKey.summary(fileName))
        if (isOpen) {
            setlistWithSongs.setlist.items.forEach { add(SetlistItemKey(setlistFileName = fileName, itemId = it.id).string.orEmpty()) }
            if (setlistWithSongs.hasChooseSongs(isPerformanceModeEnabled)) add(SetlistItemKey.chooseSongs(fileName))
        }
    }
}

/**
 * Whether this is [previous] with setlists, or songs or breaks of them, taken out and nothing put in: not a rename, which is a
 * removal and an addition in one place, nor a search, which sends the list to its top. The last setlist leaves to the
 * placeholder, which has its own cross fade.
 */
internal fun ListedSetlists.isRemovalFrom(previous: ListedSetlists): Boolean {
    if (!previous.isLibraryRead || !isLibraryRead || filterKey != previous.filterKey || setlists.isEmpty()) return false
    val rows = setlists.associate { setlist -> setlist.setlist.fileName to setlist.setlist.items.map { it.id } }
    val previousRows = previous.setlists.associate { setlist -> setlist.setlist.fileName to setlist.setlist.items.mapTo(HashSet()) { it.id } }
    return rows.all { (fileName, ids) -> previousRows[fileName]?.containsAll(ids) == true } &&
        (rows.size < previousRows.size || rows.any { (fileName, ids) -> ids.size < previousRows.getValue(fileName).size })
}
