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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OverlayStateTest {

    @Test
    fun `a menu stays counted until every opening is closed`() {
        val state = OverlayState()
        assertFalse(state.isAnyMenuOpen)
        state.onMenuOpened()
        state.onMenuOpened()
        state.onMenuClosed()
        assertTrue(state.isAnyMenuOpen)
        state.onMenuClosed()
        assertFalse(state.isAnyMenuOpen)
    }

    @Test
    fun `two states count apart`() {
        val first = OverlayState()
        val second = OverlayState()
        first.onMenuOpened()
        assertTrue(first.isAnyMenuOpen)
        assertFalse(second.isAnyMenuOpen)
    }

    @Test
    fun `Escape closes the menu that takes no focus opened last and nothing once none is open`() {
        val state = OverlayState()
        val closed = mutableListOf<String>()
        val outer = { closed += "outer" }
        val inner = { closed += "inner" }
        state.onUnfocusedMenuOpened(outer)
        state.onUnfocusedMenuOpened(inner)
        assertTrue(state.closeUnfocusedMenu())
        state.onUnfocusedMenuClosed(inner)
        assertTrue(state.closeUnfocusedMenu())
        state.onUnfocusedMenuClosed(outer)
        assertFalse(state.closeUnfocusedMenu())
        assertEquals(listOf("inner", "outer"), closed)
    }

    @Test
    fun `a press outside a typed value only closes a menu that takes no focus and ends the typing once it is gone`() {
        val state = OverlayState()
        var ends = 0
        state.onValueTypingStarted(bounds = { Rect(0f, 0f, 10f, 10f) }, onEnd = { ends++ })
        val dismiss = {}
        state.onUnfocusedMenuOpened(dismiss)
        state.onPointerPressed(Offset(50f, 50f))
        assertEquals(0, ends)
        state.onUnfocusedMenuClosed(dismiss)
        state.onPointerPressed(Offset(50f, 50f))
        assertEquals(1, ends)
    }
}
