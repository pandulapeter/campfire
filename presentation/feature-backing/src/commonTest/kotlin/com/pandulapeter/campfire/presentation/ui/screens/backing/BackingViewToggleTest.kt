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
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingViewToggleTest {

    @Test
    fun `names that fit give both segments the room of the longest`() {
        val width = assertNotNull(viewToggleSegmentWidth(labelWidths = listOf(40.dp, 30.dp), availableWidth = 400.dp))
        assertTrue(width > 40.dp, "A segment is narrower than its name: $width.")
        assertEquals(width, viewToggleSegmentWidth(labelWidths = listOf(30.dp, 40.dp), availableWidth = 400.dp))
    }

    @Test
    fun `the icons stand alone where the two names do not fit`() {
        val width = assertNotNull(viewToggleSegmentWidth(labelWidths = listOf(40.dp, 30.dp), availableWidth = 400.dp))
        assertNotNull(viewToggleSegmentWidth(labelWidths = listOf(40.dp, 30.dp), availableWidth = width * 2))
        assertNull(viewToggleSegmentWidth(labelWidths = listOf(40.dp, 30.dp), availableWidth = width * 2 - 1.dp))
    }

    @Test
    fun `the room the pill and play leave at the smallest phone shows icons alone`() {
        assertNull(viewToggleSegmentWidth(labelWidths = listOf(70.dp, 32.dp), availableWidth = 116.dp))
    }
}
