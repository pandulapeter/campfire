/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue

class StepGridMetricsTest {

    @Test
    fun `a bar of eight steps fits beside the head on the smallest phone`() {
        val available = 360.dp - STEP_GRID_MARGIN * 2 - TRACK_HEAD_WIDTH
        assertTrue(stepWidthOf(available, steps = 8, bars = 1) * 8 <= available)
    }
}
