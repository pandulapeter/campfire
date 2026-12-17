/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CharacterPaletteKeyTest {

    private val paletteKey = CharacterPaletteKey()

    @Test
    fun `Space with Ctrl and Cmd is swallowed - its release too`() {
        assertTrue(press(isCtrl = true, isMeta = true))
        assertTrue(release(isCtrl = true, isMeta = true))
    }

    @Test
    fun `the release is swallowed whichever of Ctrl and Cmd went up before Space`() {
        listOf(true to false, false to true, false to false).forEach { (isCtrl, isMeta) ->
            assertTrue(press(isCtrl = true, isMeta = true))
            assertTrue(release(isCtrl = isCtrl, isMeta = isMeta))
        }
    }

    @Test
    fun `Space alone or with any other modifiers is left to the field`() {
        assertFalse(press())
        assertFalse(release())
        assertFalse(press(isCtrl = true))
        assertFalse(press(isMeta = true))
        assertFalse(press(isCtrl = true, isMeta = true, isShift = true))
        assertFalse(press(isCtrl = true, isMeta = true, isAlt = true))
    }

    @Test
    fun `a press that was let through has its release let through - with Ctrl and Cmd held by then`() {
        assertFalse(press())
        assertFalse(release(isCtrl = true, isMeta = true))
    }

    @Test
    fun `the Space after a swallowed one is the field’s - even if the first one’s release never came`() {
        assertTrue(press(isCtrl = true, isMeta = true))
        assertFalse(press())
        assertFalse(release())
    }

    @Test
    fun `no other key with Ctrl and Cmd is swallowed`() {
        listOf(Key.A, Key.C, Key.V, Key.CtrlLeft, Key.MetaLeft).forEach { key ->
            assertFalse(paletteKey.swallows(key, KeyEventType.KeyDown, isCtrl = true, isMeta = true, isShift = false, isAlt = false))
        }
    }

    private fun press(isCtrl: Boolean = false, isMeta: Boolean = false, isShift: Boolean = false, isAlt: Boolean = false) =
        paletteKey.swallows(Key.Spacebar, KeyEventType.KeyDown, isCtrl, isMeta, isShift, isAlt)

    private fun release(isCtrl: Boolean = false, isMeta: Boolean = false) =
        paletteKey.swallows(Key.Spacebar, KeyEventType.KeyUp, isCtrl, isMeta, isShift = false, isAlt = false)
}
