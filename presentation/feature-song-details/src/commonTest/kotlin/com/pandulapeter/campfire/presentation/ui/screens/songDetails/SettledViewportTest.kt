/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettledViewportTest {

    @Test
    fun `the settled height keeps the previous one while the viewport moves`() {
        assertEquals(400.dp, settledSize(previous = 400.dp, live = 372.dp, isSettled = false))
    }

    @Test
    fun `the settled height takes the live one once the viewport is at rest`() {
        assertEquals(344.dp, settledSize(previous = 400.dp, live = 344.dp, isSettled = true))
    }

    @Test
    fun `the settled width keeps the previous one while the side panel slides in`() {
        assertEquals(640.dp, settledSize(previous = 640.dp, live = 520.dp, isSettled = false))
    }

    @Test
    fun `a width that is the live one but for its rounding is at rest already`() = with(Density(1.7f)) {
        assertEquals(1612.5.dp, settledWidthOf(settled = 1612.9.dp, live = 1612.5.dp))
        assertEquals(1614.dp, settledWidthOf(settled = 1614.dp, live = 1612.5.dp))
        assertEquals(1612.5.dp, settledWidthOf(settled = 1500.dp, live = 1612.5.dp))
    }

    @Test
    fun `a page that follows the viewport takes the live height`() {
        assertEquals(372.dp, pageViewportHeight(live = 372.dp, settled = 400.dp, followsViewport = true))
    }

    @Test
    fun `a page beside it keeps the settled height`() {
        assertEquals(400.dp, pageViewportHeight(live = 372.dp, settled = 400.dp, followsViewport = false))
    }

    @Test
    fun `a held width is the song’s until it is let go of`() {
        val viewport = SettledViewport(height = 700.dp, width = 1000.dp)
        viewport.follow(liveHeight = 690.dp, liveWidth = 960.dp, isSettled = false, holdsWidth = true)
        assertEquals(1000.dp, viewport.pageWidthOf(960.dp))
        assertFalse(viewport.isLettingWidthGo)
        viewport.follow(liveHeight = 600.dp, liveWidth = 840.dp, isSettled = true, holdsWidth = false)
        assertEquals(840.dp, viewport.pageWidthOf(840.dp))
        assertTrue(viewport.isLettingWidthGo)
    }

    @Test
    fun `a dock changing on its own is followed at the width there is`() {
        val viewport = SettledViewport(height = 700.dp, width = 1000.dp)
        viewport.follow(liveHeight = 700.dp, liveWidth = 900.dp, isSettled = false, holdsWidth = false)
        assertEquals(900.dp, viewport.pageWidthOf(900.dp))
        viewport.follow(liveHeight = 700.dp, liveWidth = 840.dp, isSettled = true, holdsWidth = false)
        assertFalse(viewport.isLettingWidthGo)
    }
}
