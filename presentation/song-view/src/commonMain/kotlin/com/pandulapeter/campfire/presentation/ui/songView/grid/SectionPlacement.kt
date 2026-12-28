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

import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.songView.TabLayout
import com.pandulapeter.campfire.presentation.ui.songView.model.SongUnits
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection

/**
 * How wide every column, cell and unit of a decided grid is, worked out before the units are measured at those widths:
 * [cellWidths] what a cell shows, [slotWidths] the room a row is centered by ([slotWidthsOf]).
 */
internal class SectionWidths(
    val columnWidths: IntArray,
    val cellWidths: Array<IntArray>,
    val slotWidths: Array<IntArray>,
    val unitWidths: IntArray,
)

/** The widths of [decided] laid out [layoutWidth] wide. */
internal fun SongGridSearch.sectionWidthsOf(decided: DecidedGrid, layoutWidth: Int): SectionWidths {
    val grid = decided.grid
    val unitCount = units.unitSections.size
    val columnWidths = IntArray(unitCount) { grid.columnWidthOf(it, layoutWidth) }
    // A column is only as wide as the widest thing in it, up to the width it was given. Only a card needs its width
    // to decide the grid; everything else wraps at the column's width, which is the same height at any width it fits
    // in, so the widths of the rest are only asked for here, once, for the grid that won.
    val cellWidths = Array(grid.columnCounts.size) { row -> IntArray(grid.columnCounts[row]) }
    for (unit in 0 until unitCount) {
        val row = grid.rows[unit]
        val columnWidth = columnWidths[unit]
        val contentWidth = if (units.cardStarts[units.unitSections[unit]] >= 0) {
            unitWidthFor(unit, columnWidth)
        } else {
            minOf(columnWidth, maxWidthOf(unit))
        }
        cellWidths[row][grid.columns[unit]] = maxOf(cellWidths[row][grid.columns[unit]], contentWidth)
    }
    // The pages of a single column are one column cut into screens, so its lines start at the same edge on all of them.
    if (grid.sharesKeyline) {
        val singleColumnWidth = cellWidths.indices.filter { grid.columnCounts[it] == 1 }.maxOfOrNull { cellWidths[it][0] } ?: 0
        cellWidths.forEachIndexed { row, widths -> if (grid.columnCounts[row] == 1) widths[0] = singleColumnWidth }
    }
    val slotWidths = slotWidthsOf(grid, columnWidths, cellWidths)
    // A card narrower than its cell keeps its own width; everything else takes the cell's, so that its lines, which
    // take their direction from their own content, start at the same edge as the other lines of the cell. In a wide row,
    // where every section has a width of its own, a section is as wide as its widest line instead, every chunk of it
    // alike, so that it can be centered whole.
    val unitWidths = IntArray(unitCount) { unit ->
        val section = units.unitSections[unit]
        when {
            units.cardStarts[section] >= 0 -> unitWidthFor(unit, columnWidths[unit])
            grid.wideRows[grid.rows[unit]] -> minOf(columnWidths[unit], sectionMaxWidthOf(section))
            else -> cellWidths[grid.rows[unit]][grid.columns[unit]]
        }
    }
    return SectionWidths(columnWidths = columnWidths, cellWidths = cellWidths, slotWidths = slotWidths, unitWidths = unitWidths)
}

/**
 * The room every cell of [grid] is placed by. A column is as wide as its widest line needs before it wraps, up to the
 * [columnWidths] it was given, on every page alike ([cellWidths] of the rows with as many columns), so that the columns
 * stand close together rather than each at the start of a wide empty slot, and stay where they are as a page is turned.
 * Never by where the lines happen to wrap, which jumps back and forth as the text grows, and would move the columns
 * sideways with it. The columns of a strip fill the view, and a song in a single column keeps its start edge however short
 * its lines (the editor's Visual pane would move as they are typed), so both keep the width they were given; a wide row has
 * sections as wide as each needs.
 */
private fun slotWidthsOf(grid: SectionGrid, columnWidths: IntArray, cellWidths: Array<IntArray>): Array<IntArray> {
    if (grid.isStrip || grid.sharesKeyline || grid.columnCounts.all { it == 1 }) {
        val slotWidths = Array(grid.columnCounts.size) { row -> if (grid.wideRows[row]) cellWidths[row].copyOf() else IntArray(grid.columnCounts[row]) }
        for (unit in columnWidths.indices) {
            val slots = slotWidths[grid.rows[unit]]
            if (!grid.wideRows[grid.rows[unit]]) slots[grid.columns[unit]] = maxOf(slots[grid.columns[unit]], columnWidths[unit])
        }
        return slotWidths
    }
    val rowsByColumnCount = grid.columnCounts.indices.filter { !grid.wideRows[it] }.groupBy { grid.columnCounts[it] }
    return Array(grid.columnCounts.size) { row ->
        IntArray(grid.columnCounts[row]) { column ->
            // A column left empty takes no room at all.
            if (grid.wideRows[row] || cellWidths[row][column] == 0) {
                cellWidths[row][column]
            } else {
                rowsByColumnCount.getValue(grid.columnCounts[row]).maxOf { cellWidths[it][column] }
            }
        }
    }
}

