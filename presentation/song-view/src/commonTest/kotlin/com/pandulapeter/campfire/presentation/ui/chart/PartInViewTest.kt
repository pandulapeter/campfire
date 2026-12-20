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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class PartInViewTest {

    @Test
    fun `a part shown whole is in view wherever it stands`() {
        assertTrue(isInView(top = 100f, bottom = 300f))
        assertTrue(isInView(top = 900f, bottom = 1000f))
    }

    @Test
    fun `a part taller than the viewport is in view with its head in the upper half`() {
        assertTrue(isInView(top = 100f, bottom = 3000f))
        assertTrue(isInView(top = 400f, bottom = 3000f))
    }

    @Test
    fun `a part whose head alone shows at the bottom is not in view`() {
        assertFalse(isInView(top = 950f, bottom = 1400f))
    }

    @Test
    fun `a part whose head is above or below the viewport is not in view`() {
        assertFalse(isInView(top = 50f, bottom = 600f))
        assertFalse(isInView(top = 1200f, bottom = 1400f))
    }

    private fun isInView(top: Float, bottom: Float) = isPartInView(top = top, bottom = bottom, viewportTop = 100f, viewportBottom = 1000f)
}
