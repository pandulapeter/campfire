/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue

class FramePlacementsTest {

    private val width = 1440.dp

    @Test
    fun `a tablet behind a phone keeps its left side in sight`() {
        val (tablet, phone) = placements(isRightToLeft = false)
        assertTrue(tablet.x > 0.dp)
        assertTrue(phone.x > tablet.x)
    }

    @Test
    fun `a tablet behind a phone keeps its right side in sight in a right-to-left language`() {
        val (tablet, phone) = placements(isRightToLeft = true)
        assertTrue(tablet.x + tablet.width < width)
        assertTrue(phone.x + phone.width < tablet.x + tablet.width)
    }

    private fun placements(isRightToLeft: Boolean) = framePlacements(
        screens = listOf(FrameShape(kind = FrameKind.TABLET, aspect = 4f / 3), FrameShape(kind = FrameKind.PHONE, aspect = 9f / 19)),
        width = width,
        height = 2560.dp,
        top = 600.dp,
        isRightToLeft = isRightToLeft,
    )
}
