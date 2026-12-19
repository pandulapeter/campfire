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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ComposedStretchTest {

    @Test
    fun `the stretch holds the viewport and at least a viewport on either side at any offset`() {
        for (offset in 0..3_000 step 37) {
            val stretch = composedStretchOf(offset = offset, viewportHeight = 600)!!
            assertTrue(stretch.first <= offset - 600, "Too little above at $offset: $stretch")
            assertTrue(stretch.last >= offset + 1_200, "Too little below at $offset: $stretch")
        }
    }

    @Test
    fun `the stretch moves only every half a viewport`() {
        assertEquals(composedStretchOf(offset = 300, viewportHeight = 600), composedStretchOf(offset = 599, viewportHeight = 600))
        assertTrue(composedStretchOf(offset = 599, viewportHeight = 600) != composedStretchOf(offset = 600, viewportHeight = 600))
    }

    @Test
    fun `nothing is decided before the viewport is laid out`() {
        assertNull(composedStretchOf(offset = 0, viewportHeight = 0))
    }

    @Test
    fun `a part reaching into the stretch is in it and one wholly past it is not`() {
        val stretch = 100..500
        assertTrue(isInStretch(top = 50, height = 60, stretch = stretch))
        assertTrue(isInStretch(top = 500, height = 10, stretch = stretch))
        assertFalse(isInStretch(top = 501, height = 10, stretch = stretch))
        assertFalse(isInStretch(top = 0, height = 99, stretch = stretch))
    }

    @Test
    fun `the page follows a part growing wholly above the viewport and stays for one on it or below it`() {
        assertEquals(40, heldScrollOf(top = 100, before = 200, after = 240, offset = 300))
        assertEquals(-50, heldScrollOf(top = 100, before = 200, after = 150, offset = 300))
        assertEquals(0, heldScrollOf(top = 250, before = 200, after = 240, offset = 300))
        assertEquals(0, heldScrollOf(top = 400, before = 200, after = 240, offset = 300))
    }

    @Test
    fun `a part never measured is given its lines at the height a line takes and never nothing`() {
        assertEquals(120, estimatedHeightOf(lines = 3, pixelsPerLine = 40f))
        assertEquals(40, estimatedHeightOf(lines = 0, pixelsPerLine = 40f))
        assertEquals(1, estimatedHeightOf(lines = 1, pixelsPerLine = 0f))
    }
}
