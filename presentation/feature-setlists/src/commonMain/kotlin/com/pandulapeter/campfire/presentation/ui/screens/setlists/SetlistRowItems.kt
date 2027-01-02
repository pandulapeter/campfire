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

import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable

/**
 * The [rows] of the open setlist [setlistFileName]: each [song] in a cell of the grid, and each [pause] over its whole width, so that
 * the songs after it start a line of their own. Both are composed with the row's place among all of them, and whether it is the last.
 */
internal fun LazyGridScope.setlistRows(
    rows: List<SetlistRow>,
    setlistFileName: String,
    song: @Composable LazyGridItemScope.(rowIndex: Int, row: SetlistRow.Song, isLastRow: Boolean) -> Unit,
    pause: @Composable LazyGridItemScope.(rowIndex: Int, row: SetlistRow.Break, isLastRow: Boolean) -> Unit,
) = itemsIndexed(
    items = rows,
    key = { _, row -> SetlistItemKey(setlistFileName = setlistFileName, itemId = row.id).string.orEmpty() },
    span = { _, row -> GridItemSpan(if (row is SetlistRow.Break) maxLineSpan else 1) },
    contentType = { _, row -> if (row is SetlistRow.Break) "break" else "song" },
) { rowIndex, row ->
    when (row) {
        is SetlistRow.Song -> song(rowIndex, row, rowIndex == rows.lastIndex)
        is SetlistRow.Break -> pause(rowIndex, row, rowIndex == rows.lastIndex)
    }
}
