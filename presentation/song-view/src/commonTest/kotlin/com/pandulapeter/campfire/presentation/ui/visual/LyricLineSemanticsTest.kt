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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LyricLineSemanticsTest {

    @Test
    fun `a chord over a Hebrew word reads from the right and one over a Latin word in it from the left`() {
        val line = "שלום Rock עולם"
        assertTrue(isRunRightToLeftAt(line, 0, isLineRightToLeft = true))
        assertFalse(isRunRightToLeftAt(line, line.indexOf("Rock"), isLineRightToLeft = true))
        assertTrue(isRunRightToLeftAt(line, line.indexOf("עולם"), isLineRightToLeft = false))
    }

    @Test
    fun `a chord over a space or past the words takes the line’s direction`() {
        assertTrue(isRunRightToLeftAt("שלום עולם", 4, isLineRightToLeft = true))
        assertFalse(isRunRightToLeftAt("Paper boat", 5, isLineRightToLeft = false))
        assertTrue(isRunRightToLeftAt("שלום", 10, isLineRightToLeft = true))
    }
}
