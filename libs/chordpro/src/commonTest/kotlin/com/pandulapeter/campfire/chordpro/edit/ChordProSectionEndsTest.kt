/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProSectionEndsTest {

    @Test
    fun `a section ends after the notation written in it`() {
        val section = "{sov}\nLa la\n{sot}\ne|---|\n{eot}\nLa\n{eov}"
        val text = "$section\n\n{soc}\nOh\n{eoc}"

        listOf("La la", "e|-", "La\n").forEach { assertEquals(section.length, ChordProSectionEnds.endAfter(text, text.indexOf(it) + 1)) }
        assertEquals(text.length, ChordProSectionEnds.endAfter(text, text.indexOf("Oh")))
    }

    @Test
    fun `there is no section around its edges or between two of them`() {
        val text = "{sov}\nLa\n{eov}\n\n{soc}\nOh\n{eoc}"

        listOf(0, text.indexOf("{eov}") + 5, text.indexOf("{soc}"), text.length).forEach { assertNull(ChordProSectionEnds.endAfter(text, it)) }
    }

    @Test
    fun `a section the file never closes has no end`() {
        val text = "{sov}\nLa\n{soc}\nOh\n{eoc}"

        assertNull(ChordProSectionEnds.endAfter(text, text.indexOf("La")))
    }

    @Test
    fun `a tab outside every section ends like one`() {
        val text = "{sot}\ne|---|\n{eot}\nLa"

        assertEquals(text.length - 3, ChordProSectionEnds.endAfter(text, 8))
    }
}
