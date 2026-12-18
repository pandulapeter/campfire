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

import kotlin.math.max

/**
 * The cell of every section in [from, until) when they are stacked into [cellCount] consecutive cells, [sectionGap]
 * apart, none of them taller than [maxCellHeight] and all of them as close to equally tall as possible.
 *
 * A greedy fill would leave every cell a little short of the ideal height and dump all of the accumulated slack on the
 * last one, so instead this is a dynamic program over the split points that minimizes the squared deviation of the
 * cells from the ideal height. Every cell gets at least one section, so the cells always span the full width of their
 * row. The caller makes sure that such a split exists.
 */
internal fun IntArray.balanceIntoCells(from: Int, until: Int, cellCount: Int, sectionGap: Int, maxCellHeight: Int): IntArray {
    val size = until - from
    if (cellCount == 1) return IntArray(size)
    val prefixHeights = LongArray(size + 1)
    for (index in 0 until size) prefixHeights[index + 1] = prefixHeights[index] + this[from + index] + sectionGap
    fun heightOf(start: Int, end: Int) = prefixHeights[end] - prefixHeights[start] - sectionGap
    val idealHeight = heightOf(0, size).toDouble() / cellCount
    val splits = Array(cellCount) { IntArray(size + 1) }
    // costs[i] holds the cost of the best distribution of the first i sections into the cells processed so far.
    var costs = DoubleArray(size + 1) { Double.MAX_VALUE }
    costs[0] = 0.0
    for (cell in 0 until cellCount) {
        val nextCosts = DoubleArray(size + 1) { Double.MAX_VALUE }
        // The first `cell` sections are taken by the previous cells and the last ones are still needed by the
        // remaining cells, since no cell may be left empty.
        for (end in cell + 1..size - (cellCount - cell - 1)) {
            for (start in cell until end) {
                if (costs[start] == Double.MAX_VALUE) continue
                val height = heightOf(start, end)
                if (height > maxCellHeight) continue
                val deviation = height - idealHeight
                val cost = costs[start] + deviation * deviation
                if (cost < nextCosts[end]) {
                    nextCosts[end] = cost
                    splits[cell][end] = start
                }
            }
        }
        costs = nextCosts
    }
    val cells = IntArray(size)
    var end = size
    for (cell in cellCount - 1 downTo 0) {
        val start = splits[cell][end]
        for (index in start until end) cells[index] = cell
        end = start
    }
    return cells
}

