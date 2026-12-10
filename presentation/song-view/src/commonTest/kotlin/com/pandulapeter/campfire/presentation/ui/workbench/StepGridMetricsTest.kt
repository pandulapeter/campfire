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

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StepGridMetricsTest {

    @Test
    fun `a bar of eight steps fits beside the head on the smallest phone`() {
        val available = 360.dp - STEP_GRID_MARGIN * 2 - trackHeadWidthOf(1f)
        assertTrue(stepWidthOf(available, steps = 8, bars = 1) * 8 <= available)
    }

    @Test
    fun `a track’s head widens with the text size up to its widest`() {
        assertEquals(64.dp, trackHeadWidthOf(1f))
        assertEquals(96.dp, trackHeadWidthOf(1.5f))
        assertEquals(112.dp, trackHeadWidthOf(2f))
        assertEquals(64.dp, trackHeadWidthOf(0.85f))
    }

    @Test
    fun `cells keep their smallest width beside the widest head at twice the text size`() {
        val available = 360.dp - STEP_GRID_MARGIN * 2 - trackHeadWidthOf(2f)
        assertTrue(stepWidthOf(available, steps = 4, bars = 1) >= MIN_STEP_WIDTH)
        assertEquals(MIN_STEP_WIDTH, stepWidthOf(available, steps = 8, bars = 1))
    }
}
