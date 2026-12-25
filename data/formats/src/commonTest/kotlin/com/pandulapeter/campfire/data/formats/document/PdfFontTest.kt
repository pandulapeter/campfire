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

import com.pandulapeter.campfire.testing.assertTakesTimeLikeItsTwin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PdfFontTest {
    @Test
    fun `Type 3 widths use the font matrix`() {
        val file = PdfFile(PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (text) Tj ET"))
        fun font(matrix: String) = PdfFont(
            file,
            PdfSyntax("<< /Subtype /Type3 /FontMatrix [$matrix 0 0 $matrix 0 0] /FirstChar 65 /Widths [100] /Encoding << /Differences [65 /A] >> >>".encodeToByteArray()).next() as PdfDictionary,
        )
        assertEquals(1000.0, font("0.01").decode(byteArrayOf(65)).first().width, 1e-9)
        assertEquals(100.0, font("0.001").decode(byteArrayOf(65)).first().width)
        assertEquals(500.0, font("0.01").decode(byteArrayOf(66)).first().width)
    }

    @Test
    fun `an accented letter of a standard font listing no widths is as wide as its bare letter`() {
        val file = PdfFile(PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (text) Tj ET"))
        val font = PdfFont(file, PdfSyntax("<< /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>".encodeToByteArray()).next() as PdfDictionary)
        // ó, Á, and o in WinAnsi.
        val (accented, capital, bare) = font.decode(byteArrayOf(0xF3.toByte(), 0xC1.toByte(), 'o'.code.toByte())).toList()

        assertEquals(bare.width, accented.width)
        assertEquals(667.0, capital.width)
    }

    @Test
    fun `overlapping CID width ranges are rejected quickly`() {
        val document = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (text) Tj ET")
        fun font(widths: String) = PdfSyntax(
            "<< /Subtype /Type0 /DescendantFonts [<< /Subtype /CIDFontType2 /W [$widths] >>] >>".encodeToByteArray(),
        ).next() as PdfDictionary
        val overlapping = font("0 65535 500 ".repeat(33_000))
        assertFailsWith<IllegalArgumentException> { PdfFont(PdfFile(document), overlapping) }
        // Compared with as many ranges of one code each, which a real font reads in full: writing every overlapping
        // range before refusing them is two billion writes, and the two that fit the limit four times the single ones. A
        // file of its own for each read, since a file refuses every font once its budget for them is spent.
        val single = font((0 until 33_000).joinToString(" ") { "$it $it 500" })
        assertTakesTimeLikeItsTwin(overlapping, single, times = 32) { dictionary -> val _ = runCatching { PdfFont(PdfFile(document), dictionary) } }
    }

    @Test
    fun `CID widths read explicit lists and ranges`() {
        val file = PdfFile(PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (text) Tj ET"))
        val font = PdfFont(
            file,
            PdfSyntax("<< /Subtype /Type0 /DescendantFonts [<< /Subtype /CIDFontType2 /W [0 [500 600] 10 20 700] >>] >>".encodeToByteArray()).next() as PdfDictionary,
        )
        assertEquals(listOf(500.0, 600.0, 700.0), font.decode(byteArrayOf(0, 0, 0, 1, 0, 15)).map { it.width }.toList())
    }

    @Test
    fun `a font flagged as fixed pitch is set in columns only where its letters are as wide as each other`() {
        val file = PdfFile(PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (text) Tj ET"))
        fun isMonospace(widths: String, name: String = "Sample") = PdfFont(
            file,
            PdfSyntax("<< /Subtype /TrueType /BaseFont /$name /FirstChar 65 /Widths [$widths] /FontDescriptor << /Flags 33 >> >>".encodeToByteArray()).next() as PdfDictionary,
        ).monospace

        assertTrue(isMonospace("600 600 0 601 600"))
        assertTrue(isMonospace("500 500 1000 1000"))
        assertFalse(isMonospace("667 722 722 667 611 278"))
        // One width, a font of a space alone, agrees with nothing.
        assertFalse(isMonospace("250"))
        // A name is believed whatever the widths, and so is the flag of a font that lists none.
        assertTrue(isMonospace("667 722", name = "CourierNew"))
        assertTrue(isMonospace(""))
    }
}
