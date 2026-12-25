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

class ChordSheetVerseNumbersTest {

    /** The verses numbered among [texts], typed, or where [isPrinted], each placed on a page as a PDF's lines are. */
    private fun numbers(vararg texts: String, isPrinted: Boolean): Map<Int, String> {
        val lines = texts.mapIndexed { index, text ->
            val span = ChordSheet.Span(text, start = 0.0, end = text.length.toDouble())
            Rendered(text, DoubleArray(text.length) { it.toDouble() }, ChordSheet.Line(listOf(span), baseline = if (isPrinted) index * 12.0 else null))
        }
        return ChordSheetVerseNumbers.of(lines, texts.map { if (it.isEmpty()) LineKind.BLANK else LineKind.LYRIC })
    }

    @Test
    fun `a bare number numbers a verse in typed text and may be the page’s own on a printed one`() {
        val song = arrayOf("1", "The river runs", "The wheel goes round", "", "2", "The mill is old", "The boat is gone")
        assertEquals(mapOf(0 to "1", 4 to "2"), numbers(*song, isPrinted = false))
        assertEquals(emptyMap(), numbers(*song, isPrinted = true))
    }

    @Test
    fun `a number with its stop numbers a verse on a printed page too`() {
        assertEquals(mapOf(0 to "1", 4 to "2"), numbers("1.", "The river runs", "The wheel goes round", "", "2.", "The mill is old", "The boat is gone", isPrinted = true))
        assertEquals(mapOf(0 to "1", 3 to "2"), numbers("1. The river runs", "The wheel goes round", "", "2. The mill is old", "The boat is gone", isPrinted = true))
    }
}
