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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration

internal class FieldKeyboardTest {

    private val keyboard = FieldKeyboard()

    @Test
    fun `the keyboard put away ends the typing once it has been up for the field`() {
        assertNull(changed(isVisible = false))
        assertNull(changed(isVisible = true))
        assertNotNull(changed(isVisible = false))
    }

    @Test
    fun `a keyboard already up for the field as it starts is the field’s`() {
        assertNull(changed(isVisible = true))
        assertNotNull(changed(isVisible = false))
    }

    @Test
    fun `a closing sheet’s keyboard leaving as its focus comes back ends no typing and the field’s own counts after it`() {
        // As Android orders it: the sheet's keyboard still up while the window has no focus, the focus back, the sheet's
        // keyboard taken away, then the field's own up, and the player putting it away.
        assertNull(changed(isVisible = true, isWindowFocused = false))
        assertNull(changed(isVisible = true))
        assertNull(changed(isVisible = false))
        assertNull(changed(isVisible = true))
        assertNotNull(changed(isVisible = false))
    }

    @Test
    fun `the field’s keyboard leaving as a sheet takes the focus ends the typing at once`() {
        changed(isVisible = true)
        assertEquals(Duration.ZERO, changed(isVisible = false, isWindowFocused = false))
    }

    @Test
    fun `a sheet’s keyboard coming up right after the field’s left ends the typing at once`() {
        changed(isVisible = true)
        changed(isVisible = false)
        assertEquals(Duration.ZERO, changed(isVisible = true, isWindowFocused = false))
    }

    @Test
    fun `the keyboard gone together with the window’s width changing ends no typing and counts again once it is back`() {
        changed(isVisible = true)
        assertNull(changed(isVisible = false, windowWidth = TURNED))
        assertNull(changed(isVisible = true, windowWidth = TURNED))
        assertNotNull(changed(isVisible = false, windowWidth = TURNED))
    }

    @Test
    fun `the keyboard gone before the window’s width changes ends no typing where the width follows in time`() {
        changed(isVisible = true)
        assertEquals(FieldKeyboard.TURN_TIME, changed(isVisible = false))
        assertNull(changed(isVisible = false, windowWidth = TURNED))
        assertNull(changed(isVisible = true, windowWidth = TURNED))
        assertNotNull(changed(isVisible = false, windowWidth = TURNED))
    }

    @Test
    fun `the keyboard put away after the window’s width changed under it ends the typing`() {
        changed(isVisible = true)
        assertNull(changed(isVisible = true, windowWidth = TURNED))
        assertNotNull(changed(isVisible = false, windowWidth = TURNED))
    }

    private fun changed(isVisible: Boolean, isWindowFocused: Boolean = true, windowWidth: Int = UPRIGHT) =
        keyboard.typingEndAfter(isVisible, isWindowFocused, windowWidth)

    private companion object {
        const val UPRIGHT = 1080
        const val TURNED = 2400
    }
}
