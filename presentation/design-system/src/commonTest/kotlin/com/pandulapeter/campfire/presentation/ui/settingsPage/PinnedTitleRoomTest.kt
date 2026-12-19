/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.settingsPage

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals

class PinnedTitleRoomTest {

    @Test
    fun `the first row of a section is brought with its title in the pinned place and a later one clear of the fade`() {
        assertEquals(56f, pinnedTitleRoom(pinTop = 16f, titleHeight = 40f, fadeHeight = 24f, belowRowsTop = 0f))
        assertEquals(66f, pinnedTitleRoom(pinTop = 16f, titleHeight = 40f, fadeHeight = 24f, belowRowsTop = 10f))
        assertEquals(80f, pinnedTitleRoom(pinTop = 16f, titleHeight = 40f, fadeHeight = 24f, belowRowsTop = 200f))
    }

    @Test
    fun `the room above a brought row never makes it taller than the viewport`() {
        val row = Rect(0f, 500f, 100f, 548f)
        assertEquals(380f, row.withRoomBelowPinnedTitle(room = 120f, viewportHeight = 1000f).top)
        assertEquals(500f - 52f, row.withRoomBelowPinnedTitle(room = 120f, viewportHeight = 100f).top)
        assertEquals(500f, Rect(0f, 500f, 100f, 700f).withRoomBelowPinnedTitle(room = 120f, viewportHeight = 100f).top)
    }
}
