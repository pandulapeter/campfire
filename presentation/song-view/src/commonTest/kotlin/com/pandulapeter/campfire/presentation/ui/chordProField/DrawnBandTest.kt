/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DrawnBandTest {

    @Test
    fun `a field nothing scrolls draws every line`() {
        assertNull(drawnBand(scroll = 0, viewportHeight = 0))
    }

    @Test
    fun `the lines drawn cover the viewport wherever it is scrolled`() {
        (0..5_000 step 37).forEach { scroll ->
            val band = drawnBand(scroll = scroll, viewportHeight = 600)!!
            assertTrue(scroll in band && scroll + 600 in band, "$band leaves out some of $scroll to ${scroll + 600}.")
        }
    }

    @Test
    fun `the lines drawn reach a viewport above the one scrolled to for content carried down past its scroll`() {
        (0..5_000 step 37).forEach { scroll ->
            val band = drawnBand(scroll = scroll, viewportHeight = 600)!!
            val carriedTop = (scroll - 600).coerceAtLeast(0)
            assertTrue(carriedTop in band, "$band leaves out some of $carriedTop to $scroll.")
        }
    }

    @Test
    fun `the lines drawn change only once a whole viewport is scrolled`() {
        assertEquals(drawnBand(scroll = 600, viewportHeight = 600), drawnBand(scroll = 1_199, viewportHeight = 600))
        assertEquals(600..2_400, drawnBand(scroll = 1_200, viewportHeight = 600))
    }
}