/**
 * Packs [sectionCount] sections into rows that are read across, then downwards, each row having between one and
 * [maxColumnCount] columns: [heightAt] tells how tall a section is in a row of a given number of columns, since fewer
 * columns are wider ones. Within a row the sections fill its columns top to bottom, stacked [sectionGap] apart, and
 * the rows are laid out apart from each other by [arrange].
 *
 * **The rows are chosen to take as few pages as possible, and then to fill the song's first ones as full as they can
 * be.** A row is a stop the song is read at, a page of its own wherever the rows are read one at a time, and a row
 * taller than the screen is as many pages as it takes to page through it ([pagesOf]): that is how many times the reader
 * has to move on, while a row shorter than the screen saves nothing but leaves the rest of its page empty. So of the
 * ways of packing the song into the fewest pages, the one taken is the one whose first row reaches furthest into the
 * song, and so on for every row after it, which leaves whatever slack there is on its last page, where it reads as the
 * end of the song - rather than leaving the first page half empty because the short sections a song opens with (its
 * info card, an intro) pack lowest together. Only then does a row's height decide, the lowest way of laying out the
 * same sections winning (see [isBetterRow]).
 *
 * **A row of more than one column is never taller than [maxRowHeight]**, the height of the screen: its columns are
 * read one after the other, and a column that runs past the bottom of the screen sends the reader back up to the top
 * of the next one, which is the very thing the rows exist to avoid - and which a reader stepping through the song with
 * a pedal, who can only go on or go back, cannot do without going back over what they have just played. Up to that
 * height a row is free to be as tall as its columns need, so a song that fits the screen in columns is a single row of
 * them, filled top to bottom, since nothing is scrolled past there to be sent back to. The song's header is not part of
 * any row: the rows start below it, so every row, the first one included, has the whole screen.
 *
 * **A section that is taller than the screen on its own gets a row of its own**, which is read from top to bottom like
 * any other scrolling text, however little it overflows the screen by. A stack in a single column is held to the screen
 * too, since stacking more under a section that has to be scrolled anyway saves nothing but the gap between two rows.
 *
 * A row has exactly as many columns as its sections fill, so no row is left with a hole in it: a hole in the middle
 * of a song looks like a mistake, and even at its end it is width the sections could have used to wrap less. Where a
 * row ends and how many columns it has decide how well the rest of the song can be packed, so both are chosen by a
 * dynamic program (from the last section backwards), which is what makes the first row the longest that still leaves the
 * fewest pages for the rest: what the rest is packed into is already decided by where the row ends. A candidate row of a given
 * number of columns is as tall as the lowest cap under which a first-fit stacking of its sections takes no more cells
 * than that, first-fit being what keeps consecutive sections in the fewest cells: the cells can always be split further
 * to make up the count, and a split never makes one taller. That height only grows with the row, so it is carried from
 * one end of the row to the next, and a column count is given up for a row once not even the whole screen holds its
 * sections in that many columns. A single section always fits in a row of its own, so there is always a way to pack the
 * song. The row that wins is then balanced under its height (see [balanceIntoCells]).
 *
 * **A section whose lines do not wrap may have a row of its own as wide as it needs**, the whole width at most, where
 * [wideHeightAt] gives its height in one: a staff of tablature longer than a column is cut into systems there, and
 * the column beside it grows by as many staves, while in a row of its own it can be read as it was written. It is one
 * more candidate for the row starting at that section, taken wherever it is strictly better by the same order - fewer
 * pages, a longer row, or the same row lower - so a tab that fits a column anyway, or one too long for the window as
 * well, stays where it was. The sections around it may be stacked in
 * that row too, each at its own width ([forEachWideRow]), so a short section next to it is not left with a row of its
 * own: a row that reaches further into the song is what the rows are chosen for, so that is taken wherever it fits.
 */
