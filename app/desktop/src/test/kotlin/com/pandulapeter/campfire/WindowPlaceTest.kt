/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WindowPlaceTest {

    private val own = WindowBounds(x = 40, y = 60, width = 900, height = 700)
    private val screen = WindowBounds(x = 0, y = 0, width = 1440, height = 800)
    private val second = WindowBounds(x = -1280, y = -200, width = 1280, height = 720)

    private fun after(last: WindowPlace?, bounds: WindowBounds, isMaximized: Boolean = false, isFullscreen: Boolean = false, isMinimized: Boolean = false) =
        windowPlaceAfter(last = last, bounds = bounds, screens = listOf(screen, second), isMaximized = isMaximized, isFullscreen = isFullscreen, isMinimized = isMinimized)

    @Test
    fun `a window moved or resized is remembered once`() {
        assertEquals(WindowPlace(own, isMaximized = false), after(last = null, bounds = own))
        assertNull(after(last = WindowPlace(own, isMaximized = false), bounds = own))
    }

    @Test
    fun `a window maximized keeps the bounds it goes back to`() {
        val maximized = after(last = WindowPlace(own, isMaximized = false), bounds = screen, isMaximized = true)
        assertEquals(WindowPlace(own, isMaximized = true), maximized)
        assertEquals(WindowPlace(own, isMaximized = false), after(last = maximized, bounds = own))
    }

    @Test
    fun `a window maximized on another screen keeps its size and its place there`() {
        // Windows gives a maximized window bounds reaching a few pixels past its screen, here onto the first one.
        val maximized = WindowBounds(x = -1288, y = -208, width = 1296, height = 736)
        val moved = after(last = WindowPlace(own, isMaximized = false), bounds = maximized, isMaximized = true)
        assertEquals(WindowPlace(WindowBounds(x = -1240, y = -180, width = 900, height = 700), isMaximized = true), moved)
        assertNull(after(last = moved, bounds = maximized, isMaximized = true))
        assertEquals(second, WindowBounds(x = -1240, y = -180, width = 900, height = 700).homeAmong(listOf(screen, second)))
    }

    @Test
    fun `a window larger than the screen it is maximized on is remembered as large as that one`() {
        val large = WindowPlace(WindowBounds(x = 100, y = 10, width = 1300, height = 780), isMaximized = true)
        assertEquals(WindowPlace(second, isMaximized = true), after(last = large, bounds = second, isMaximized = true))
    }

    @Test
    fun `a window maximized after the screen it was on went away is remembered on the one it is on`() {
        val gone = WindowPlace(WindowBounds(x = 3000, y = 100, width = 900, height = 700), isMaximized = true)
        assertEquals(WindowPlace(WindowBounds(x = 540, y = 100, width = 900, height = 700), isMaximized = true), after(last = gone, bounds = screen, isMaximized = true))
    }

    @Test
    fun `a window minimized or in full screen changes nothing`() {
        val last = WindowPlace(own, isMaximized = false)
        assertNull(after(last = last, bounds = screen, isFullscreen = true))
        assertNull(after(last = last, bounds = WindowBounds(-32_000, -32_000, 160, 28), isMinimized = true))
        assertNull(after(last = last, bounds = screen, isMaximized = true, isMinimized = true))
    }
}
