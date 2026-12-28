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

import com.pandulapeter.campfire.presentation.ui.songView.ColumnCenteringHold
import kotlin.math.max

/**
 * The y position of every section, the total height of the layout, the y positions (centers) of the gaps between the
 * pages and where the content of every page ends, which is above the empty space a page may be followed by. Where the
 * pages were centered, [columnSpreads] is where the columns of every page of a single row were placed and [pageShifts]
 * how far every page of several rows was moved down, by the row that starts it.
 */
class SongArrangement(
    val tops: IntArray,
    val height: Int,
    val dividerTops: List<Int>,
    val pageBottoms: List<Int>,
    val columnSpreads: ColumnSpreads = emptyMap(),
    val pageShifts: Map<Int, Int> = emptyMap(),
)

/**
 * Positions the sections of the grid, given their [heights] at the width of their own row: the sections of a cell
 * are stacked [sectionGap] apart, a row is as tall as its tallest cell, a row that [SectionGrid.joinsPrevious] is
 * [sectionGap] under the one before it, and the pages - the rows that do not, with the ones joining them - are
 * [rowGap] apart.
 *
 * Where the grid places chunks, [unitSections] names the section of each: the chunks of one section follow each other
 * with no gap. A section on a card has the card's padding at its top and bottom inside its first and last chunk, so a
 * piece of it cut off from the rest ends in that padding ([piecePadding], by section, nothing for a section drawn
 * without a card) where it is cut, and the piece continuing it in the next column starts with it.
 *
 * The top of every page is at least [minRowPitch] below the top of the one before it, and the last page takes up at
 * least [minLastRowHeight], the difference being left empty under a page that is shorter than that: a song whose
 * scroll comes to rest on the pages is then never shown with a second page under the one it rests on (see
 * `snappedScrollTarget`), and its last page can be brought to the top like the others.
 *
 * A page that is a single row is set the way a designer sets a page with room to spare, wherever there is a
 * [centeredRowHeight] to set it in: its columns are centered as one block in the page's height - the height of its
 * tallest column, or [centeredRowHeight] where that is more - all of them starting at the same top. The space a column
 * leaves first widens the gaps between its sections, by no more than [maxExtraSectionGap] (sections pulled further
 * apart than that read as strangers rather than as one song) and no more than it keeps above and below them; what the
 * tallest column then leaves is shared out above and below the block, a little less of it above, since what is
 * centered exactly reads as sitting low, and a shorter column ends higher. Where [heldSpreads] has a column, it keeps the top and the gaps it was placed at
 * there instead, as far as they still fit (see [ColumnCenteringHold]). A page of several rows is moved down whole by a
 * little less than half of what it leaves of [centeredRowHeight] instead, or where [heldPageShifts] has the row that
 * starts it, by what it was moved down by there, as far as the page still fits. The divider above a page stays where
 * it is either way, so the scroll still comes to rest on the same spot. With a [spaceAbovePercent] of 0 every page
 * starts at its top instead, with all of what its gaps do not take under it.
 */
