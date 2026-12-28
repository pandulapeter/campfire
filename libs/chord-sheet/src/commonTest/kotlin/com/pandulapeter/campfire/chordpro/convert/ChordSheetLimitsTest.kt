/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordSheetLimitsTest {

    @Test
    fun `a text of more words and lines than one conversion holds is refused however few bytes it takes`() {
        for (text in listOf("G\na\n".repeat(100_000), "G C\na b\n" + "\n".repeat(400_000), "G C\na b\n" + "G ".repeat(400_000), "G C\n" + "a".repeat(2_000_000))) {
            assertTrue(ChordSheetLimits.isTooLong(text), text.take(20))
            assertFailsWith<ChordSheetTooLargeException>(text.take(20)) { ChordSheet.ofPlainText(text) }
        }
        assertFalse(ChordSheetLimits.isTooLong("G   C   D\nwe gather here\n".repeat(30_000)))
    }

    @Test
    fun `ChordPro that is kept as it is is held to its marks alone`() {
        val collection = "{title: Song}\n[G]We gather here in the [C]evening with our lanterns\n".repeat(80_000)
        assertFalse(ChordSheetLimits.isTooLong(collection))

        val marks = "{title: Song}\n" + "[G]a".repeat(1_100_000)
        assertTrue(ChordSheetLimits.hasTooManyMarks(marks))
        assertFailsWith<ChordSheetTooLargeException> { ChordSheet.ofPlainText(marks) }
    }

    @Test
    fun `a document is counted by the words of its lines and not by the pieces they are drawn in`() {
        fun document(lines: Int) = ChordSheet(
            pages = listOf(ChordSheet.Page(List(lines) { ChordSheet.Line("we gather".mapIndexed { index, letter -> ChordSheet.Span(letter.toString(), index.toDouble(), index + 1.0) }) })),
        )
        assertFailsWith<ChordSheetTooLargeException> { ChordSheetConverter.convert(document(lines = 110_000)) }
        ChordSheetLimits.requireFits(document(lines = 90_000))
    }
}
