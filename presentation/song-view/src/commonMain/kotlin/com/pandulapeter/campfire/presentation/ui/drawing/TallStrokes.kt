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
import com.pandulapeter.campfire.chordpro.model.LyricMark

/** A line of lyrics under a stroke going down over several ([LyricMark.fall]), [height] tall with the blank lines under it and laid out [width] wide. */
internal class StackedLine(val height: Float, val width: Float)

/**
 * The [lines] under such a stroke, one under the other as in a single column: it is stretched from what stands on
 * [firstBaseline] to what stands on [lastBaseline], both counted from the top of the first.
 */
internal class StrokeStack(val lines: List<StackedLine>, val firstBaseline: Float, val lastBaseline: Float)

/** How far below the top of the first of the lines that of the [index]-th is. */
internal fun List<StackedLine>.heightAbove(index: Int): Float {
    var height = 0f
    for (above in 0 until index) height += this[above].height
    return height
}

/**
 * What of the stroke is drawn on the [index]-th line of [stack], in its coordinates and lyrics of [fontSize], the stroke's
 * character starting at [start] of the first line. The lines are taken as they stand under one another, never
 * from where they are on the page, so that each draws its own part wherever it is, in another column or gliding. What is
 * between the two baselines the stroke was drawn between is stretched evenly, and what is past either keeps its length.
 */
internal fun LyricMark.sliceOn(stack: StrokeStack, index: Int, start: Float, fontSize: Float, isRightToLeft: Boolean): StrokePiece {
    val unit = fontSize / PATH_UNITS_PER_EM
    val drawnDistance = (fall?.distance ?: 0) * unit
    val distance = stack.lastBaseline - stack.firstBaseline
    val line = stack.lines[index]
    // Lines read leftwards keep their right edges together.
    val origin = Offset(start + if (isRightToLeft) line.width - stack.lines.first().width else 0f, stack.firstBaseline - stack.lines.heightAbove(index))
    return StrokePiece(
        row = 0,
        points = path.chunked(2) { (x, y) ->
            val drawn = y * unit
            origin + Offset(x * unit, if (drawn <= 0f) drawn else if (drawn >= drawnDistance) drawn - drawnDistance + distance else drawn / drawnDistance * distance)
        },
        top = if (index == 0) Float.NEGATIVE_INFINITY else 0f,
        bottom = if (index == stack.lines.lastIndex) Float.POSITIVE_INFINITY else line.height,
    )
}
