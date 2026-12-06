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

class ChordSheetBidiAnchorsTest {
    @Test
    fun `of two letters at the same distance from a chord the first in the row takes it`() {
        // The first letter's right edge is as far right of the chord's as the second's is left of it.
        val row = lookup(glyph("ש", 92.0, 100.0), glyph("ל", 82.0, 90.0))
        assertEquals(0, row.indexOf(chordStart = 87.0, chordEnd = 95.0))
        val reversed = lookup(glyph("ש", 82.0, 90.0), glyph("ל", 92.0, 100.0))
        assertEquals(0, reversed.indexOf(chordStart = 87.0, chordEnd = 95.0))
    }

    @Test
    fun `a letter within reach wins over a nearer space`() {
        val row = lookup(glyph("ש", 92.0, 100.0), glyph(" ", 88.0, 92.0), glyph("ל", 80.0, 88.0))
        assertEquals(2, row.indexOf(chordStart = 84.0, chordEnd = 92.0))
    }

    @Test
    fun `a chord ending just left of every letter is at the row’s end and one further left past its padding`() {
        val row = lookup(glyph("ש", 92.0, 100.0), glyph("ל", 80.0, 88.0))
        assertEquals(2, row.indexOf(chordStart = 60.0, chordEnd = 75.0))
        assertEquals(3, row.indexOf(chordStart = 50.0, chordEnd = 60.0))
    }

    private fun glyph(text: String, start: Double, end: Double) = ChordSheet.Span(text, start, end, size = 10.0)

    private fun lookup(vararg glyphs: ChordSheet.Span): ChordSheetBidiAnchors.Lookup {
        val text = glyphs.joinToString("") { it.text }
        val anchors = ChordSheetBidiAnchors.Builder().apply {
            span(ChordSheet.Span(text, glyphs.minOf { it.start }, glyphs.maxOf { it.end }, size = 10.0, pieces = glyphs.toList()), { c, _, _ -> c.toString() }, text, 0.0)
        }.build()
        return checkNotNull(anchors).lookup(text.length, tolerance = 10.0, isCharacterColumns = false)
    }
}
