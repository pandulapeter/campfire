/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PinnedPartTitlesPlacementTest {

    /** A style title a bar tall over a chart 1000 down the page, whose title rests 2 from the top, as tall as the bar. */
    private fun placementAt(scrolled: Int, chartTop: Int = 1000, chartPinTop: Int = 2, chartPinnedBottom: Int = 56) = pinnedPartTitlesPlacementOf(
        scrolled = scrolled,
        chartTop = chartTop,
        styleBottom = 56,
        chartPinTop = chartPinTop,
        chartPinnedBottom = chartPinnedBottom,
        fadeHeight = 24,
    )

    @Test
    fun `the style title stays at the top while its part is scrolled`() {
        listOf(0, 300, 900).forEach { scrolled ->
            val placement = placementAt(scrolled)
            assertEquals(0, placement.styleTop)
            assertEquals(1f, placement.styleOpacity)
            assertEquals(1000 - scrolled, placement.chartTop)
            assertEquals(56f, placement.hiddenHeight)
        }
    }

    @Test
    fun `the chart title is drawn in the page until it reaches the fade under the style title`() {
        assertFalse(placementAt(scrolled = 920).isChartPinned)
        assertTrue(placementAt(scrolled = 921).isChartPinned)
    }

    @Test
    fun `the chart title pushes the style title up and out`() {
        val pushed = placementAt(scrolled = 971)
        assertEquals(-27, pushed.styleTop)
        assertEquals(0.5f, pushed.styleOpacity)
        assertEquals(29, pushed.chartTop)
    }

    @Test
    fun `the chart title rests in the pinned place with the style title gone`() {
        listOf(998, 1500).forEach { scrolled ->
            val placement = placementAt(scrolled)
            assertEquals(2, placement.chartTop)
            assertEquals(0f, placement.styleOpacity)
            assertTrue(placement.isChartPinned)
        }
    }

    @Test
    fun `the page is hidden as far as the title pinned reaches`() {
        assertEquals(56f, placementAt(scrolled = 0, chartPinTop = 48, chartPinnedBottom = 92).hiddenHeight)
        assertEquals(74f, placementAt(scrolled = 948, chartPinTop = 48, chartPinnedBottom = 92).hiddenHeight)
        assertEquals(92f, placementAt(scrolled = 2000, chartPinTop = 48, chartPinnedBottom = 92).hiddenHeight)
    }

    @Test
    fun `a chart not measured yet pins nothing`() {
        val placement = placementAt(scrolled = 500, chartTop = Int.MAX_VALUE)
        assertEquals(0, placement.styleTop)
        assertEquals(1f, placement.styleOpacity)
        assertFalse(placement.isChartPinned)
    }
}