internal fun flowIntoRows(
    sectionCount: Int,
    maxColumnCount: Int,
    heightAt: (index: Int, columnCount: Int) -> Int,
    wideHeightAt: (index: Int) -> Int?,
    sectionGap: Int,
    maxRowHeight: Int,
): SectionGrid {
    if (sectionCount == 0) return emptyGrid()
    // heights[k - 1][i] is the height of section i in a row of k columns, heightSums[k - 1][i] the total height of
    // the sections before i at that width.
    val heights = Array(maxColumnCount) { column -> IntArray(sectionCount) { heightAt(it, column + 1) } }
    val heightSums = Array(maxColumnCount) { column ->
        LongArray(sectionCount + 1).also { sums -> for (index in 0 until sectionCount) sums[index + 1] = sums[index] + heights[column][index] }
    }

    // The number of cells the sections in [start, end) take when they are stacked first-fit into cells no taller than
    // cap, which is the fewest any stacking of them can. None of them is taller than cap on its own.
    fun cellCount(sectionHeights: IntArray, start: Int, end: Int, cap: Int): Int {
        var cells = 1
        var cellHeight = sectionHeights[start].toLong()
        for (index in start + 1 until end) {
            if (cellHeight + sectionGap + sectionHeights[index] <= cap) {
                cellHeight += sectionGap + sectionHeights[index]
            } else {
                cells++
                cellHeight = sectionHeights[index].toLong()
            }
        }
        return cells
    }

    // The height of the lowest row of columnCount columns that holds the sections in [start, end), at least atLeast
    // (which is no lower than the tallest of them), or null where not even maxHeight is tall enough for one.
    fun rowHeight(columnCount: Int, start: Int, end: Int, atLeast: Int, maxHeight: Int): Int? {
        val sectionHeights = heights[columnCount - 1]
        if (cellCount(sectionHeights, start, end, atLeast) <= columnCount) return atLeast
        val stackedHeight = heightSums[columnCount - 1][end] - heightSums[columnCount - 1][start] + sectionGap.toLong() * (end - start - 1)
        val highest = minOf(maxHeight.toLong(), stackedHeight).toInt()
        if (highest <= atLeast || cellCount(sectionHeights, start, end, highest) > columnCount) return null
        var tooLow = atLeast
        var enough = highest
        while (enough - tooLow > 1) {
            val cap = tooLow + (enough - tooLow) / 2
            if (cellCount(sectionHeights, start, end, cap) <= columnCount) enough = cap else tooLow = cap
        }
        return enough
    }

    // pageCounts[i] is the fewest pages the sections from i onwards fit, rowEnds[i] where their first row ends,
    // rowColumnCounts[i] how many columns that row has, rowHeights[i] how tall it is and isRowWide[i] whether it is a
    // wide row.
    val pageCounts = IntArray(sectionCount + 1)
    val rowEnds = IntArray(sectionCount + 1)
    val rowColumnCounts = IntArray(sectionCount + 1)
    val rowHeights = IntArray(sectionCount + 1)
    val isRowWide = BooleanArray(sectionCount + 1)
    // The tallest section and the height of the candidate row so far, per column count, carried from one end of the
    // row to the next, since neither can fall as the row grows: the search runs on every frame of a window being
    // resized, and it only has to look further up from where the shorter row left off.
    val tallest = IntArray(maxColumnCount)
    val lowestHeights = IntArray(maxColumnCount)
    val isExhausted = BooleanArray(maxColumnCount)
    for (start in sectionCount - 1 downTo 0) {
        var bestPageCount = Int.MAX_VALUE
        tallest.fill(0)
        lowestHeights.fill(0)
        isExhausted.fill(false)
        var exhaustedCount = 0
        var end = start + 1
        while (end <= sectionCount && exhaustedCount < maxColumnCount) {
            for (columnCount in 1..maxColumnCount) {
                val column = columnCount - 1
                if (isExhausted[column]) continue
                val sectionHeights = heights[column]
                tallest[column] = max(tallest[column], sectionHeights[end - 1])
                if (end - start < columnCount) continue
                val height = if (end - start == 1) {
                    sectionHeights[start]
                } else {
                    // Every longer row holds this section too, and no longer row fits under the screen where this one does
                    // not, so none of them can have this many columns either.
                    val height = if (tallest[column] > maxRowHeight) null else rowHeight(columnCount, start, end, max(lowestHeights[column], tallest[column]), maxRowHeight)
                    if (height == null) {
                        if (tallest[column] > maxRowHeight || cellCount(sectionHeights, start, end, maxRowHeight) > columnCount) {
                            isExhausted[column] = true
                            exhaustedCount++
                        }
                        continue
                    }
                    height
                }
                lowestHeights[column] = height
                // A full tie goes to the fewer, wider columns, which wrap less, since they are tried first.
                val pageCount = pagesOf(height, maxRowHeight) + pageCounts[end]
                if (isBetterRow(pageCount, end, height, bestPageCount, rowEnds[start], rowHeights[start])) {
                    bestPageCount = pageCount
                    rowEnds[start] = end
                    rowColumnCounts[start] = columnCount
                    rowHeights[start] = height
                }
            }
            end++
        }
        forEachWideRow(start, sectionCount, heights[0], wideHeightAt, sectionGap, maxRowHeight) { end, height ->
            // Only where it is strictly better, since a row wider than a column has lines longer than a column's.
            val pageCount = pagesOf(height, maxRowHeight) + pageCounts[end]
            if (isBetterRow(pageCount, end, height, bestPageCount, rowEnds[start], rowHeights[start])) {
                bestPageCount = pageCount
                rowEnds[start] = end
                rowColumnCounts[start] = 1
                rowHeights[start] = height
                isRowWide[start] = true
            }
        }
        pageCounts[start] = bestPageCount
    }
    val rows = IntArray(sectionCount)
    val columns = IntArray(sectionCount)
    val columnCounts = mutableListOf<Int>()
    val wideRows = mutableListOf<Boolean>()
    var start = 0
    while (start < sectionCount) {
        wideRows += isRowWide[start]
        val end = rowEnds[start]
        val columnCount = rowColumnCounts[start]
        val row = columnCounts.size
        val cells = heights[columnCount - 1].balanceIntoCells(
            from = start,
            until = end,
            cellCount = columnCount,
            sectionGap = sectionGap,
            maxCellHeight = rowHeights[start],
        )
        for (index in start until end) {
            rows[index] = row
            columns[index] = cells[index - start]
        }
        columnCounts += columnCount
        start = end
    }
    return SectionGrid(rows = rows, columns = columns, columnCounts = columnCounts.toIntArray(), wideRows = wideRows.toBooleanArray())
}

