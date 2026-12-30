/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.grid

/**
 * The song flowed into one strip of columns read left to right (right to left in a song written that way), each filled
 * down to [maxColumnHeight], the height of the screen, for a song turned a column at a time: the column being read slides
 * to where the one before it was, so the eye never leaves the strip, and the strip is as short as the song allows, every
 * column but the last as full as it goes. Where the columns end is decided by the score of [LayoutScoring], as a
 * magazine's pages are (see [flowLikeAMagazine]), every column but the last paying for the space it leaves,
 * so a column ends a line or two short rather than strand a line of a verse on either side of a cut. Unlike a page, a
 * column is never evened out with the ones beside it: there is no row for it to end level with, only the next column.
 *
 * The units are those of [flowLikeAMagazine], [heights] being each one's height at the width it is laid out at in the
 * strip, and a section may only be cut in front of a unit [isCuttableBefore] says so of and that has a height there,
 * with [piecePadding] at both sides of a cut.
 *
 * Null where something that cannot be cut is taller than a column: it could only be read in a column that scrolls,
 * which a song turned sideways has none of, so the song is turned a page at a time instead.
 */
internal fun flowIntoStrip(
    sectionStarts: IntArray,
    heights: IntArray,
    isCuttableBefore: (unit: Int) -> Boolean,
    piecePadding: IntArray,
    sectionGap: Int,
    maxColumnHeight: Int,
    lineHeight: Int,
    lineCount: (unit: Int) -> Int,
    isStanzaBreakBefore: (unit: Int) -> Boolean,
    isKeptWithNext: (section: Int) -> Boolean = { false },
): StripLayout? {
    if (sectionStarts.size < 2) return null
    val scoring = LayoutScoring(sectionStarts, lineHeight, lineCount, isStanzaBreakBefore, isKeptWithNext = isKeptWithNext)
    val unitCount = scoring.unitCount
    val flow = ColumnFlow(
        scoring = scoring,
        heights = heights,
        isCuttableBefore = isCuttableBefore,
        piecePadding = piecePadding,
        sectionGap = sectionGap,
    )
    val choices = flow.choices(0, unitCount, maxColumnHeight)
    val fewest = flow.fill(choices, unitCount) ?: return null
    val placement = flow.program(choices, unitCount, fewest..fewest, paidColumns = fewest - 1, cap = maxColumnHeight) ?: return null
    return StripLayout(columns = placement.cells, columnCount = placement.columnCount)
}

/** The column of the strip every unit of a song is in ([columns]), as [flowIntoStrip] flowed it, and how many there are. */
internal class StripLayout(
    val columns: IntArray,
    val columnCount: Int,
)
