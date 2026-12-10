/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import kotlin.test.Test
import kotlin.test.assertEquals

class EditOnTextTest {

    @Test
    fun `a line starts after as many line breaks of any kind`() {
        val text = "{title: A}\r\n[G]One\rTwo\nThree"
        assertEquals(0, lineStartOf(text, 0))
        assertEquals(12, lineStartOf(text, 1))
        assertEquals(19, lineStartOf(text, 2))
        assertEquals(23, lineStartOf(text, 3))
    }

    @Test
    fun `a line past the text is its end`() {
        assertEquals(7, lineStartOf("One\nTwo", 5))
    }
}
