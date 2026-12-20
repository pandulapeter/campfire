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

class WindowOpeningTest {

    private val laptop = WindowBounds(x = 0, y = 25, width = 1440, height = 800)
    private val monitor = WindowBounds(x = 1440, y = -200, width = 2560, height = 1400)

    private fun openingOf(bounds: WindowBounds?, vararg screens: WindowBounds, isMaximized: Boolean = false) = windowOpeningOf(
        place = bounds?.let { WindowPlace(it, isMaximized) },
        screens = screens.toList(),
        initialWidth = 800,
        initialHeight = 600,
        minimumWidth = 408,
        minimumHeight = 408,
    )

    @Test
    fun `a first launch opens at the initial size where the platform likes`() {
        assertEquals(WindowOpening(x = null, y = null, width = 800, height = 600, isMaximized = false), openingOf(null, laptop))
        val small = WindowBounds(x = 0, y = 0, width = 640, height = 440)
        assertEquals(WindowOpening(x = null, y = null, width = 640, height = 440, isMaximized = false), openingOf(null, small))
    }

    @Test
    fun `a window opens where it was left on any screen`() {
        assertEquals(WindowOpening(x = 100, y = 120, width = 900, height = 700, isMaximized = false), openingOf(WindowBounds(100, 120, 900, 700), laptop, monitor))
        assertEquals(WindowOpening(x = 2000, y = -150, width = 1200, height = 900, isMaximized = false), openingOf(WindowBounds(2000, -150, 1200, 900), laptop, monitor))
    }

    @Test
    fun `a window left on a monitor unplugged since opens where the platform likes and fits the screen left`() {
        assertEquals(WindowOpening(x = null, y = null, width = 1200, height = 800, isMaximized = false), openingOf(WindowBounds(2000, -150, 1200, 900), laptop))
        assertEquals(WindowOpening(x = null, y = null, width = 1200, height = 800, isMaximized = true), openingOf(WindowBounds(2000, -150, 1200, 900), laptop, isMaximized = true))
    }

    @Test
    fun `a window reaching past an edge is moved in whole`() {
        assertEquals(WindowOpening(x = 640, y = 225, width = 800, height = 600, isMaximized = false), openingOf(WindowBounds(1400, 700, 800, 600), laptop))
        assertEquals(WindowOpening(x = 0, y = 25, width = 800, height = 600, isMaximized = false), openingOf(WindowBounds(-300, -100, 800, 600), laptop))
    }

    @Test
    fun `a window across two screens opens on the one that held the most of it`() {
        assertEquals(1440, openingOf(WindowBounds(1300, 100, 800, 600), laptop, monitor).x)
        assertEquals(640, openingOf(WindowBounds(900, 100, 800, 600), laptop, monitor).x)
    }

    @Test
    fun `a window is neither smaller than the minimum nor larger than its screen`() {
        assertEquals(WindowOpening(x = 100, y = 100, width = 408, height = 408, isMaximized = false), openingOf(WindowBounds(100, 100, 5, 5), laptop))
        assertEquals(WindowOpening(x = 0, y = 25, width = 1440, height = 800, isMaximized = false), openingOf(WindowBounds(10, 30, 9000, 9000), laptop))
        assertEquals(1440, openingOf(WindowBounds(0, 30, Int.MAX_VALUE, Int.MAX_VALUE), laptop).width)
        val tiny = WindowBounds(x = 0, y = 0, width = 400, height = 300)
        assertEquals(WindowOpening(x = 0, y = 0, width = 400, height = 300, isMaximized = false), openingOf(WindowBounds(10, 10, 800, 600), tiny))
    }
}
