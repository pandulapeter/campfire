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
    fun `an unsaved form counts until every changed one is settled and is no menu`() {
        val state = OverlayState()
        state.onFormChanged()
        state.onFormChanged()
        state.onFormSettled()
        assertTrue(state.hasUnsavedForm)
        assertFalse(state.isAnyMenuOpen)
        state.onFormSettled()
        assertFalse(state.hasUnsavedForm)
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
        state.press(Offset(50f, 50f))
        assertEquals(0, ends)
        state.onUnfocusedMenuClosed(dismiss)
        state.press(Offset(50f, 50f))
        assertEquals(1, ends)
    }

    @Test
    fun `a press outside a typed value ends the typing once what is under it has seen the press and one inside does not`() {
        val state = OverlayState()
        var ends = 0
        state.onValueTypingStarted(bounds = { Rect(0f, 0f, 10f, 10f) }, onEnd = { ends++ })
        state.onPointerPressed(Offset(50f, 50f))
        assertEquals(0, ends)
        state.onPointerPressHandled()
        assertEquals(1, ends)
        state.press(Offset(5f, 5f))
        assertEquals(1, ends)
    }

    @Test
    fun `a press taken over by what is under it ends no typing`() {
        val state = OverlayState()
        var ends = 0
        state.onValueTypingStarted(bounds = { Rect(0f, 0f, 10f, 10f) }, isHandedOn = true, onEnd = { ends++ })
        state.onPointerPressed(Offset(50f, 50f))
        state.takePress()
        state.onPointerPressHandled()
        assertEquals(0, ends)
        state.press(Offset(50f, 50f))
        assertEquals(1, ends)
    }

    @Test
    fun `a press taken over still ends the typing into a stepper`() {
        val state = OverlayState()
        var ends = 0
        state.onValueTypingStarted(bounds = { Rect(0f, 0f, 10f, 10f) }, onEnd = { ends++ })
        state.onPointerPressed(Offset(50f, 50f))
        state.takePress()
        state.onPointerPressHandled()
        assertEquals(1, ends)
    }

    @Test
    fun `a press outside ends no typing that started after it`() {
        val state = OverlayState()
        var firstEnds = 0
        var secondEnds = 0
        state.onValueTypingStarted(bounds = { Rect(0f, 0f, 10f, 10f) }, onEnd = { firstEnds++ })
        state.onPointerPressed(Offset(50f, 50f))
        state.onValueTypingStarted(bounds = { Rect(40f, 40f, 60f, 60f) }, onEnd = { secondEnds++ })
        state.onPointerPressHandled()
        assertEquals(0, firstEnds)
        assertEquals(0, secondEnds)
    }

    private fun OverlayState.press(position: Offset) {
        onPointerPressed(position)
        onPointerPressHandled()
    }
}
