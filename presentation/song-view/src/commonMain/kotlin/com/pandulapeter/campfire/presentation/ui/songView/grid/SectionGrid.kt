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

import com.pandulapeter.campfire.presentation.ui.songView.model.sectionChunkStarts

/**
 * Which cell every section goes into: the row it is in, its column within that row, and the number of columns of
 * every row (which decides how wide the columns of that row are). The sections of a cell are stacked in their order.
 *
 * The layout places the chunks sections are composed as (see [sectionChunkStarts]) rather than whole sections, so the
 * grid it places is one of chunks, every chunk of a section in its section's cell ([expandedTo]) unless the section was
 * cut into pieces (see [flowLikeAMagazine]).
 *
 * A row is read on a screen of its own, a page, unless it [joinsPrevious]: then it is stacked under the row before it,
 * a section gap below it, and read on the same page (see [flowIntoPages]), the rows of one page sharing one start edge
 * ([sharesKeyline]).
 *
 * This is what is decided for the settled width, while the positions are only worked out by [arrange] from the
 * heights the sections have at the width the layout is actually given.
 */
class SectionGrid(
    val rows: IntArray,
    val columns: IntArray,
    val columnCounts: IntArray,
    /** The rows of a single section that are as wide as it needs rather than as a column, see [flowIntoRows]. */
    val wideRows: BooleanArray = BooleanArray(columnCounts.size),
    /** The rows read on the same page as the row above them rather than on one of their own. */
    val joinsPrevious: BooleanArray = BooleanArray(columnCounts.size),
    /** Whether every row starts at the same edge, the way the lines of one column do, rather than centered on its own. */
    val sharesKeyline: Boolean = false,
    /**
     * How many columns of a strip are on screen at once, 0 where the grid is no strip: a strip is a single row of every
     * column of the song, wider than the screen, turned a column at a time (see [flowIntoStrip]).
     */
    val stripColumns: Int = 0,
) {

    /** Whether the grid is a strip turned a column at a time. */
    val isStrip get() = stripColumns > 0

    /** How many pages the rows are read on, each the stop of a step. */
    val pageCount get() = columnCounts.size - joinsPrevious.count { it }

    /** Whether the row at [row] starts a page of its own. */
    fun startsPage(row: Int) = !joinsPrevious[row]
}

/** Whether [other] puts every section into the same cell as this grid, in rows of the same widths. */
fun SectionGrid.hasSameCellsAs(other: SectionGrid) = this === other || (
    rows.contentEquals(other.rows) &&
        columns.contentEquals(other.columns) &&
        columnCounts.contentEquals(other.columnCounts) &&
        wideRows.contentEquals(other.wideRows) &&
        joinsPrevious.contentEquals(other.joinsPrevious) &&
        sharesKeyline == other.sharesKeyline &&
        stripColumns == other.stripColumns
    )

/**
 * This grid of sections as a grid of the chunks they are composed as, where [unitSections] names the section of every
 * chunk: each of them in its section's cell.
 */
fun SectionGrid.expandedTo(unitSections: IntArray) = SectionGrid(
    rows = IntArray(unitSections.size) { rows[unitSections[it]] },
    columns = IntArray(unitSections.size) { columns[unitSections[it]] },
    columnCounts = columnCounts,
    wideRows = wideRows,
    joinsPrevious = joinsPrevious,
    sharesKeyline = sharesKeyline,
)

/** The grid of no sections at all. */
internal fun emptyGrid() = SectionGrid(rows = IntArray(0), columns = IntArray(0), columnCounts = IntArray(0))

/**
 * Whether a grid read on [pageCount] pages, found to fit the height available to it ([fits]), is read without stepping
 * through it - which is when the song does not scroll, and so has no buttons that its lines would have to leave room
 * for. Only a single page can: several rows read across are stepped through however short they are.
 */
internal fun isReadWithoutStepping(fits: Boolean, pageCount: Int) = fits && pageCount == 1

/** The grid of a layout one column wide: every section in the one cell of the one row, in their order. */
internal fun singleColumnGrid(sectionCount: Int) = SectionGrid(
    rows = IntArray(sectionCount),
    columns = IntArray(sectionCount),
    columnCounts = if (sectionCount == 0) IntArray(0) else intArrayOf(1),
)
