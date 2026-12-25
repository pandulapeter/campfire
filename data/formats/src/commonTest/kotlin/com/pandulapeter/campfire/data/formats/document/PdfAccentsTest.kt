/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Positioned
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PdfAccentsTest {

    @Test
    fun `accents a page draws over bare letters are read as one with them`() = runTest {
        // As TeX sets them: the accent, a step back, and the letter; a capital's accent on a baseline of its own.
        val program = PdfTestFonts.type1(PdfTestFonts.type1Array(16 to "dotlessi", 19 to "acute", 21 to "caron", 69 to "E", 97 to "a", 99 to "c", 109 to "m"))
        val content = "BT /F1 10 Tf 50 700 Td [(m\\023) 500 (\\020c\\025) 480 (a\\020)] TJ 0 -20 Td 0 2.5 Td (\\023) Tj 0 -2.5 Td (Ec) Tj ET"

        val lines = PdfTextExtractor.extract(PdfTestFonts.document(content, program)).pages.single().lines
        assertEquals(listOf("m\u00edc\u01ce\u0131", "\u00c9c"), lines.map { line -> line.spans.joinToString("") { it.text } })
    }

    @Test
    fun `an accent drawn after its letter joins the letter where it stands`() {
        val letter = glyph("c", 50.0, 700.0)
        assertEquals(listOf(letter.copy(span = letter.span.copy(text = "\u00e7"))), PdfAccents.composed(listOf(letter, glyph("\u00b8", 50.3, 700.0))))
    }

    @Test
    fun `an accent beside a letter or over what takes none stays as it is`() {
        val beside = listOf(glyph("a", 50.0, 700.0), glyph("\u00b4", 55.1, 700.0), glyph("a", 60.2, 700.0))
        val taken = listOf(glyph("`", 50.0, 700.0), glyph("m", 50.0, 700.0))
        val lineAbove = listOf(glyph("\u00b4", 50.0, 688.0), glyph("a", 50.0, 700.0))
        for (glyphs in listOf(beside, taken, lineAbove)) assertEquals(glyphs, PdfAccents.composed(glyphs))
    }

    private fun glyph(text: String, start: Double, y: Double) = Positioned(ChordSheet.Span(text, start, start + 5.0, 10.0), y)
}
