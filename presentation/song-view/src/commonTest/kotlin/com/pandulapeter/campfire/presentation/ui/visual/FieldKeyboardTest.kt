/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import kotlin.test.Test
import kotlin.test.assertEquals

internal class FieldKeyboardTest {

    @Test
    fun `the keyboard put away ends the typing once it has been up for the field`() {
        val keyboard = FieldKeyboard()
        assertEquals(listOf(false, false, true), listOf(keyboard.onChanged(false, true), keyboard.onChanged(true, true), keyboard.onChanged(false, true)))
    }

    @Test
    fun `a keyboard already up for the field as it starts is the field’s`() {
        val keyboard = FieldKeyboard()
        assertEquals(listOf(false, true), listOf(keyboard.onChanged(true, true), keyboard.onChanged(false, true)))
    }

    @Test
    fun `a closing sheet’s keyboard leaving as its focus comes back ends no typing and the field’s own counts after it`() {
        val keyboard = FieldKeyboard()
        // As Android orders it: the sheet's keyboard still up while the window has no focus, the focus back, the sheet's
        // keyboard taken away, then the field's own up, and the player putting it away.
        val ends = listOf(
            keyboard.onChanged(isVisible = true, isWindowFocused = false),
            keyboard.onChanged(isVisible = true, isWindowFocused = true),
            keyboard.onChanged(isVisible = false, isWindowFocused = true),
            keyboard.onChanged(isVisible = true, isWindowFocused = true),
            keyboard.onChanged(isVisible = false, isWindowFocused = true),
        )
        assertEquals(listOf(false, false, false, false, true), ends)
    }

    @Test
    fun `the field’s keyboard leaving as a sheet takes the focus still ends the typing`() {
        val keyboard = FieldKeyboard()
        keyboard.onChanged(isVisible = true, isWindowFocused = true)
        assertEquals(true, keyboard.onChanged(isVisible = false, isWindowFocused = false))
    }
}
