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
import androidx.compose.runtime.SideEffect

/**
 * A lazy grid holds on to the key of its first visible item across a change of its contents, which is right for an
 * edit and wrong for the library arriving: the read publishes a batch at a time in the order the files are listed
 * rather than the order they are sorted in, so a later batch lands songs above the ones already showing and the grid
 * follows its first row down, opening the app on a list that is already scrolled. Until the last batch is in, the
 * position is held by index instead - unless the user is scrolling it themselves, which a request would cancel.
 */
@Composable
internal fun HoldPositionByIndex(listState: LazyGridState) = SideEffect {
    if (!listState.isScrollInProgress) {
        listState.requestScrollToItem(
            index = listState.firstVisibleItemIndex,
            scrollOffset = listState.firstVisibleItemScrollOffset,
        )
    }
}
