/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt

/**
 * The [rows] rows of a long part from its [index]th run of them on ([rowRunsOf]), composed as a [WindowedPart] is: only
 * near the viewport, focused, typed into ([isTyped]), or heard ([isHeard]), else a space as high as they last were. So a
 * song written as one block costs what its screenfuls do, as one written in sections does.
 */
@Composable
internal fun WindowedRows(
    index: Int,
    rows: Int,
    isTyped: Boolean,
    isHeard: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val part = LocalPartRowsWindow.current ?: return content()
    val window = part.window
    val slot = remember { PlacedSlot() }
    val currentIsTyped by rememberUpdatedState(isTyped)
    val currentIsHeard by rememberUpdatedState(isHeard)
    val isComposed by remember(part, index, rows) {
        derivedStateOf {
            slot.hasFocus || currentIsTyped || currentIsHeard() || window.stretch.let { stretch ->
                if (stretch == null) {
                    index < OPENING_RUNS
                } else {
                    val height = slot.height.takeIf { it > 0 } ?: window.estimatedHeightOf(rows)
                    isInStretch(part.topOf(slot) ?: ((part.slot.top ?: 0) + index * height), height, stretch)
                }
            }
        }
    }
    WindowedSlot(
        modifier = Modifier.onPlaced { slot.coordinates = it },
        slot = slot,
        window = window,
        isComposed = isComposed,
        topOf = { part.topOf(slot) },
        outer = part.slot,
        placeholder = {
            val height = slot.height.takeIf { it > 0 } ?: window.estimatedHeightOf(rows)
            Spacer(modifier = Modifier.fillMaxWidth().height(with(LocalDensity.current) { height.toDp() }))
        },
        content = content,
    )
}

/** The [rows] of a part in the runs they are windowed by ([WindowedRows]): all of them as one where they are few. */
internal fun <T> rowRunsOf(rows: List<T>): List<List<T>> = if (rows.size <= LONG_PART_ROWS) listOf(rows) else rows.chunked(ROWS_IN_RUN)

/** What the rows of a [WindowedPart] are windowed by: the page's [window] and the [slot] the part stands in. */
@Stable
internal class PartRowsWindow(val window: PartWindow, val slot: PlacedSlot) {

    /**
     * The top of [rows] in pixels of the page's content, null before they were placed. Counted from the part's own, as they
     * stand in it now: rows are not placed again when the part moves, nor when what stands before its head grows.
     */
    fun topOf(rows: PlacedSlot): Int? {
        val top = slot.top ?: return null
        val partCoordinates = slot.coordinates?.takeIf { it.isAttached } ?: return null
        val coordinates = rows.coordinates?.takeIf { it.isAttached } ?: return null
        return top + partCoordinates.localPositionOf(coordinates, Offset.Zero).y.roundToInt()
    }
}

/** The [PartRowsWindow] of the part drawn, null where parts are not windowed, their rows then all composed. */
internal val LocalPartRowsWindow = staticCompositionLocalOf<PartRowsWindow?> { null }

/** The most rows a part holds before they are windowed: more than a section of any song, a few screens. */
private const val LONG_PART_ROWS = 80

/** Rows composed and dropped together: about a phone's screen, a fraction of what is kept composed around it. */
private const val ROWS_IN_RUN = 16

/** How many runs are composed before the page's viewport is laid out, enough to fill a tall window. */
private const val OPENING_RUNS = 3