/**
 * Where the decided grid puts every unit and every card, and whether the song is scrolled by its rows; [width] is how wide
 * the layout is, [unitWidths] each unit, and [columnStops] where a strip's columns start (see [placeStrip]), none for any
 * other grid; [stripSpans] are where each unit of a strip starts and ends, counted from the song's start edge as its stops are.
 */
internal class SectionPlacement(
    val isScrolledByRow: Boolean,
    val isPaddedToViewport: Boolean,
    val arrangement: SongArrangement,
    val positions: Array<IntOffset>,
    val cards: List<Pair<Int, IntRect>>,
    val width: Int,
    val unitWidths: IntArray,
    val columnStops: List<Int> = emptyList(),
    val stripSpans: List<IntRange> = emptyList(),
)

/**
 * Places the units of [grid], measured [unitHeights] tall at the [widths] they were given, under [dividerHeight] tall
 * dividers: every pixel value is the layout's, [rowViewportHeight] null where the scroll does not rest on the rows.
 * [layoutDirection] is the song's, which orders the columns and the start edge of a cell; [isInsetAtLeft] says which
 * edge the step buttons' inset is on, the end of the screen's own direction, which may be the song's start.
 */
internal fun placeSections(
    grid: SectionGrid,
    widths: SectionWidths,
    unitHeights: IntArray,
    dividerHeight: Int,
    units: SongUnits,
    piecePadding: IntArray,
    width: Int,
    layoutWidth: Int,
    isInset: Boolean,
    endInsetPx: Int,
    columnGapPx: Int,
    sectionGapPx: Int,
    rowGapPx: Int,
    availableHeightPx: Int,
    rowViewportHeight: Int?,
    rowViewportTopPaddingPx: Int,
    rowViewportBottomPaddingPx: Int,
    layoutDirection: LayoutDirection,
    isInsetAtLeft: Boolean,
    maxExtraSectionGapPx: Int,
    heldSpreads: ColumnSpreads?,
    heldPageShifts: Map<Int, Int>?,
): SectionPlacement {
    if (grid.isStrip) {
        return placeStrip(
            grid = grid,
            widths = widths,
            unitHeights = unitHeights,
            units = units,
            piecePadding = piecePadding,
            width = width,
            isInset = isInset,
            endInsetPx = endInsetPx,
            columnGapPx = columnGapPx,
            sectionGapPx = sectionGapPx,
            rowGapPx = rowGapPx,
            layoutDirection = layoutDirection,
            isInsetAtLeft = isInsetAtLeft,
        )
    }
    val slotWidths = widths.slotWidths
    val unitWidths = widths.unitWidths
    val hasSeveralPages = grid.pageCount > 1
    // A single column that is not paged has no rows to tell apart, so it is laid out as one, without dividers or space
    // under it. Rows read across only scroll where they are taller than the screen, or where there are several pages of
    // them, each followed by the rest of the screen. A song of one page that fits the screen is left as it is: space
    // under it would only make it scrollable.
    val isScrolledByRow = (hasSeveralPages || grid.columnCounts.any { it > 1 }) && (
        grid.arrange(unitHeights, sectionGapPx, rowGapPx, unitSections = units.unitSections, piecePadding = piecePadding).height > availableHeightPx ||
            hasSeveralPages && rowViewportHeight != null
        )
    val cellStarts = cellStartsOf(grid, slotWidths, width, layoutWidth, isInset, endInsetPx, columnGapPx, layoutDirection, isInsetAtLeft)
    val isPaddedToViewport = isScrolledByRow && rowViewportHeight != null
    val rowViewportHeightPx = if (isPaddedToViewport) rowViewportHeight else 0
    // How much of the viewport a row has with the scroll resting on the divider above it: measured from the row's top
    // rather than from where the scroll rests (the bottom of its divider), and less what the scroll holds below this.
    val readableRowHeight = if (isPaddedToViewport) {
        rowViewportHeightPx - rowGapPx / 2 + (dividerHeight - dividerHeight / 2) - rowViewportBottomPaddingPx
    } else {
        0
    }
    // A song read whole is spread over the room it was decided for, or what the screen shows of it while that is less -
    // the metronome panel or the app bar on their way in - so that spreading it never makes it scroll.
    val wholeSongHeight = if (!isScrolledByRow && rowViewportHeight != null && availableHeightPx > 0) {
        minOf(availableHeightPx, rowViewportHeight - rowViewportTopPaddingPx - rowViewportBottomPaddingPx)
    } else {
        0
    }
    val arrangement = grid.arrange(
        heights = unitHeights,
        sectionGap = sectionGapPx,
        rowGap = rowGapPx,
        // Resting on a divider, half a row gap above its row, the viewport ends half a row gap short of the next row's
        // divider, so that the divider stays out of it too.
        minRowPitch = if (isPaddedToViewport) rowViewportHeightPx + rowGapPx else 0,
        minLastRowHeight = readableRowHeight,
        centeredRowHeight = maxOf(readableRowHeight, wholeSongHeight),
        // A song turned by page starts every one of them at the top, where the eye goes after a turn, and leaves what is
        // empty under it; one read whole has no other page to line up with, and is centered.
        spaceAbovePercent = if (isPaddedToViewport) 0 else SPACE_ABOVE_PERCENT,
        maxExtraSectionGap = maxExtraSectionGapPx,
        heldSpreads = heldSpreads,
        heldPageShifts = heldPageShifts,
        unitSections = units.unitSections,
        piecePadding = piecePadding,
    )
    val wideRowWidths = unitHeights.indices.filter { grid.wideRows[grid.rows[it]] }.groupBy { grid.rows[it] }
        .mapValues { (_, sections) -> sections.maxOf { unitWidths[it] } }
    val positions = Array(unitHeights.size) { index ->
        val row = grid.rows[index]
        val column = grid.columns[index]
        val cellStart = cellStarts[row][column]
        // What is narrower than its slot sits at the slot's start, which is its right edge in a right to left layout. A
        // wide row is a single column of sections as wide as each needs, centered in it as one block by the widest: each
        // centered on its own would start the lines of every one somewhere else.
        val blockWidth = if (grid.wideRows[row]) wideRowWidths.getValue(row) else slotWidths[row][column]
        val blockStart = cellStart + (slotWidths[row][column] - blockWidth) / 2
        val x = if (layoutDirection == LayoutDirection.Rtl) blockStart + blockWidth - unitWidths[index] else blockStart
        IntOffset(x = x, y = arrangement.tops[index])
    }
    return SectionPlacement(
        isScrolledByRow = isScrolledByRow,
        isPaddedToViewport = isPaddedToViewport,
        arrangement = arrangement,
        positions = positions,
        cards = cardBoundsOf(grid, units, positions, unitHeights, unitWidths, piecePadding),
        width = width,
        unitWidths = unitWidths,
    )
}

