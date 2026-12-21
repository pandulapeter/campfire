/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.ui.components.list.StagedRemoval
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroups

/** The songs as the screen lists them, a deleted one (or one an edit takes out of the filter) leaving in stages. */
@Composable
internal fun StagedRemoval.shownSongGroups(latest: SongGroups, listState: LazyGridState) = shownFor(
    content = latest,
    listState = listState,
    itemKeys = { it.itemKeys() },
    isRemoval = { from, to -> to.isRemovalFrom(from) },
)

/** The keys of the headers and cards of these songs, in the grid's order. */
internal fun SongGroups.itemKeys(): List<String> = groups.flatMap { group ->
    listOfNotNull(group.header?.itemKey) + group.songs.map(group::itemKey)
}

/**
 * Whether this is the list [previous] was, for the same filter, sort, and query, with fewer songs. A tick changes the
 * Selection's songs under [KeepCardsInPlaceUnderTick] instead, and the last song leaves to the placeholder, which has
 * its own cross fade.
 */
internal fun SongGroups.isRemovalFrom(previous: SongGroups): Boolean {
    if (!previous.isLibraryRead || !isLibraryRead || filterKey != previous.filterKey) return false
    if (areLyricsAwaited || groups.any { it.isSelection } || previous.groups.any { it.isSelection }) return false
    val listed = listedFileNames
    return listed.isNotEmpty() && listed.size < previous.listedFileNames.size
}
