/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProLineBreaksTest {

    @Test
    fun `a file of one kind of line break is edited with plain ones and written back as it was`() = listOf("\n", "\r\n", "\r").forEach { lineBreak ->
        val file = "{title: A}\n\n[C]One\n".replace("\n", lineBreak)
        assertEquals("{title: A}\n\n[C]One\n", ChordProLineBreaks.plain(file))
        assertEquals(file, ChordProLineBreaks.asWrittenIn(file, ChordProLineBreaks.plain(file)))
    }

    @Test
    fun `lines typed or pasted with other line breaks are written with the ones of the file`() {
        assertEquals("A\r\nB\r\nC\r\nD", ChordProLineBreaks.asWrittenIn("A\r\nB", "A\nB\r\nC\rD"))
        assertEquals("A\nB\nC", ChordProLineBreaks.asWrittenIn("A\nB", "A\nB\r\nC"))
    }

    @Test
    fun `a file that mixes its line breaks or has none leaves every text as it is`() = listOf("A\r\nB\nC", "A\rB\nC", "A", "").forEach { file ->
        assertEquals(file, ChordProLineBreaks.plain(file))
        assertEquals("A\r\nB\nC\r", ChordProLineBreaks.asWrittenIn(file, "A\r\nB\nC\r"))
    }
}