/**
 * Where every cell of [grid] starts, [slotWidths] wide: the cells of a row close together in the middle of the width, a row of
 * fewer columns than the fullest (the last page, as a rule) packed from the start edge of the fullest one, or every row
 * in one block where the grid shares a keyline. The first column is at the start edge of [layoutDirection], the song's;
 * the inset of [endInsetPx] is on the left where [isInsetAtLeft], whichever way the song reads.
 */
internal fun cellStartsOf(
    grid: SectionGrid,
    slotWidths: Array<IntArray>,
    width: Int,
    layoutWidth: Int,
    isInset: Boolean,
    endInsetPx: Int,
    columnGapPx: Int,
    layoutDirection: LayoutDirection,
    isInsetAtLeft: Boolean,
): Array<IntArray> {
    val isLtr = layoutDirection == LayoutDirection.Ltr

    /** Lays [widths] out from [start] towards the right, the first column leftmost only where the song reads from the left. */
    fun packed(widths: IntArray, start: Int, gap: Int): IntArray {
        var x = start
        val starts = IntArray(widths.size)
        for (column in if (isLtr) widths.indices else widths.indices.reversed()) {
            starts[column] = x
            if (widths[column] > 0) x += widths[column] + gap
        }
        return starts
    }
    // The columns of a row stand together as one block in the middle, never closer than a column gap nor further apart
    // than MAX_SPREAD_COLUMN_GAPS of them: an even share of a wide row's space would put it between two verses, and the
    // eye would lose the next column's first line. The whole width is shared out wherever that keeps the row out of the edge left to the buttons, and only
    // the rest of it otherwise.
    fun spacedEvenly(widths: IntArray, regionStart: Int, regionWidth: Int): IntArray {
        val shownCount = widths.count { it > 0 }
        val freeSpace = (regionWidth - widths.sum()).coerceAtLeast(0)
        val gap = (freeSpace / (shownCount + 1)).coerceIn(columnGapPx, columnGapPx * MAX_SPREAD_COLUMN_GAPS)
        // A column left empty takes no room at all.
        return packed(widths, start = regionStart + ((freeSpace - gap * (shownCount - 1).coerceAtLeast(0)) / 2).coerceAtLeast(0), gap = gap)
    }
    fun startsOf(widths: IntArray): IntArray {
        val acrossWholeWidth = spacedEvenly(widths, regionStart = 0, regionWidth = width)
        val rowEnd = widths.indices.filter { widths[it] > 0 }.maxOfOrNull { acrossWholeWidth[it] + widths[it] } ?: 0
        val rowStart = widths.indices.filter { widths[it] > 0 }.minOfOrNull { acrossWholeWidth[it] } ?: 0
        return when {
            !isInset -> acrossWholeWidth
            !isInsetAtLeft && rowEnd <= layoutWidth -> acrossWholeWidth
            isInsetAtLeft && rowStart >= endInsetPx -> acrossWholeWidth
            !isInsetAtLeft -> spacedEvenly(widths, regionStart = 0, regionWidth = layoutWidth)
            else -> spacedEvenly(widths, regionStart = endInsetPx, regionWidth = layoutWidth)
        }
    }
    return if (grid.sharesKeyline) {
        // Every row is placed in one block centered as a whole: a single column's rows at its start edge, and a pair of
        // narrow sections with the first there too and the second from the middle of the block, or as far from the
        // first as a column gap where that is further.
        val blockWidth = slotWidths.maxOfOrNull { widths -> widths.sum() + columnGapPx * (widths.size - 1) } ?: 0
        val blockStart = startsOf(intArrayOf(blockWidth)).first()
        Array(slotWidths.size) { row ->
            val widths = slotWidths[row]
            IntArray(widths.size) { column ->
                val offset = if (column == 0) {
                    0
                } else {
                    maxOf(widths[0] + columnGapPx, (blockWidth + columnGapPx) / 2).coerceAtMost(blockWidth - widths[column])
                }
                if (isLtr) blockStart + offset else blockStart + blockWidth - offset - widths[column]
            }
        }
    } else {
        val starts = Array(slotWidths.size) { row -> startsOf(slotWidths[row]) }
        fun shownCount(row: Int) = slotWidths[row].count { it > 0 }
        // A row of fewer columns starts where the columns of the fullest one do, rather than spread out on its own: a
        // last page of one column would otherwise sit in the middle of the screen, away from where every page before it
        // started. A wide row is a staff of tablature centered whole, and is left so.
        val fullRow = slotWidths.indices.filter { !grid.wideRows[it] }.maxByOrNull(::shownCount) ?: return starts
        val fullColumns = slotWidths[fullRow].indices.filter { slotWidths[fullRow][it] > 0 }
        val fullStart = fullColumns.minOfOrNull { starts[fullRow][it] } ?: return starts
        val fullEnd = fullColumns.maxOf { starts[fullRow][it] + slotWidths[fullRow][it] }
        val regionStart = if (isInset && isInsetAtLeft) endInsetPx else 0
        val regionEnd = if (isInset && !isInsetAtLeft) layoutWidth else width
        for (row in slotWidths.indices) {
            if (grid.wideRows[row] || shownCount(row) >= shownCount(fullRow)) continue
            val widths = slotWidths[row]
            val blockWidth = widths.sum() + columnGapPx * (shownCount(row) - 1).coerceAtLeast(0)
            val blockStart = if (isLtr) fullStart else fullEnd - blockWidth
            starts[row] = packed(widths, start = blockStart.coerceAtMost(regionEnd - blockWidth).coerceAtLeast(regionStart), gap = columnGapPx)
        }
        starts
    }
}

