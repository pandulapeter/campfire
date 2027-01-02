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

import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced

/** How far a row is drawn from its place in the grid while it is under the finger, which the reorderable state keeps to itself. */
internal class DraggedRowOffset {

    private var place: LayoutCoordinates? = null
    private var row: LayoutCoordinates? = null

    /** For the row's place, outside what moves it with the finger. */
    val placeModifier = Modifier.onPlaced { place = it }

    /** For the row itself, inside of it. */
    val rowModifier = Modifier.onPlaced { row = it }

    /** Null while neither is laid out. */
    val y: Float?
        get() {
            val place = place?.takeIf { it.isAttached } ?: return null
            val row = row?.takeIf { it.isAttached } ?: return null
            return place.localPositionOf(row, Offset.Zero).y
        }
}

/**
 * Whether the row [from], drawn [draggedBy] away from its place, has been taken past the middle of [to]. The reorderable state moves
 * a row whenever it covers the middle of another one, on either side of it: a song does with a break, which is as wide as the
 * grid, after it has passed it as well, and would be moved back and forth for as long as it is held there.
 */
internal fun isTakenPast(from: LazyGridItemInfo, to: LazyGridItemInfo, draggedBy: Float): Boolean {
    val center = from.offset.y + from.size.height / 2f + draggedBy
    val target = to.offset.y + to.size.height / 2f
    return if (to.index > from.index) center > target else center < target
}
