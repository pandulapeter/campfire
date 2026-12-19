/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState

/**
 * Whether the grid's sticky header at [index] is pinned over its section, the list scrolled past the header's own place.
 * A list still within the room above the content's start has moved the header with it, and counts as at its place.
 */
fun LazyGridState.isScrolledPastHeader(index: Int) =
    firstVisibleItemIndex > index || (firstVisibleItemIndex == index && firstVisibleItemScrollOffset > layoutInfo.beforeContentPadding)

/**
 * Brings the grid to its sticky header at [index], as `animateScrollToItem` does, also where that header is the one
 * pinned: the grid then lists it where it is drawn, at the top, rather than where its place in the list has scrolled to,
 * so `animateScrollToItem` finds it in place already, animates over no distance, and snaps the rest, the row under the
 * header jumping out from beneath it. With the item after the header on screen, the header's place is known exactly,
 * right above that item, and the list is scrolled that far instead.
 */
suspend fun LazyGridState.animateScrollToHeader(index: Int) {
    val items = layoutInfo.visibleItemsInfo
    val header = items.firstOrNull { it.index == index }
    val next = items.firstOrNull { it.index == index + 1 }
    if (header == null || next == null) {
        animateScrollToItem(index)
    } else {
        animateScrollBy((next.offset.y - layoutInfo.mainAxisItemSpacing - header.size.height).toFloat())
    }
}
