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
import kotlin.test.assertTrue

class LaneSectionLayoutTest {

    private val metrics = LaneBarMetrics(minBarWidth = 72f, minCellWidth = 16f, cellPadding = 2f, barPadding = 4f)
    private val gap = 4f

    /** A row at 360 dp, the window’s 16 dp margins taken off either side: four bars of the least width with their gaps. */
    private val phone = 328f

    /** A bar of one chord, which the least width holds. */
    private val plain = listOf(20f)

    /** A bar of two long names, 108 wide by itself: wider than a unit a phone’s row holds four of. */
    private val wide = listOf(46f, 46f)

    private fun layoutOf(vararg lines: List<List<Float>>, maxWidth: Float = phone) = laneSectionLayoutOf(lines.toList(), maxWidth, gap, metrics)

    private fun List<PlacedLaneBar>.rows() = map { it.row }

    @Test
    fun `plain bars are as wide as each other and four stand on a row`() {
        val line = layoutOf(List(4) { plain }).single()
        assertEquals(listOf(72f), line.map { it.width }.distinct())
        assertEquals(listOf(0, 0, 0, 0), line.rows())
        assertEquals(listOf(0f, 76f, 152f, 228f), line.map { it.x })
    }

    @Test
    fun `every bar of a section is as wide as its widest and stands in the columns of the lines above`() {
        val lines = layoutOf(listOf(plain, plain, wide, plain), List(4) { plain }, maxWidth = 800f)
        assertEquals(listOf(108f), lines.flatten().map { it.width }.distinct())
        assertEquals(listOf(0, 0, 0, 0), lines[0].rows())
        assertEquals(lines[0].map { it.x }, lines[1].map { it.x })
    }

    @Test
    fun `a wide bar on a narrow row widens every bar and each line is two and two wherever it stands`() {
        for (at in 0 until 4) {
            val lines = layoutOf(List(4) { if (it == at) wide else plain }, List(4) { plain })
            assertEquals(listOf(108f), lines.flatten().map { it.width }.distinct(), "the wide bar at $at")
            lines.forEach { line ->
                assertEquals(listOf(0, 0, 1, 1), line.rows())
                assertEquals(listOf(0f, 112f, 0f, 112f), line.map { it.x })
            }
        }
    }

    @Test
    fun `five bars that fit four to a row are three and two`() {
        val line = layoutOf(List(5) { plain }).single()
        assertEquals(listOf(0, 0, 0, 1, 1), line.rows())
    }

    @Test
    fun `a widened bar shares its extra among its cells and holds its names`() {
        val line = layoutOf(listOf(listOf(9f, 4f), wide), maxWidth = 800f).single()
        assertEquals(line[1].width, line[0].width)
        assertEquals(line[0].width, line[0].layout.cellWidths.sum() + metrics.barPadding * 2, 0.01f)
        assertEquals(1, line[0].layout.cellWidths.distinct().size)
    }

    @Test
    fun `a bar that fills a row puts every bar of its section on a row of its own and as wide`() {
        val huge = listOf(150f, 150f)
        val lines = layoutOf(listOf(plain, huge, plain), List(2) { plain })
        assertEquals(listOf(0, 1, 2), lines[0].rows())
        assertEquals(1, lines.flatten().map { it.width }.distinct().size)
        assertTrue(lines[0][1].width <= phone)
    }
}
