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

import java.awt.Component
import java.awt.event.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals

class KeysDownTest {

    private val component = object : Component() {}
    private val keysDown = KeysDown()

    @Test
    fun `a key silent since the change is taken for let go of once`() {
        hear(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE, at = 100)
        assertEquals(setOf(KeyEvent.VK_ESCAPE), keysDown.takeUnheardSince(700))
        assertEquals(emptySet(), keysDown.takeUnheardSince(700))
    }

    @Test
    fun `a key that repeats after the change is still held`() {
        hear(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE, at = 100)
        hear(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE, at = 750)
        assertEquals(emptySet(), keysDown.takeUnheardSince(700))
    }

    @Test
    fun `a key heard being let go of is not let go of again`() {
        hear(KeyEvent.KEY_PRESSED, KeyEvent.VK_F, at = 100)
        hear(KeyEvent.KEY_RELEASED, KeyEvent.VK_F, at = 200)
        assertEquals(emptySet(), keysDown.takeUnheardSince(700))
    }

    @Test
    fun `a modifier is never taken for let go of`() {
        hear(KeyEvent.KEY_PRESSED, KeyEvent.VK_META, at = 100)
        assertEquals(emptySet(), keysDown.takeUnheardSince(700))
    }

    private fun hear(id: Int, code: Int, at: Long) = keysDown.hear(KeyEvent(component, id, at, 0, code, KeyEvent.CHAR_UNDEFINED), at)
}
