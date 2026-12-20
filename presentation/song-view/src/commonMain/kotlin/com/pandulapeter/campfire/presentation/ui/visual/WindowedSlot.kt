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

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout

/**
 * A stretch of the Visual pane's page, its [content] while [isComposed], else its [placeholder]: what stands on the screen
 * is held still as the stretch, above it, turns out higher or lower than it was ([PartWindow.hold]).
 *
 * @param slot Where it was last laid out; [topOf] its top in pixels of the page's content, null before it was placed.
 * @param outer The stretch this one stands in, told what was held here, which its own change of height then includes.
 * @param onComposedMeasured Told how high its content is each time that is measured.
 */
@Composable
internal fun WindowedSlot(
    modifier: Modifier = Modifier,
    slot: PlacedSlot,
    window: PartWindow,
    isComposed: Boolean,
    topOf: () -> Int?,
    outer: PlacedSlot? = null,
    onComposedMeasured: (height: Int) -> Unit = {},
    placeholder: @Composable () -> Unit,
    content: @Composable () -> Unit,
) = Column(
    modifier = modifier
        .onFocusChanged { slot.hasFocus = it.hasFocus }
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val before = slot.height
            val heldWithin = slot.heldWithin
            slot.heldWithin = 0
            if (before > 0 && before != placeable.height) {
                topOf()?.let { top ->
                    val held = window.hold(top = top, before = before, after = placeable.height, moved = outer?.heldWithin ?: heldWithin, movedWithin = heldWithin)
                    outer?.let { it.heldWithin += held }
                }
            }
            slot.height = placeable.height
            if (slot.isComposed) onComposedMeasured(placeable.height)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        },
) {
    slot.isComposed = isComposed
    if (isComposed) content() else placeholder()
}

/**
 * Where a [WindowedSlot] was last placed ([coordinates], and for a part [top], in pixels of the page's content, null before
 * it ever was) and how high ([height]), whether its content was composed then, and whether it holds the focus.
 */
@Stable
internal class PlacedSlot {
    var coordinates by mutableStateOf<LayoutCoordinates?>(null)
    var top by mutableStateOf<Int?>(null)
    var height by mutableIntStateOf(0)
    var hasFocus by mutableStateOf(false)
    var isComposed = false

    /** How far the page was moved for the slots within this one since it was last measured. */
    var heldWithin = 0
}
