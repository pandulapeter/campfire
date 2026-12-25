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

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PdfFontProgramsTest {

    @Test
    fun `a Type 1 font no one else describes is read by its own encoding`() = runTest {
        val program = PdfTestFonts.type1(PdfTestFonts.type1Array(1 to "S", 2 to "o", 12 to "fi", 200 to "flat", 65 to "n", 66 to "g"))

        assertEquals("Song\ufb01\u266d", text(PdfTestFonts.document("BT /F1 10 Tf 50 700 Td <0102 41 42 0C C8> Tj ET", program)))
    }

    @Test
    fun `a Type 1 font of the standard encoding is read by it`() = runTest {
        assertEquals("Song \u2019", text(PdfTestFonts.document("BT /F1 10 Tf 50 700 Td (Song ') Tj ET", PdfTestFonts.type1("StandardEncoding def"))))
    }

    @Test
    fun `an encoding written without spaces and with codes of another radix loses only those codes`() {
        val encoding = assertNotNull(PdfType1Encoding.read(PdfTestFonts.type1("256 array dup 65/A put dup 8#102/B put dup 300/C put dup 67 /D put def dup 68 /E put")))

        assertEquals(mapOf(65 to "A", 67 to "D"), encoding.withIndex().filter { it.value != null }.associate { it.index to it.value })
    }

    @Test
    fun `a program with no encoding in its clear text says nothing`() {
        assertNull(PdfType1Encoding.read("%!PS-AdobeFont\n% /Encoding StandardEncoding def\n(/Encoding) pop currentfile eexec /Encoding StandardEncoding def".encodeToByteArray()))
        assertNull(PdfType1Encoding.read(ByteArray(0)))
    }

    @Test
    fun `a compact font is read by its own encoding and charset`() = runTest {
        // Glyphs 1 to 4 are of the codes 1 to 4: S (52), o (80), and the font's own ohungarumlaut and fi of the format's (109).
        val listed = PdfTestFonts.compact(
            glyphs = 5,
            charset = byteArrayOf(0, 0, 52, 0, 80, 1, 0x87.toByte(), 0, 109),
            encoding = byteArrayOf(0, 4, 1, 2, 3, 4),
            strings = listOf("ohungarumlaut"),
        )
        assertEquals("So\u0151\ufb01", text(PdfTestFonts.document("BT /F1 10 Tf 50 700 Td <01020304> Tj ET", listed, key = "FontFile3")))

        // Glyphs 1 to 3 are A to C (34 to 36), and 4 and 5 are a and b (66, 67); 10 to 12 and 20 to 21 their codes, and 30 is given ff.
        val ranged = { format: Int, left: ByteArray, second: ByteArray ->
            PdfTestFonts.compact(
                glyphs = 6,
                charset = byteArrayOf(format.toByte(), 0, 34) + left + byteArrayOf(0, 66) + second,
                encoding = byteArrayOf(0x81.toByte(), 2, 10, 2, 20, 1, 1, 30, 1, 10),
            )
        }
        for (program in listOf(ranged(1, byteArrayOf(2), byteArrayOf(1)), ranged(2, byteArrayOf(0, 2), byteArrayOf(0, 1)))) {
            assertEquals("ABCab\ufb00", text(PdfTestFonts.document("BT /F1 10 Tf 50 700 Td <0A0B0C14151E> Tj ET", program, key = "FontFile3")))
        }
    }

    @Test
    fun `a font whose glyphs are only numbered stays unreadable`() = runTest {
        val content = "BT /F1 10 Tf 50 700 Td <24252627> Tj ET"
        val names = PdfTestFonts.type1(PdfTestFonts.type1Array(36 to "G24", 37 to "G25", 38 to "G26", 39 to "G27"))
        val keyed = PdfTestFonts.compact(glyphs = 5, charset = byteArrayOf(2, 0, 1, 0, 3), encoding = byteArrayOf(1, 1, 36, 3), strings = listOf("Adobe", "Identity"), isKeyed = true)

        assertFails { PdfTextExtractor.extract(PdfTestFonts.document(content, names)) }
        assertFails { PdfTextExtractor.extract(PdfTestFonts.document(content, keyed, key = "FontFile3")) }
    }

    @Test
    fun `the dots of repeat signs drawn from a font of their own are left out`() = runTest {
        fun document(program: String) = PdfTestWriter().apply {
            add("<< /Type /Catalog /Pages 2 0 R >>")
            add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R /F2 8 0 R >> >> >>")
            add("<< /Type /Page /Contents 5 0 R >>")
            add("<< /Type /Font /Subtype /Type1 /BaseFont /Sample /FontDescriptor 6 0 R >>")
            stream("BT /F1 10 Tf 50 700 Td (:) Tj /F2 10 Tf (Am C) Tj /F1 10 Tf (:) Tj ET")
            add("<< /Type /FontDescriptor /FontFile 7 0 R >>")
            stream(PdfTestFonts.type1(program))
            add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
        }.write()
        assertEquals("Am C", text(document(PdfTestFonts.type1Array(58 to "colon"))))
        assertEquals(":Am C:", text(document(PdfTestFonts.type1Array(58 to "colon", 65 to "A"))))
    }

    @Test
    fun `what the PDF says of a font wins over its program`() = runTest {
        val program = PdfTestFonts.type1(PdfTestFonts.type1Array(65 to "X", 66 to "Y", 67 to "Z"))
        val content = "BT /F1 10 Tf 50 700 Td (ABC) Tj ET"

        assertEquals("ABC", text(PdfTestFonts.document(content, program, font = "/Encoding /WinAnsiEncoding")))
        assertEquals("oYZ", text(PdfTestFonts.document(content, program, font = "/Encoding << /Differences [65 /o] >>")))
        // A glyph the PDF names stays that glyph where no one knows the name, and one its map leaves out stays out.
        assertEquals("YZ", text(PdfTestFonts.document(content, program, font = "/Encoding << /Differences [65 /sign42] >>")))
        val mapped = PdfTestFonts.document(content, program, font = "/ToUnicode 8 0 R") { writer ->
            writer.stream("1 begincodespacerange <00> <FF> endcodespacerange 2 beginbfchar <41> <0061> <42> <0062> endbfchar")
        }
        assertEquals("ab", text(mapped))
    }

    @Test
    fun `a broken program costs only its own text`() = runTest {
        val compact = PdfTestFonts.compact(glyphs = 3, charset = byteArrayOf(0, 0, 34, 0, 35), encoding = byteArrayOf(0, 2, 1, 2))
        for (program in listOf(ByteArray(0), byteArrayOf(1, 0, 4, 4, 127, 127, 4), compact.copyOf(compact.size / 2))) {
            val document = PdfTestWriter().apply {
                add("<< /Type /Catalog /Pages 2 0 R >>")
                add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R /F2 8 0 R >> >> >>")
                add("<< /Type /Page /Contents 5 0 R >>")
                add("<< /Type /Font /Subtype /Type1 /BaseFont /Sample /FontDescriptor 6 0 R >>")
                stream("BT /F1 10 Tf 50 700 Td <0102> Tj /F2 10 Tf (Hello) Tj ET")
                add("<< /Type /FontDescriptor /FontFile3 7 0 R >>")
                stream(program, "/Subtype /Type1C")
                add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
            }.write()
            assertEquals("Hello", text(document))
        }
    }

    @Test
    fun `a damaged compact font is refused before anything outside it is asked for`() {
        val program = PdfTestFonts.compact(
            glyphs = 6,
            charset = byteArrayOf(1, 0, 34, 2, 1, 0x87.toByte(), 1),
            encoding = byteArrayOf(0x81.toByte(), 2, 10, 2, 20, 1, 1, 30, 1, 10),
            strings = listOf("ohungarumlaut", "uhungarumlaut"),
        )
        assertEquals(listOf("A", "B", "C", "\u0151", "\u0171", "\ufb00"), PdfCffEncoding.read(program)?.filterNotNull())
        for (index in program.indices) for (value in listOf(0, 1, 2, 30, 127, 128, 255)) {
            val damaged = program.copyOf().also { it[index] = value.toByte() }
            // An index past an array is an exception here and the end of the app on the web, so it may not come to that.
            val failure = runCatching { PdfCffEncoding.read(damaged) }.exceptionOrNull()
            assertTrue(failure == null || failure is IllegalArgumentException || failure is IllegalStateException, "Byte $index as $value: $failure")
        }
    }

    private suspend fun text(document: ByteArray) = PdfTextExtractor.extract(document).pages.single().lines.single().spans.joinToString("") { it.text }
}
