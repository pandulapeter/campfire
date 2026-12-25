/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShrinkToFitTest {

    @Test
    fun `the largest size that fits is chosen`() {
        assertEquals(10.5f, largestFittingSize(smallest = 9f, largest = 12f, step = 0.25f) { it < 10.6f })
    }

    @Test
    fun `text that fits at the largest size keeps it`() {
        assertEquals(12f, largestFittingSize(smallest = 9f, largest = 12f, step = 0.25f) { true })
    }

    @Test
    fun `text that fits at no size gets the smallest`() {
        assertEquals(9f, largestFittingSize(smallest = 9f, largest = 12f, step = 0.25f) { false })
    }

    @Test
    fun `a largest size between two steps is tried too`() {
        assertEquals(12.1f, largestFittingSize(smallest = 9f, largest = 12.1f, step = 0.25f) { true })
    }

    @Test
    fun `text that fits at no size has no size that fits`() {
        assertEquals(null, largestFittingSizeOrNull(smallest = 9f, largest = 12f, step = 0.25f) { false })
        assertEquals(9f, largestFittingSizeOrNull(smallest = 9f, largest = 12f, step = 0.25f) { it <= 9f })
        assertEquals(12f, largestFittingSizeOrNull(smallest = 9f, largest = 12f, step = 0.25f) { true })
    }

    @Test
    fun `a line ending between two letters breaks a word`() {
        assertTrue(isBrokenInsideWord("Umschalttaste", 6))
        assertTrue(isBrokenInsideWord("Umschalt+Eingabe", 11))
    }

    @Test
    fun `a line ending at a blank or after a dash breaks no word`() {
        assertFalse(isBrokenInsideWord("Neue Liste", 5))
        assertFalse(isBrokenInsideWord("Bebop-melodisch", 6))
        assertFalse(isBrokenInsideWord("Liste", 5))
    }

    @Test
    fun `a script written without blanks breaks anywhere`() = assertFalse(isBrokenInsideWord("上を向いて歩こう", 3))
}
