/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.shortcuts

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals

class LetterKeysTest {

    @Test
    fun `a letter is the one printed on the key`() {
        assertEquals(Key.Z, shortcutKey(Key.Y, 'z'.code), "QWERTZ Z")
        assertEquals(Key.Y, shortcutKey(Key.Z, 'y'.code), "QWERTZ Y")
        assertEquals(Key.Z, shortcutKey(Key.W, 'Z'.code), "AZERTY Shift + Z")
        assertEquals(Key.A, shortcutKey(Key.Q, 'a'.code), "AZERTY A")
        assertEquals(Key.M, shortcutKey(Key.Semicolon, 'm'.code), "AZERTY M")
        assertEquals(Key.Z, shortcutKey(Key.Z, 'z'.code), "QWERTY Z")
    }

    @Test
    fun `a letter of another script is the key in its place`() {
        assertEquals(Key.Z, shortcutKey(Key.Z, 'ζ'.code))
        assertEquals(Key.Z, shortcutKey(Key.Z, 'ז'.code))
        assertEquals(Key.Z, shortcutKey(Key.Z, 'я'.code))
        assertEquals(Key.Semicolon, shortcutKey(Key.Semicolon, 'ж'.code))
    }

    @Test
    fun `the comma in the place of a letter is no letter`() =
        assertEquals(Key.Unknown, shortcutKey(Key.M, ','.code))

    @Test
    fun `a letter typed with Ctrl is read from its control character`() {
        assertEquals(Key.Z, shortcutKey(Key.Y, 26))
        assertEquals(Key.Z, shortcutKey(Key.Z, 0))
    }

    @Test
    fun `a key that types no letter stays itself whatever text it carries`() {
        assertEquals(Key.DirectionUp, shortcutKey(Key.DirectionUp, 'U'.code))
        assertEquals(Key.Enter, shortcutKey(Key.Enter, 13))
        assertEquals(Key.One, shortcutKey(Key.One, '&'.code))
        assertEquals(Key.Slash, shortcutKey(Key.Slash, '?'.code))
    }
}
