/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SheetTitleTest {

    @Test
    fun `a title of one word stays on one line`() {
        assertFalse(canWrap("Donaudampfschifffahrtsgesellschaftskapitän"))
        assertFalse(canWrap("Tuner "))
    }

    @Test
    fun `a title with a place to break a line at may take two`() {
        assertTrue(canWrap("Edit song details"))
        assertTrue(canWrap("Boom-chuck"))
    }

    @Test
    fun `a title in a script written without blanks may take two lines`() {
        assertTrue(canWrap("上を向いて歩こう"))
        assertTrue(canWrap("เพลงรอบกองไฟ"))
    }
}