/**
 * The card of every piece of a section drawn on one, by its number in the song's cards, and where it is placed: over
 * the piece's units at [positions], reaching over the padding the arrangement leaves at a cut.
 */
internal fun cardBoundsOf(
    grid: SectionGrid,
    units: SongUnits,
    positions: Array<IntOffset>,
    unitHeights: IntArray,
    unitWidths: IntArray,
    piecePadding: IntArray,
): List<Pair<Int, IntRect>> {
    val unitCount = units.unitSections.size
    // Every piece of a section on a card - the whole section, where it is not cut - is drawn on a card of its own,
    // which reaches over the padding the arrangement leaves at a cut: the piece's card, and where it is placed.
    val cards = mutableListOf<Pair<Int, IntRect>>()
    var pieceStart = 0
    var piece = 0
    for (index in 0 until unitCount) {
        val section = units.unitSections[index]
        val isLastOfSection = index == units.sectionStarts[section + 1] - 1
        if (!isLastOfSection && grid.rows[index + 1] == grid.rows[index] && grid.columns[index + 1] == grid.columns[index]) continue
        if (units.cardStarts[section] >= 0) {
            val top = positions[pieceStart].y - if (pieceStart > units.sectionStarts[section]) piecePadding[section] else 0
            val bottom = positions[index].y + unitHeights[index] + if (isLastOfSection) 0 else piecePadding[section]
            val left = positions[pieceStart].x
            cards += (units.cardStarts[section] + piece) to IntRect(left, top, left + unitWidths[pieceStart], bottom)
        }
        piece = if (isLastOfSection) 0 else piece + 1
        pieceStart = index + 1
    }
    return cards
}

