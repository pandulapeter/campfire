/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import kotlin.test.Test
import kotlin.test.assertEquals

class TopLineKeepingTest {

    @Test
    fun `a line at the top stays at the top when the leading tightens`() {
        // Line 25 of lines 24 pixels tall, then 18.
        assertEquals(450, scrollKeepingLine(scroll = 600, lineTop = 600f, lineBottom = 624f, newLineTop = 450f, newLineBottom = 468f))
    }

    @Test
    fun `a line cut by the top keeps the same share of itself out of view`() {
        assertEquals(459, scrollKeepingLine(scroll = 612, lineTop = 600f, lineBottom = 624f, newLineTop = 450f, newLineBottom = 468f))
    }

    @Test
    fun `a line at the top stays at the top when the leading loosens again`() {
        assertEquals(612, scrollKeepingLine(scroll = 459, lineTop = 450f, lineBottom = 468f, newLineTop = 600f, newLineBottom = 624f))
    }

    @Test
    fun `the text scrolled to its start stays at its start`() {
        assertEquals(0, scrollKeepingLine(scroll = 0, lineTop = 0f, lineBottom = 24f, newLineTop = 0f, newLineBottom = 18f))
    }
}
