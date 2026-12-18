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

import kotlin.math.ceil

/**
 * A grid searched for, whether the whole song [fits] into the height available to it, and how tall it is where that
 * was worked out - [Int.MAX_VALUE] where it was not, which is only where it does not fit.
 */
internal data class SearchedGrid(
    val grid: SectionGrid,
    val fits: Boolean,
    val height: Int,
)

/**
 * The grid of the fewest columns, up to [maxColumnCount], that fits the song into [availableHeight] in a single row,
 * [gridFor] being the grid of a given number of columns at most and [heightOf] its height - or, given [imbalanceOf],
 * of the counts from that one on that fit it in a single row too, the one that fills the page most evenly (see
 * [balancedAmong]): a short song on a large screen is not left in two tall columns in the middle of it.
 *
 * A grid of several rows can be as short as that too, and it may need fewer columns than one of a single row, since
 * its rows are packed tighter than the columns of one: but its rows are stepped through, each on a screen of its own,
 * where a single row is read without a single scroll (see [isReadWithoutStepping]). So it is only taken where no
 * number of columns fits the song in one row - the fewest columns that fit it in several, which wrap the least - and
 * where nothing fits at all, the grid of the most columns, which scrolls the least.
 *
 * Where [maxColumnCount] is one, that single column is not measured at all (see `SongSectionsLayout`), since it is what
 * a window with room for nothing wider takes whatever the heights are, so it is taken as a grid that does not fit - which
 * on such a window is nearly every song anyway. Where a number of columns does not fit
 * the song, the next one tried is at least what even a perfectly even split of [stackedHeight], the height of every
 * section stacked at the width of a single column, would need: the rows may be narrower than the candidate, down to a
 * single column, so the sections are only as tall there as they are in the widest column.
 */
internal fun searchColumnCount(
    maxColumnCount: Int,
    availableHeight: Int,
    stackedHeight: () -> Int,
    gridFor: (columnCount: Int) -> SectionGrid,
    heightOf: (SectionGrid) -> Int,
    imbalanceOf: ((grid: SectionGrid, height: Int, fewest: SectionGrid) -> Double?)? = null,
): SearchedGrid {
    var candidate = 1
    var candidateGrid = gridFor(candidate)
    var candidateHeight = Int.MAX_VALUE
    var fitInRows: SearchedGrid? = null
    while (candidate < maxColumnCount) {
        candidateHeight = heightOf(candidateGrid)
        if (candidateHeight <= availableHeight) {
            if (candidateGrid.pageCount == 1) {
                val fewest = SearchedGrid(candidateGrid, fits = true, height = candidateHeight)
                return if (imbalanceOf == null) fewest else balancedAmong(fewest, maxColumnCount, availableHeight, gridFor, heightOf, imbalanceOf)
            }
            if (fitInRows == null) fitInRows = SearchedGrid(candidateGrid, fits = true, height = candidateHeight)
            candidate++
        } else {
            candidate = maxOf(candidate + 1, ceil(stackedHeight().toDouble() / availableHeight).toInt()).coerceAtMost(maxColumnCount)
        }
        candidateGrid = gridFor(candidate)
    }
    if (candidate > 1) candidateHeight = heightOf(candidateGrid)
    val widest = SearchedGrid(candidateGrid, fits = candidateHeight <= availableHeight, height = candidateHeight)
    return if (isReadWithoutStepping(widest.fits, candidateGrid.pageCount)) widest else fitInRows ?: widest
}

/**
 * Of the grids of a single row that fit the song into [availableHeight], from [fewest] - the one of the fewest columns
 * - on, the one whose page is set most evenly by [imbalanceOf]: how far apart the share of the width its columns fill
 * and the share of the height they fill are, or null for a grid that is no candidate at all (one that wraps more of the
 * song's lines than [fewest] does). Two tall columns in the middle of a wide screen and five short ones across it are
 * both a page a designer would not have set where three fill it as much one way as the other.
 *
 * A grid of more columns is only taken where it is better balanced by at least [BALANCE_MARGIN], since every column
 * more is one more jump of the reader's eye, and the search stops at the first count that is less balanced than the one
 * before it: more columns only ever fill more of the width and less of the height.
 */
private fun balancedAmong(
    fewest: SearchedGrid,
    maxColumnCount: Int,
    availableHeight: Int,
    gridFor: (columnCount: Int) -> SectionGrid,
    heightOf: (SectionGrid) -> Int,
    imbalanceOf: (grid: SectionGrid, height: Int, fewest: SectionGrid) -> Double?,
): SearchedGrid {
    var best = fewest
    var bestImbalance = imbalanceOf(fewest.grid, fewest.height, fewest.grid) ?: return fewest
    var previousImbalance = bestImbalance
    var previousColumnCount = fewest.grid.columnCounts.maxOrNull() ?: return fewest
    for (columnCount in previousColumnCount + 1..maxColumnCount) {
        val grid = gridFor(columnCount)
        // Fewer sections than columns leave the grid of the count before it, which was weighed already.
        val gridColumnCount = grid.columnCounts.maxOrNull() ?: break
        if (grid.pageCount != 1 || gridColumnCount <= previousColumnCount) break
        previousColumnCount = gridColumnCount
        val height = heightOf(grid)
        if (height > availableHeight) break
        val imbalance = imbalanceOf(grid, height, fewest.grid) ?: break
        if (imbalance > previousImbalance) break
        previousImbalance = imbalance
        if (imbalance < bestImbalance - BALANCE_MARGIN) {
            best = SearchedGrid(grid, fits = true, height = height)
            bestImbalance = imbalance
        }
    }
    return best
}

/** How much better balanced a page of more columns has to be, as a natural log of the ratio of its two shares, to be taken. */
private const val BALANCE_MARGIN = 0.15
