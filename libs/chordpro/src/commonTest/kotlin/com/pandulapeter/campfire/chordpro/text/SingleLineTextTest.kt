/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.text

import kotlin.test.Test
import kotlin.test.assertEquals

class SingleLineTextTest {

    @Test
    fun `lines are put a space apart whatever breaks them`() {
        listOf("\n", "\r\n", "\r", " \n", "\n\n", "\n \n\t", "\u000B", "\u000C", "\u0085", "\u2028", "\u2029", "\u000B\u2028").forEach { lineBreak ->
            assertEquals("line one line two", "line one${lineBreak}line two".asSingleLine())
        }
    }

    @Test
    fun `a line break at either end adds nothing`() {
        assertEquals("line one", "line one\n".asSingleLine())
        assertEquals("line one", "\r\nline one".asSingleLine())
        assertEquals("", "\n".asSingleLine())
    }

    @Test
    fun `one line keeps its spaces`() {
        assertEquals(" line  one ", " line  one ".asSingleLine())
        assertEquals(" line one two ", " line one\ntwo ".asSingleLine())
    }
}
