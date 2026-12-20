/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.ScrollState
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WindowedRowsTest {

    @Test
    fun `the rows of a section of a song stay together`() {
        val rows = List(40) { it }
        assertEquals(listOf(rows), rowRunsOf(rows))
    }

    @Test
    fun `the rows of a block of thousands are cut into short runs holding each row once in order`() {
        val rows = List(2_001) { it }
        val runs = rowRunsOf(rows)
        assertEquals(rows, runs.flatten())
        assertTrue(runs.all { it.size <= 40 })
    }

    @Test
    fun `the page is held once for rows growing within their part above the viewport`() {
        val scroll = SectionDragScroll(ScrollState(initial = 5_000))
        val window = PartWindow(scroll, defaultPixelsPerLine = 40f)
        val held = window.hold(top = 500, before = 100, after = 180)
        assertEquals(80, held)
        window.hold(top = 0, before = 1_000, after = 1_080, moved = held, movedWithin = held)
        assertEquals(5_080, scroll.offset)
    }

    @Test
    fun `a part growing by more than its rows holds the page for the rest`() {
        val scroll = SectionDragScroll(ScrollState(initial = 5_000))
        val window = PartWindow(scroll, defaultPixelsPerLine = 40f)
        val held = window.hold(top = 500, before = 100, after = 180)
        window.hold(top = 0, before = 1_000, after = 1_100, moved = held, movedWithin = held)
        assertEquals(5_100, scroll.offset)
    }
}