fun SectionGrid.arrange(
    heights: IntArray,
    sectionGap: Int,
    rowGap: Int,
    minRowPitch: Int = 0,
    minLastRowHeight: Int = 0,
    centeredRowHeight: Int = 0,
    spaceAbovePercent: Int = SPACE_ABOVE_PERCENT,
    maxExtraSectionGap: Int = 0,
    heldSpreads: ColumnSpreads? = null,
    heldPageShifts: Map<Int, Int>? = null,
    unitSections: IntArray? = null,
    piecePadding: IntArray? = null,
): SongArrangement {
    fun sectionOf(index: Int) = unitSections?.get(index) ?: index
    fun paddingOf(index: Int) = piecePadding?.get(sectionOf(index)) ?: 0
    val tops = IntArray(heights.size)
    val bottoms = IntArray(heights.size)
    val pages = IntArray(heights.size)
    val dividerTops = mutableListOf<Int>()
    val pageBottoms = mutableListOf<Int>()
    val pageTops = mutableListOf<Int>()
    var pageTop = 0
    var pageHeight = 0
    var rowTop = 0
    var cellBottom = 0
    for (index in heights.indices) {
        val isNewRow = index > 0 && rows[index] != rows[index - 1]
        if (isNewRow) {
            if (startsPage(rows[index])) {
                pageBottoms += pageTop + pageHeight
                pageTop += max(pageHeight + rowGap, minRowPitch)
                dividerTops += pageTop - rowGap / 2
                pageHeight = 0
                rowTop = pageTop
            } else {
                rowTop = pageTop + pageHeight + sectionGap
            }
        }
        if (index == 0 || isNewRow && startsPage(rows[index])) pageTops += pageTop
        pages[index] = pageTops.lastIndex
        val isNewCell = index == 0 || isNewRow || columns[index] != columns[index - 1]
        val continuesSection = index > 0 && sectionOf(index) == sectionOf(index - 1)
        tops[index] = when {
            isNewCell -> rowTop + if (continuesSection) paddingOf(index) else 0
            continuesSection -> cellBottom
            else -> cellBottom + sectionGap
        }
        val isCut = index < heights.lastIndex && sectionOf(index + 1) == sectionOf(index) &&
            (rows[index + 1] != rows[index] || columns[index + 1] != columns[index])
        cellBottom = tops[index] + heights[index] + if (isCut) paddingOf(index) else 0
        bottoms[index] = cellBottom
        pageHeight = max(pageHeight, cellBottom - pageTop)
    }
    if (heights.isNotEmpty()) pageBottoms += pageTop + pageHeight
    // Nothing is moved where nothing is centered: every shift would be 0, and every page would end where it does now.
    if (centeredRowHeight <= 0) {
        return SongArrangement(
            tops = tops,
            height = max(pageBottoms.lastOrNull() ?: 0, pageTop + minLastRowHeight),
            dividerTops = dividerTops,
            pageBottoms = pageBottoms,
        )
    }
    val isSingleRowPage = BooleanArray(pageTops.size) { true }
    for (index in heights.indices) if (joinsPrevious[rows[index]]) isSingleRowPage[pages[index]] = false
    val pageFirstRows = IntArray(pageTops.size)
    for (index in heights.indices.reversed()) pageFirstRows[pages[index]] = rows[index]
    val pageShifts = IntArray(pageTops.size) { page ->
        val spaceLeft = centeredRowHeight - (pageBottoms[page] - pageTops[page])
        val held = heldPageShifts?.get(pageFirstRows[page])
        when {
            isSingleRowPage[page] -> 0
            // A page held where it was keeps its shift for as long as it still fits the room it is centered in, so it
            // ends no lower than a page centered there would, and Up and Down still reach every line of it.
            held != null -> held.coerceIn(0, spaceLeft.coerceAtLeast(0))
            else -> (spaceLeft * spaceAbovePercent / 100).coerceAtLeast(0)
        }
    }
    // A cell is the sections of one column of one row, from where it starts until where the next one does.
    fun startsCell(index: Int) = index == 0 || rows[index] != rows[index - 1] || columns[index] != columns[index - 1]
    var cellCount = 0
    for (index in heights.indices) if (startsCell(index)) cellCount++
    val cellStarts = IntArray(cellCount)
    cellCount = 0
    for (index in heights.indices) if (startsCell(index)) cellStarts[cellCount++] = index
    val cellEnds = IntArray(cellStarts.size) { cell -> if (cell < cellStarts.lastIndex) cellStarts[cell + 1] else heights.size }
    val extraGaps = IntArray(cellStarts.size)
    val spacesLeft = IntArray(cellStarts.size)
    // What the tallest column of each page leaves of it once its gaps are widened, which places every column's top.
    val pageSpacesLeft = IntArray(pageTops.size) { Int.MAX_VALUE }
    for (cell in cellStarts.indices) {
        val cellStart = cellStarts[cell]
        val cellEnd = cellEnds[cell]
        val page = pages[cellStart]
        if (!isSingleRowPage[page]) continue
        val gapCount = (cellStart + 1 until cellEnd).count { sectionOf(it) != sectionOf(it - 1) }
        val freeSpace = max(pageBottoms[page] - pageTops[page], centeredRowHeight) - (bottoms[cellEnd - 1] - pageTops[page])
        val held = heldSpreads?.get(columnKey(rows[cellStart], columns[cellStart]))
        val extraGap = when {
            // A column held where it was keeps its gaps and its top for as long as they still fit its page.
            held != null -> minOf(held.extraGap, if (gapCount == 0) 0 else freeSpace / gapCount)
            // The space above and below the column takes at least as much as every gap in it, or a full column
            // would be justified, its first section against the top of the screen and its last against the bottom.
            else -> minOf(maxExtraSectionGap, freeSpace / (gapCount + 2))
        }
        extraGaps[cell] = extraGap
        spacesLeft[cell] = freeSpace - extraGap * gapCount
        pageSpacesLeft[page] = minOf(pageSpacesLeft[page], spacesLeft[cell])
    }
    val columnSpreads = HashMap<Long, ColumnSpread>()
    for (cell in cellStarts.indices) {
        val cellStart = cellStarts[cell]
        val cellEnd = cellEnds[cell]
        val page = pages[cellStart]
        if (!isSingleRowPage[page]) continue
        val key = columnKey(rows[cellStart], columns[cellStart])
        val held = heldSpreads?.get(key)
        val extraGap = extraGaps[cell]
        // The columns of a page share one top, the row centered as a block by its tallest column: where the eye goes
        // back up to the next column, or to the next page after a turn, its first line is where the last one's was,
        // which columns centered each on their own would scatter.
        val columnTop = if (held != null) {
            held.top.coerceIn(0, spacesLeft[cell].coerceAtLeast(0))
        } else {
            pageSpacesLeft[page].coerceAtLeast(0) * spaceAbovePercent / 100
        }
        columnSpreads[key] = ColumnSpread(top = columnTop, extraGap = extraGap)
        var gapsAbove = 0
        for (index in cellStart until cellEnd) {
            if (index > cellStart && sectionOf(index) != sectionOf(index - 1)) gapsAbove++
            val shift = columnTop + gapsAbove * extraGap
            tops[index] += shift
            bottoms[index] += shift
        }
    }
    for (index in heights.indices) {
        tops[index] += pageShifts[pages[index]]
        bottoms[index] += pageShifts[pages[index]]
    }
    // What a page holds ends where its lowest column now does, which spreading its sections out may have moved.
    val shiftedPageBottoms = pageBottoms.mapIndexed { page, bottom -> if (isSingleRowPage[page]) pageTops[page] else bottom + pageShifts[page] }.toMutableList()
    for (index in heights.indices) {
        if (isSingleRowPage[pages[index]]) shiftedPageBottoms[pages[index]] = max(shiftedPageBottoms[pages[index]], bottoms[index])
    }
    return SongArrangement(
        tops = tops,
        height = max(shiftedPageBottoms.lastOrNull() ?: 0, pageTop + minLastRowHeight),
        dividerTops = dividerTops,
        pageBottoms = shiftedPageBottoms,
        columnSpreads = columnSpreads,
        pageShifts = pageTops.indices.filter { !isSingleRowPage[it] }.associate { pageFirstRows[it] to pageShifts[it] },
    )
}

/**
 * How much of the space left around something centered in a page goes above it, in percent: a little less than half,
 * since what is centered exactly reads as sitting low.
 */
internal const val SPACE_ABOVE_PERCENT = 45
