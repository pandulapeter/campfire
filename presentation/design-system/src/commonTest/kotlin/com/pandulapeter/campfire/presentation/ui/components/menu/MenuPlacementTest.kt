/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.menu

import kotlin.test.Test
import kotlin.test.assertEquals

class MenuPlacementTest {

    @Test
    fun `a menu that fits below its anchor hangs below it at its full height`() {
        val bounds = bounds(anchorTop = 100, anchorBottom = 150, bottom = 800)
        assertEquals(MenuPlacement.BELOW, menuPlacement(height = 300, bounds = bounds))
        assertEquals(150, menuTop(height = 300, bounds = bounds))
        assertEquals(642, menuHeightLimit(contentHeight = 300, bounds = bounds))
    }

    @Test
    fun `a menu near the bottom of the window hangs above its anchor`() {
        val bounds = bounds(anchorTop = 700, anchorBottom = 750, bottom = 800)
        assertEquals(MenuPlacement.ABOVE, menuPlacement(height = 300, bounds = bounds))
        assertEquals(400, menuTop(height = 300, bounds = bounds))
    }

    @Test
    fun `a menu whose anchor is just above the keyboard hangs above it`() {
        // A line of the editor's Visual pane right above a keyboard whose top is at 410.
        val bounds = bounds(anchorTop = 345, anchorBottom = 385, bottom = 410)
        assertEquals(MenuPlacement.ABOVE, menuPlacement(height = 256, bounds = bounds))
        assertEquals(89, menuTop(height = 256, bounds = bounds))
    }

    @Test
    fun `a menu fitting on neither side takes the larger one and is cut to it`() {
        val bounds = bounds(anchorTop = 300, anchorBottom = 340, bottom = 600)
        assertEquals(MenuPlacement.ABOVE, menuPlacement(height = 500, bounds = bounds))
        assertEquals(292, menuHeightLimit(contentHeight = 500, bounds = bounds))
        val lower = bounds(anchorTop = 200, anchorBottom = 240, bottom = 600)
        assertEquals(MenuPlacement.BELOW, menuPlacement(height = 500, bounds = lower))
        assertEquals(352, menuHeightLimit(contentHeight = 500, bounds = lower))
    }

    @Test
    fun `a menu with no room for an entry on either side stands over its anchor within the room`() {
        val bounds = bounds(anchorTop = 40, anchorBottom = 80, bottom = 140)
        assertEquals(MenuPlacement.OVER_ANCHOR, menuPlacement(height = 200, bounds = bounds))
        assertEquals(140, menuHeightLimit(contentHeight = 200, bounds = bounds))
        assertEquals(0, menuTop(height = 140, bounds = bounds))
    }

    @Test
    fun `a menu starts at the start of its anchor where it fits there`() {
        assertEquals(100, menuLeft(anchorLeft = 100, anchorRight = 148, width = 300, windowWidth = 720, isRightToLeft = false))
        assertEquals(500, menuLeft(anchorLeft = 752, anchorRight = 800, width = 300, windowWidth = 1000, isRightToLeft = true))
    }

    @Test
    fun `a menu from a button at the window edge ends at the end of that button`() {
        assertEquals(416, menuLeft(anchorLeft = 616, anchorRight = 712, width = 296, windowWidth = 720, isRightToLeft = false))
        assertEquals(8, menuLeft(anchorLeft = 8, anchorRight = 104, width = 296, windowWidth = 720, isRightToLeft = true))
    }

    @Test
    fun `a menu fitting at neither end of its anchor stands against the nearer window edge`() {
        assertEquals(0, menuLeft(anchorLeft = 100, anchorRight = 200, width = 550, windowWidth = 600, isRightToLeft = false))
        assertEquals(50, menuLeft(anchorLeft = 400, anchorRight = 500, width = 550, windowWidth = 600, isRightToLeft = false))
    }

    @Test
    fun `a menu wider than the window is centred on it`() {
        assertEquals(-50, menuLeft(anchorLeft = 100, anchorRight = 200, width = 700, windowWidth = 600, isRightToLeft = false))
    }

    private fun bounds(anchorTop: Int, anchorBottom: Int, bottom: Int) =
        MenuBounds(anchorTop = anchorTop, anchorBottom = anchorBottom, top = 0, bottom = bottom, margin = 8, minimum = 64)
}
