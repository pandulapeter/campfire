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

/**
 * The stretch of the Visual pane's page, in pixels of its content, whose parts are composed with the page scrolled to
 * [offset] in a viewport [viewportHeight] high: the viewport and at least a viewport's height on either side, so that a
 * part is composed well before it scrolls into view and a screen reader stepping on finds the next one there. It moves
 * half a viewport at a time, so that a scroll changes it (and so what is composed) only now and then, never every frame.
 * Null before the viewport is laid out.
 */
internal fun composedStretchOf(offset: Int, viewportHeight: Int): IntRange? {
    if (viewportHeight <= 0) return null
    val step = (viewportHeight / 2).coerceAtLeast(1)
    val start = offset.coerceAtLeast(0) / step * step
    return (start - viewportHeight)..(start + step + viewportHeight * 2)
}

/** Whether a part [height] high whose top is at [top] reaches into [stretch] ([composedStretchOf]). */
internal fun isInStretch(top: Int, height: Int, stretch: IntRange) = top <= stretch.last && top + height >= stretch.first

/**
 * How far the page scrolled to [offset] moves to keep what is on the screen still as a part whose top is at [top] changes
 * from [before] to [after] pixels high: by the change where the part was wholly above the viewport, else not at all,
 * the part then growing downwards as anything on the screen does.
 */
internal fun heldScrollOf(top: Int, before: Int, after: Int, offset: Int) = if (top + before <= offset) after - before else 0

/**
 * The height a part of [lines] lines is given before it was ever composed: as many lines as it has at [pixelsPerLine],
 * the pane's own average once any part has been measured.
 */
internal fun estimatedHeightOf(lines: Int, pixelsPerLine: Float) = (lines.coerceAtLeast(1) * pixelsPerLine).toInt().coerceAtLeast(1)
