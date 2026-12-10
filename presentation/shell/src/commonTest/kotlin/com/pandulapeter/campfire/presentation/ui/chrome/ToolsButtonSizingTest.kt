/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chrome

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class ToolsButtonSizingTest {

    @Test
    fun `a short name keeps the selected button at its least share`() {
        val sizing = selectedToolSizing(rowWidth = 320.dp, others = 4, labelWidth = 30.dp)
        assertEquals(MIN_SELECTED_BUTTON_WEIGHT, sizing.weight, 0.001f)
        assertEquals(1f, sizing.labelScale)
    }

    @Test
    fun `a long name widens the selected button as far as the others narrowing to a square allows`() {
        val fits = selectedToolSizing(rowWidth = 320.dp, others = 4, labelWidth = 90.dp)
        assertEquals(1f, fits.labelScale)
        assertEquals((57f + 90f) / ((320f - 57f - 90f) / 4), fits.weight, 0.001f)

        val shrunk = selectedToolSizing(rowWidth = 320.dp, others = 4, labelWidth = 120.dp)
        assertEquals(160f / 40f, shrunk.weight, 0.001f)
        assertEquals(103f / 120f, shrunk.labelScale, 0.001f)
        assertEquals(0.75f, selectedToolSizing(rowWidth = 320.dp, others = 4, labelWidth = 400.dp).labelScale)
    }
}
