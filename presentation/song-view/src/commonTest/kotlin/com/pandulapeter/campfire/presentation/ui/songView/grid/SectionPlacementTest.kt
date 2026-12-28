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

import com.pandulapeter.campfire.presentation.ui.songView.model.SongUnits
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SectionPlacementTest {

    private val oneRowOfTwo = SectionGrid(rows = intArrayOf(0, 0), columns = intArrayOf(0, 1), columnCounts = intArrayOf(2))

    private fun cellStarts(
        grid: SectionGrid,
        cellWidths: Array<IntArray>,
        width: Int = 1_000,
        layoutWidth: Int = width,
        isInset: Boolean = false,
        endInset: Int = 0,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        isInsetAtLeft: Boolean = layoutDirection == LayoutDirection.Rtl,
    ) = cellStartsOf(grid, cellWidths, width, layoutWidth, isInset, endInset, SECTION_GAP, layoutDirection, isInsetAtLeft)

    private fun place(
        grid: SectionGrid,
        units: SongUnits,
        unitHeights: IntArray,
        cellWidths: Array<IntArray>,
        unitWidths: IntArray,
        slotWidths: Array<IntArray> = cellWidths,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        piecePadding: IntArray = IntArray(units.sectionStarts.size - 1),
    ) = placeSections(
        grid = grid,
        widths = SectionWidths(columnWidths = unitWidths, cellWidths = cellWidths, slotWidths = slotWidths, unitWidths = unitWidths),
        unitHeights = unitHeights,
        dividerHeight = 0,
        units = units,
        piecePadding = piecePadding,
        width = 1_000,
        layoutWidth = 1_000,
        isInset = false,
        endInsetPx = 0,
        columnGapPx = SECTION_GAP,
        sectionGapPx = SECTION_GAP,
        rowGapPx = ROW_GAP,
        availableHeightPx = 2_000,
        rowViewportHeight = null,
        rowViewportTopPaddingPx = 0,
        rowViewportBottomPaddingPx = 0,
        layoutDirection = layoutDirection,
        isInsetAtLeft = layoutDirection == LayoutDirection.Rtl,
        maxExtraSectionGapPx = 0,
        heldSpreads = null,
        heldPageShifts = null,
    )

    @Test
    fun `the columns of a row with little room share it evenly`() {
        val starts = cellStarts(oneRowOfTwo, arrayOf(intArrayOf(100, 200)), width = 390).single()
        val before = starts[0]
        val between = starts[1] - (starts[0] + 100)
        val after = 390 - (starts[1] + 200)
        assertTrue(abs(before - between) <= 1 && abs(after - between) <= 1, starts.toList().toString())
    }

    @Test
    fun `the sections of a wide row start at one edge - mirrored in a right to left layout`() {
        val grid = SectionGrid(IntArray(2), IntArray(2), intArrayOf(1), wideRows = booleanArrayOf(true))
        val units = songUnitsOf(listOf(listOf(listOf(100)), listOf(listOf(100))))
        val cellWidths = arrayOf(intArrayOf(800))
        val ltr = place(grid, units, intArrayOf(100, 100), cellWidths, intArrayOf(800, 300))
        assertEquals(listOf(100, 100), ltr.positions.map { it.x })
        val rtl = place(grid, units, intArrayOf(100, 100), cellWidths, intArrayOf(800, 300), layoutDirection = LayoutDirection.Rtl)
        assertEquals(listOf(100, 600), rtl.positions.map { it.x })
    }

    @Test
    fun `the columns of a row on a wide screen stay one block in the middle`() {
        val starts = cellStarts(oneRowOfTwo, arrayOf(intArrayOf(100, 200)), width = 10_000).single()
        val between = starts[1] - (starts[0] + 100)
        assertEquals(SECTION_GAP * MAX_SPREAD_COLUMN_GAPS, between)
        val before = starts[0]
        val after = 10_000 - (starts[1] + 200)
        assertTrue(abs(before - after) <= 1, starts.toList().toString())
    }

    @Test
    fun `a card narrower than its cell sits at the cell’s start - mirrored in a right to left layout`() {
        val units = songUnitsOf(listOf(listOf(listOf(100)), listOf(listOf(100))), cardSections = setOf(0))
        val cellWidths = arrayOf(intArrayOf(300, 300))
        val unitWidths = intArrayOf(200, 300)
        val starts = cellStarts(oneRowOfTwo, cellWidths).single()
        val ltr = place(oneRowOfTwo, units, intArrayOf(100, 100), cellWidths, unitWidths)
        assertEquals(starts[0], ltr.positions[0].x)
        val rtl = place(oneRowOfTwo, units, intArrayOf(100, 100), cellWidths, unitWidths, layoutDirection = LayoutDirection.Rtl)
        assertEquals(starts[1] + 300 - 200, rtl.positions[0].x)
        assertEquals(ltr.positions[0].x, rtl.positions[1].x)
    }

    @Test
    fun `a row of fewer columns starts where the fullest row does - mirrored in a right to left layout`() {
        val grid = SectionGrid(rows = intArrayOf(0, 0, 0, 1), columns = intArrayOf(0, 1, 2, 0), columnCounts = intArrayOf(3, 1))
        val slotWidths = arrayOf(intArrayOf(300, 300, 300), intArrayOf(300))
        val ltr = cellStarts(grid, slotWidths)
        assertEquals(ltr[0][0], ltr[1][0])
        val rtl = cellStarts(grid, slotWidths, layoutDirection = LayoutDirection.Rtl)
        assertEquals(rtl[0][0], rtl[1][0])
        assertTrue(rtl[0][0] > rtl[0][1] && rtl[0][1] > rtl[0][2], rtl[0].toList().toString())
    }

    @Test
    fun `columns narrowed by what they show stay where the width they were given puts them`() {
        val units = songUnitsOf(listOf(listOf(listOf(100)), listOf(listOf(100))))
        val slotWidths = arrayOf(intArrayOf(400, 400))
        val wide = place(oneRowOfTwo, units, intArrayOf(100, 100), arrayOf(intArrayOf(380, 390)), intArrayOf(380, 390), slotWidths)
        val narrow = place(oneRowOfTwo, units, intArrayOf(100, 100), arrayOf(intArrayOf(250, 300)), intArrayOf(250, 300), slotWidths)
        assertEquals(wide.positions.map { it.x }, narrow.positions.map { it.x })
    }

    @Test
    fun `an inset row keeps out of the step buttons’ edge only where it would reach under them`() {
        val narrow = SectionGrid(rows = intArrayOf(0), columns = intArrayOf(0), columnCounts = intArrayOf(1))
        assertEquals(
            cellStarts(narrow, arrayOf(intArrayOf(400))).single().toList(),
            cellStarts(narrow, arrayOf(intArrayOf(400)), layoutWidth = 900, isInset = true, endInset = 100).single().toList(),
        )
        val wide = cellStarts(oneRowOfTwo, arrayOf(intArrayOf(400, 400)), layoutWidth = 900, isInset = true, endInset = 100).single()
        assertTrue(wide[1] + 400 <= 900, wide.toList().toString())
        val rtl = cellStarts(oneRowOfTwo, arrayOf(intArrayOf(400, 400)), layoutWidth = 900, isInset = true, endInset = 100, layoutDirection = LayoutDirection.Rtl).single()
        assertTrue(rtl.min() >= 100, rtl.toList().toString())
    }

    @Test
    fun `a right-to-left song starts from the right column and keeps out of the buttons on the screen’s own end edge`() {
        val ltr = cellStarts(oneRowOfTwo, arrayOf(intArrayOf(400, 400))).single()
        val rtl = cellStarts(oneRowOfTwo, arrayOf(intArrayOf(400, 400)), layoutDirection = LayoutDirection.Rtl).single()
        assertEquals(ltr.reversed(), rtl.toList())
        val inLeftToRightScreen = cellStarts(
            oneRowOfTwo,
            arrayOf(intArrayOf(400, 400)),
            layoutWidth = 900,
            isInset = true,
            endInset = 100,
            layoutDirection = LayoutDirection.Rtl,
            isInsetAtLeft = false,
        ).single()
        assertTrue(inLeftToRightScreen[0] > inLeftToRightScreen[1] && inLeftToRightScreen.max() + 400 <= 900, inLeftToRightScreen.toList().toString())
    }

    @Test
    fun `the pages of a single column share one start edge and a pair of narrow sections splits it in the middle`() {
        val grid = SectionGrid(
            rows = intArrayOf(0, 1, 2, 2),
            columns = intArrayOf(0, 0, 0, 1),
            columnCounts = intArrayOf(1, 1, 2),
            sharesKeyline = true,
        )
        val starts = cellStarts(grid, arrayOf(intArrayOf(300), intArrayOf(300), intArrayOf(100, 100)))
        assertEquals(starts[0][0], starts[1][0])
        assertEquals(starts[0][0], starts[2][0])
        assertEquals(starts[0][0] + (300 + SECTION_GAP) / 2, starts[2][1])
    }

    @Test
    fun `a card cut across two columns is two cards - each padded at the cut`() {
        val units = songUnitsOf(listOf(listOf(listOf(100), listOf(100))), cardSections = setOf(0))
        val positions = arrayOf(IntOffset(0, 0), IntOffset(500, 0))
        val cards = cardBoundsOf(oneRowOfTwo, units, positions, unitHeights = intArrayOf(100, 100), unitWidths = intArrayOf(200, 200), piecePadding = intArrayOf(10))
        assertEquals(listOf(0 to IntRect(0, 0, 200, 110), 1 to IntRect(500, -10, 700, 100)), cards)
    }

    @Test
    fun `a song stepped by its sections stops a fade above each one`() {
        val grid = SectionGrid(rows = intArrayOf(0, 0), columns = intArrayOf(0, 0), columnCounts = intArrayOf(1))
        val units = songUnitsOf(listOf(listOf(listOf(100)), listOf(listOf(100))))
        val arrangement = grid.arrange(intArrayOf(100, 100), SECTION_GAP, ROW_GAP)
        val rows = songRowsOf(grid, units, placementOf(arrangement, isScrolledByRow = false), unitHeights = intArrayOf(100, 100), dividerHeight = 0, fadePx = 30, layoutDirection = LayoutDirection.Ltr)
        assertEquals(listOf(arrangement.tops[0] - 30, arrangement.tops[1] - 30), rows.stepOffsets)
        assertEquals(listOf(0, 1), rows.stepSections)
        assertEquals(listOf(200, 200), rows.tabLayout.pieceWidths.toList())
    }

    @Test
    fun `a song read in rows rests at the top and under every divider`() {
        val grid = SectionGrid(rows = intArrayOf(0, 1), columns = intArrayOf(0, 0), columnCounts = intArrayOf(2, 2))
        val units = songUnitsOf(listOf(listOf(listOf(100)), listOf(listOf(100))))
        val arrangement = grid.arrange(intArrayOf(100, 100), SECTION_GAP, ROW_GAP)
        val rows = songRowsOf(grid, units, placementOf(arrangement, isScrolledByRow = true), unitHeights = intArrayOf(100, 100), dividerHeight = 4, fadePx = 30, layoutDirection = LayoutDirection.Ltr)
        assertEquals(listOf(0) + arrangement.dividerTops.map { it + 2 }, rows.restingOffsets)
        assertEquals(rows.restingOffsets, rows.stepOffsets)
        assertTrue(rows.isSteppedByRow)
    }

    private fun placementOf(arrangement: SongArrangement, isScrolledByRow: Boolean) = SectionPlacement(
        isScrolledByRow = isScrolledByRow,
        isPaddedToViewport = false,
        arrangement = arrangement,
        positions = emptyArray(),
        cards = emptyList(),
        width = 0,
        unitWidths = intArrayOf(200, 200),
    )
}
