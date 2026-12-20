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

    private fun after(last: WindowPlace?, bounds: WindowBounds, isMaximized: Boolean = false, isFullscreen: Boolean = false, isMinimized: Boolean = false) =
        windowPlaceAfter(last = last, bounds = bounds, isMaximized = isMaximized, isFullscreen = isFullscreen, isMinimized = isMinimized)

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
    fun `a window minimized or in full screen changes nothing`() {
        val last = WindowPlace(own, isMaximized = false)
        assertNull(after(last = last, bounds = screen, isFullscreen = true))
        assertNull(after(last = last, bounds = WindowBounds(-32_000, -32_000, 160, 28), isMinimized = true))
        assertNull(after(last = last, bounds = screen, isMaximized = true, isMinimized = true))
    }
}
