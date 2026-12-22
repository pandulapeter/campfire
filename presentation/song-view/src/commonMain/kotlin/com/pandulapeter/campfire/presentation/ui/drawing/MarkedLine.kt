/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density

/**
 * A line of lyrics on the page as the strokes on it see it: where each character of its words starts, in the line's own
 * coordinates. Filled in as the line is laid out and read only by a drawing or a gesture, never in composition.
 */
internal class MarkedLine(density: Density, private val places: WordPlaces, private val layout: () -> TextLayoutResult?) {

    var coordinates: LayoutCoordinates? = null

    /** The size of the lyrics' font in pixels, which a stroke is measured in. */
    val fontSize by lazy(LazyThreadSafetyMode.NONE) { with(density) { checkNotNull(layout()).layoutInput.style.fontSize.toPx() } }

    /** The room of the rows of the line, null before it is laid out. */
    val bounds get() = layout()?.let { Rect(0f, 0f, it.size.width.toFloat(), it.size.height.toFloat()) }

    /** Where the character at [position] of the words starts, on its baseline, null before the line is laid out. */
    fun anchorOf(position: Int): Offset? {
        val layout = layout() ?: return null
        val offset = places.drawnOf(position).coerceIn(0, layout.layoutInput.text.length)
        return Offset(layout.getHorizontalPosition(offset, usePrimaryDirection = true), layout.getLineBaseline(layout.getLineForOffset(offset)))
    }

    /** The character of the words nearest [point], null before the line is laid out. */
    fun positionNear(point: Offset): Int? = layout()?.let { places.writtenOf(it.getOffsetForPosition(point)) }
}