/**
 * Calls [onRow] with the end and the height of every wide row that may start at [start]: the sections from there
 * stacked in a single column, at least one of them needing more than a column ([wideHeightAt] being its height in a row
 * as wide as it needs, null for one that does not), each of the others as tall as in a single column ([columnHeights]),
 * since it is laid out at a column's width.
 *
 * Without the sections around it a wide row would leave a short section next to it with a row of its own, and so
 * with a screen of its own wherever the rows are read one at a time: a song's info card above a long staff of
 * tablature. A stack of several is held to [maxRowHeight], as a stack in a single column is in [flowIntoRows].
 */
internal inline fun forEachWideRow(
    start: Int,
    sectionCount: Int,
    columnHeights: IntArray,
    wideHeightAt: (index: Int) -> Int?,
    sectionGap: Int,
    maxRowHeight: Int,
    onRow: (end: Int, height: Int) -> Unit,
) {
    var height = -sectionGap.toLong()
    var isWide = false
    for (index in start until sectionCount) {
        val wideHeight = wideHeightAt(index)
        height += sectionGap + (wideHeight ?: columnHeights[index])
        if (index > start && height > maxRowHeight) return
        isWide = isWide || wideHeight != null
        if (isWide) onRow(index + 1, height.toInt())
    }
}

/**
 * How many pages a row [height] tall takes on a screen [maxRowHeight] high: one for a row that fits it, and as many as it
 * takes to page through one that does not.
 */
internal fun pagesOf(height: Int, maxRowHeight: Int) =
    if (height <= maxRowHeight) 1 else ((height - 1L) / maxRowHeight.coerceAtLeast(1) + 1).toInt()

/**
 * How many pages this grid takes on a screen [maxRowHeight] high, every page of rows read on pages of its own (see
 * [pagesOf]), given the [heights] of what it places, as [arrange] takes them.
 */
fun SectionGrid.pageCount(heights: IntArray, sectionGap: Int, maxRowHeight: Int, unitSections: IntArray? = null, piecePadding: IntArray? = null): Int {
    val pageBottoms = arrange(heights, sectionGap, rowGap = 0, unitSections = unitSections, piecePadding = piecePadding).pageBottoms
    return pageBottoms.indices.sumOf { row -> pagesOf(pageBottoms[row] - (pageBottoms.getOrNull(row - 1) ?: 0), maxRowHeight) }
}

/**
 * Whether a first row ending at [end], [height] tall and leaving the song [pageCount] pages in all, is a better start
 * for the sections from where it starts than the best one found so far, which leaves [bestPageCount] pages, ends at
 * [bestEnd] and is [bestHeight] tall: fewer pages first, then the row that reaches further into the song, then the
 * lower one.
 *
 * The rows after the first are already the best packing of what is left from where it ends, so preferring the
 * longest first row in a backward pass fills every row as full as the fewest pages allow, from the top of the song down.
 */
internal fun isBetterRow(pageCount: Int, end: Int, height: Int, bestPageCount: Int, bestEnd: Int, bestHeight: Int) =
    pageCount < bestPageCount || pageCount == bestPageCount && (end > bestEnd || end == bestEnd && height < bestHeight)
