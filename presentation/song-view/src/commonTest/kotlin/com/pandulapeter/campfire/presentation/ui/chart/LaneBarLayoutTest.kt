/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LaneBarLayoutTest {

    private val metrics = LaneBarMetrics(minBarWidth = 72f, minCellWidth = 16f, cellPadding = 2f, barPadding = 4f)

    /** A row at 360 dp, the window's 16 dp margins taken off either side. */
    private val rowWidth = 328f

    private fun LaneBarLayout.width() = cellWidths.sum() + metrics.barPadding * 2

    /** Whether every cell holds its text, as wide as [textWidths] at the layout's scale, with its padding. */
    private fun LaneBarLayout.holdsEvery(textWidths: List<Float>) =
        textWidths.zip(cellWidths).all { (text, cell) -> cell >= text * textScale + metrics.cellPadding * 2 - 0.01f }

    @Test
    fun `a bar of short names keeps the lane’s width and its text size`() {
        val layout = laneBarLayoutOf(listOf(9f, 4f, 4f, 4f), rowWidth, metrics)
        assertEquals(72f, layout.width(), 0.01f)
        assertEquals(1f, layout.textScale)
        assertEquals(1, layout.cellWidths.distinct().size)
    }

    @Test
    fun `a name a transposition lengthens widens its bar rather than being cut`() {
        val textWidths = listOf(34f, 4f, 4f, 4f)
        val layout = laneBarLayoutOf(textWidths, rowWidth, metrics)
        assertTrue(layout.width() > 72f)
        assertEquals(1f, layout.textScale)
        assertTrue(layout.holdsEvery(textWidths))
    }

    @Test
    fun `a bar of four parts or halves is wider than a bar of one chord`() {
        val one = laneBarLayoutOf(listOf(20f), rowWidth, metrics)
        val four = laneBarLayoutOf(listOf(46f, 30f, 46f, 52f), rowWidth, metrics)
        assertTrue(four.width() > one.width())
        assertTrue(four.holdsEvery(listOf(46f, 30f, 46f, 52f)))
    }

    @Test
    fun `a bar too wide for a row shrinks its text no further than the floor and fits`() {
        val textWidths = listOf(90f, 80f, 90f, 80f)
        val layout = laneBarLayoutOf(textWidths, rowWidth, metrics)
        assertTrue(layout.textScale < 1f && layout.textScale >= MIN_LANE_TEXT_SCALE)
        assertTrue(layout.width() <= rowWidth)
        assertFalse(layout.isWrapping)
        assertTrue(layout.holdsEvery(textWidths))
    }

    @Test
    fun `a bar too wide even at the floor fills the row and breaks its names onto more lines`() {
        val layout = laneBarLayoutOf(listOf(200f, 200f, 200f, 200f), rowWidth, metrics)
        assertEquals(MIN_LANE_TEXT_SCALE, layout.textScale)
        assertTrue(layout.isWrapping)
        assertEquals(rowWidth, layout.width(), 0.01f)
    }

    @Test
    fun `a bar’s fill crosses each part while it is heard however wide its name`() {
        // A bar 100 wide, 10 kept inside either end, its two parts 60 and 20 wide.
        val fillAt = { fraction: Float -> laneBarFillEndOf(width = 100f, padding = 10f, cellWidths = listOf(60f, 20f), fraction = fraction) }
        assertEquals(0f, fillAt(0f), 0.01f)
        assertEquals(35f, fillAt(0.25f), 0.01f)
        assertEquals(70f, fillAt(0.5f), 0.01f)
        assertEquals(85f, fillAt(0.75f), 0.01f)
        assertEquals(100f, fillAt(1f), 0.01f)
    }
}
