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
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordSheetLimitsTest {

    @Test
    fun `a text of more words and lines than one conversion holds is refused however few bytes it takes`() {
        for (text in listOf("G\na\n".repeat(140_000), "G C\na b\n" + "\n".repeat(560_000), "G C\na b\n" + "G ".repeat(270_000), "G C\n" + "we gather\n".repeat(320_000))) {
            assertTrue(ChordSheetLimits.isTooLong(text), text.take(20))
            assertFailsWith<ChordSheetTooLargeException>(text.take(20)) { ChordSheet.ofPlainText(text) }
        }
    }

    @Test
    fun `a book of two thousand songs with their chords over the words is converted whole`() {
        val verse = "[Verse]\nG   C\nI am a man of it\nD   G\nand so we go on to it\n\n"
        val book = List(2_000) { "Song number $it\n\n" + verse.repeat(10) }.joinToString("\n")

        assertEquals(2_000 * 10, ChordSheetConverter.convert(ChordSheet.ofPlainText(book)).single().lines().count { it == "[G]I am [C]a man of it" })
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
        // One line for all of them: millions of pieces held apart are more than a test gets on Android.
        val line = ChordSheet.Line("we gather".mapIndexed { index, letter -> ChordSheet.Span(letter.toString(), index.toDouble(), index + 1.0) })
        fun document(lines: Int) = ChordSheet(pages = listOf(ChordSheet.Page(List(lines) { line })))
        assertFailsWith<ChordSheetTooLargeException> { ChordSheetConverter.convert(document(lines = 190_000)) }
        ChordSheetLimits.requireFits(document(lines = 180_000))
    }
}