/**
 * Where the scroll rests on each row of [placement] and where each ends, with the stops the song is stepped through,
 * a section's [fadePx] above it; a strip's are its columns (see [stripRowsOf]), counted from the start edge of the song,
 * whose [layoutDirection] it is.
 */
internal fun songRowsOf(
    grid: SectionGrid,
    units: SongUnits,
    placement: SectionPlacement,
    unitHeights: IntArray,
    dividerHeight: Int,
    fadePx: Int,
    layoutDirection: LayoutDirection,
): SongRows {
    if (grid.isStrip) return stripRowsOf(grid, units, placement, readsLeftwards = layoutDirection == LayoutDirection.Rtl)
    val arrangement = placement.arrangement
    val isScrolledByRow = placement.isScrolledByRow
    val unitCount = units.unitSections.size
    val sectionCount = units.sectionStarts.size - 1
    val dividerTops = arrangement.dividerTops
    val dividerBottoms = dividerTops.map { it - dividerHeight / 2 + dividerHeight }
    // The first row has no divider above it, and is rested on at its own top.
    val restingOffsets = if (dividerBottoms.isEmpty()) dividerBottoms else listOf(0) + dividerBottoms
    // A song read in rows is stepped through by their pages, however many sections each column holds: stepping to
    // every section would stop in the middle of a row. A single row has no stops of its own, and is stepped through
    // by its sections.
    val isSteppedByRow = isScrolledByRow && restingOffsets.isNotEmpty()
    val singleColumnUnits = (0 until unitCount).filter { grid.columnCounts[grid.rows[it]] == 1 }
    return SongRows(
        restingOffsets = restingOffsets,
        bottoms = if (dividerBottoms.isEmpty()) emptyList() else arrangement.pageBottoms,
        // A section is stepped to as far above it as the song fades out under the top of the screen, so that it
        // starts where that fade ends and is read whole, its label included. The first one's stop is above the
        // top of this layout, which whoever is handed them clamps to the top of the song.
        stepOffsets = if (isSteppedByRow) {
            restingOffsets
        } else {
            List(sectionCount) { section -> arrangement.tops[units.sectionStarts[section]] - fadePx }
        },
        stepSections = if (isSteppedByRow) {
            grid.columnCounts.indices.filter(grid::startsPage).map { row -> units.unitSections[grid.rows.indexOfFirst { it == row }] }
        } else {
            List(sectionCount) { it }
        },
        isSteppedByRow = isSteppedByRow,
        // Only a single column is paged through by its lines: a row of several is never taller than the screen,
        // and a pair of narrow sections that runs a page on past it is paged through by the screen.
        lineTops = singleColumnUnits.map { arrangement.tops[it] },
        lineBottoms = singleColumnUnits.map { arrangement.tops[it] + unitHeights[it] },
        lineSections = singleColumnUnits.map { units.unitSections[it] },
        playedLines = singleColumnUnits.map { units.playedLineCount[it] },
        timingSections = units.timingSections,
        pieces = List(unitCount) { unit ->
            SongPiece(
                start = arrangement.tops[unit],
                end = arrangement.tops[unit] + unitHeights[unit],
                section = units.unitSections[unit],
                items = units.itemRanges[unit],
                playedLines = units.playedLineCount[unit],
            )
        },
        tabLayout = TabLayout(placement.unitWidths),
    )
}

/**
 * How many column gaps apart the columns of a row are at the most when it has room to spread out (`cellStartsOf`): about
 * what a laptop's window leaves between two columns, so that a 4K or an ultrawide screen sets the song as one does.
 */
internal const val MAX_SPREAD_COLUMN_GAPS = 2
