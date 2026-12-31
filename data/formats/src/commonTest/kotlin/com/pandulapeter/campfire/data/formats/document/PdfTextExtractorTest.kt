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

import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import com.pandulapeter.campfire.testing.assertTakesTimeCapped
import com.pandulapeter.campfire.testing.assertTakesTimeLikeItsTwin
import com.pandulapeter.campfire.data.model.importing.ProtectedDocumentException
import com.pandulapeter.campfire.data.model.importing.SheetMusicException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PdfTextExtractorTest {
    @Test
    fun `oversized shown strings stop at the glyph budget and cancellation propagates`() = runTest {
        assertFailsWith<PdfLimitException> {
            PdfTextExtractor.extract(PdfTestWriter.song("BT /F1 10 Tf (" + "a".repeat(PdfTextExtractor.MAX_GLYPHS + 1) + ") Tj ET"))
        }
        val cancelled = launch(start = CoroutineStart.UNDISPATCHED) {
            coroutineContext.cancel()
            PdfTextExtractor.extract(PdfTestWriter.song("BT /F1 10 Tf (text) Tj ET"))
            error("Cancelled extraction returned")
        }
        cancelled.join()
        assertTrue(cancelled.isCancelled)
    }

    @Test
    fun `monospace gap padding counts against the text budget`() = runTest {
        val content = buildString {
            for (y in 100..12_100 step 3_000) append("BT /F1 1000 Tf 1 0 0 1 0 $y Tm (${"A".repeat(3_400)}) Tj ET ")
            append("BT /F1 0.05 Tf 1 0 0 1 0 50 Tm ")
            repeat(30_000) { append("[(A) -600000] TJ ") }
            append("ET")
        }
        // A gap is padded with at most a thousand spaces, so unbudgeted padding costs memory (30 million spaces here, a
        // billion at the glyph budget) more than time, and the refusal is what shows it is charged.
        assertFailsWith<PdfLimitException> { PdfTextExtractor.extract(pageOf(content, "/MediaBox [0 0 999999 999999]")) }
    }

    @Test
    fun `text drawn off the page a reader sees is left out`() = runTest {
        suspend fun texts(content: String, page: String) = PdfTextExtractor.extract(pageOf("BT /F1 10 Tf $content ET", page)).pages.single().lines
            .map { line -> line.spans.joinToString("") { it.text }.trim() }.filter { it.isNotEmpty() }
        val content = "1 0 0 1 150 800 Tm (On the page) Tj 1 0 0 1 500 700 Tm (Cropped) Tj 1 0 0 1 10 600 Tm (Left of it) Tj 1 0 0 1 150 80 Tm (Under it) Tj"

        assertEquals(listOf("On the page", "Cropped"), texts(content, "/MediaBox [100 100 712 892]"))
        assertEquals(listOf("On the page"), texts(content, "/MediaBox [712 892 100 100] /CropBox [100 100 400 892]"))
        assertEquals(listOf("On the page", "Cropped"), texts(content, "/MediaBox [100 100 712 892] /CropBox [2000 2000 2100 2100]"))
        assertEquals(listOf("On the page"), texts("0 1 -1 0 300 100 Tm (On the page) Tj 0 1 -1 0 300 500 Tm (Cropped) Tj", "/MediaBox [0 0 612 792] /CropBox [0 0 612 400] /Rotate 90"))
    }

    @Test
    fun `a title set over the edge of its page is read whole`() = runTest {
        val content = "BT /F1 20 Tf 1 0 0 1 400 700 Tm (A Title Over Two Pages) Tj /F1 10 Tf 1 0 0 1 50 600 Tm (On the page) Tj 1 0 0 1 660 600 Tm (On the next) Tj ET"
        val lines = PdfTextExtractor.extract(pageOf(content, "/MediaBox [0 0 1224 792] /CropBox [0 0 612 792]")).pages.single().lines.map { line -> line.spans.joinToString("") { it.text }.trim() }

        assertEquals(setOf("A Title Over Two Pages", "On the page"), lines.filter { it.isNotEmpty() }.toSet())
    }

    @Test
    fun `text outside the clip it is drawn in is left out`() = runTest {
        fun text(x: Int, y: Int, text: String, size: Int = 10) = "BT /F1 $size Tf 1 0 0 1 $x $y Tm ($text) Tj ET "
        suspend fun texts(content: String) = PdfTextExtractor.extract(pageOf(content, "/MediaBox [0 0 612 792]")).pages.single().lines
            .map { line -> line.spans.joinToString("") { it.text }.trim() }.filter { it.isNotEmpty() }
        // A page of an earlier edition set twice, each time cut to one of its columns, the other column drawn over the first.
        val page = text(50, 700, "A Title", size = 20) + text(50, 650, "The left column") + text(250, 650, "The right column")
        assertEquals(
            listOf("A Title", "The left column", "The right column"),
            texts("q 40 600 150 150 re W n $page Q q 200 600 0 150 re 200 600 200 150 re W* n $page Q"),
        )
        // The outline may be drawn line by line, painted as well, and turned with the text.
        assertEquals(listOf("Seen"), texts("q 40 600 m 240 600 l 240 750 l 40 750 l h W f " + text(50, 700, "Seen") + text(300, 700, "Hidden") + "Q"))
        assertEquals(listOf("Seen"), texts("q 0 1 -1 0 612 0 cm 0 0 300 612 re W n 0 -1 1 0 0 612 cm " + text(50, 200, "Seen") + text(50, 500, "Hidden") + "Q"))
        // A clip narrows the one around it, and ends with the state it was set in. What was only painted is none.
        assertEquals(listOf("Seen", "After"), texts("q 40 600 200 150 re W n 0 0 612 792 re W n " + text(50, 700, "Seen") + text(300, 700, "Hidden") + "Q " + text(300, 650, "After")))
        assertEquals(listOf("Seen"), texts("0 0 10 10 re f 40 600 200 150 re W n " + text(50, 700, "Seen")))
        // A line's own clip may end on its baseline, and a word is seen as a whole.
        assertEquals(listOf("On its edge"), texts("q 40 700 200 12 re W n " + text(50, 700, "On its edge") + "Q"))
        assertEquals(listOf("Cut through"), texts("q 40 690 40 30 re W n " + text(50, 700, "Cut through") + "Q"))
    }

    @Test
    fun `text outside the box of the form it is drawn in is left out`() = runTest {
        suspend fun texts(form: String): List<String> {
            val writer = PdfTestWriter()
            writer.add("<< /Type /Catalog /Pages 2 0 R >>")
            writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> /XObject << /X 6 0 R >> >> >>")
            writer.add("<< /Type /Page /Parent 2 0 R /Contents 5 0 R >>")
            writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
            writer.stream("/X Do BT /F1 10 Tf 1 0 0 1 300 500 Tm (After) Tj ET")
            writer.stream("BT /F1 10 Tf 1 0 0 1 50 200 Tm (Seen) Tj 1 0 0 1 250 200 Tm (Hidden) Tj ET", "/Type /XObject /Subtype /Form $form")
            return PdfTextExtractor.extract(writer.write()).pages.single().lines.map { line -> line.spans.joinToString("") { it.text }.trim() }.filter { it.isNotEmpty() }
        }

        assertEquals(listOf("Seen", "After"), texts("/BBox [0 0 200 400] /Matrix [1 0 0 1 0 400]"))
        // A box that is none hides nothing.
        assertEquals(setOf("Seen", "Hidden", "After"), texts("/BBox [0 0 0 0] /Matrix [1 0 0 1 0 400]").flatMap { it.split(Regex(" +")) }.toSet())
    }

    @Test
    fun `many font selections of a large font are fast`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        fun document(widths: Int) = PdfTestWriter.song(
            "BT 50 700 Td " + "/F1 10 Tf ".repeat(100_000) + "(hi) Tj ET",
            "/Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding /FirstChar 0 /Widths [${"600 ".repeat(widths)}]",
        )
        assertEquals("hi", PdfTextExtractor.extract(document(9_000)).pages.single().lines.single().spans.joinToString("") { it.text })
        // The font is read once, so sixteen times its widths add only their own reading to the hundred thousand
        // selections; a selection reading them again grows with them. The widths stay few enough that reading them
        // once is small beside the selections, so the bound measures the selections rather than the widths' own reading.
        assertTakesTimeCapped(wholeSize = 9_000, inputOf = ::document) { PdfTextExtractor.extract(it) }
    }

    @Test
    fun `a form invoked many times hits the work budget`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        // Forty invocations of five megabytes are past the budget already; sixteen times as many stop at the same one.
        assertTakesTimeCapped(
            wholeSize = 640,
            inputOf = { invocations ->
                val writer = PdfTestWriter()
                writer.add("<< /Type /Catalog /Pages 2 0 R >>")
                writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> /XObject << /X 6 0 R >> >> >>")
                writer.add("<< /Type /Page /Parent 2 0 R /Contents 5 0 R >>")
                writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
                writer.stream("BT /F1 10 Tf 50 700 Td (hi) Tj ET " + "/X Do ".repeat(invocations))
                writer.stream(" ".repeat(5_000_000), "/Type /XObject /Subtype /Form")
                writer.write()
            },
        ) { bytes ->
            assertFailsWith<PdfLimitException> { PdfTextExtractor.extract(bytes) }
        }
    }

    @Test
    fun `a small form used on every page is free`() = runTest {
        val writer = PdfTestWriter()
        val pages = 300
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [${(1..pages).joinToString(" ") { "${it + 4} 0 R" }}] /MediaBox [0 0 612 792] /Resources << /Font << /F1 3 0 R >> /XObject << /X 4 0 R >> >> >>")
        writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
        writer.stream("BT /F1 10 Tf 50 400 Td (hi) Tj ET".padEnd(50_000), "/Type /XObject /Subtype /Form")
        repeat(pages) { writer.add("<< /Type /Page /Parent 2 0 R /Contents ${pages + 5} 0 R >>") }
        writer.stream("/X Do")
        val extracted = PdfTextExtractor.extract(writer.write()).pages
        assertEquals(pages, extracted.size)
        assertTrue(extracted.all { page -> page.lines.single().spans.joinToString("") { it.text } == "hi" })
    }

    @Test
    fun `shared contents are charged before they are copied`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        // Fifty pages sharing three megabytes are past the budget already; sixteen times as many stop at the same page.
        assertTakesTimeCapped(
            wholeSize = 800,
            inputOf = { pages ->
                val writer = PdfTestWriter()
                writer.add("<< /Type /Catalog /Pages 2 0 R >>")
                writer.add("<< /Type /Pages /Kids [${(1..pages).joinToString(" ") { "${it + 3} 0 R" }}] /MediaBox [0 0 612 792] /Resources << /Font << /F1 3 0 R >> >> >>")
                writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
                repeat(pages) { writer.add("<< /Type /Page /Parent 2 0 R /Contents ${pages + 4} 0 R >>") }
                writer.stream("BT /F1 10 Tf 50 400 Td (hi) Tj ET".padEnd(3_000_000))
                writer.write()
            },
        ) { bytes ->
            assertFailsWith<PdfLimitException> { PdfTextExtractor.extract(bytes) }
        }
    }

    @Test
    fun `many streams sharing one far endstream hit the input budget`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        // Sixteen ranges of eight megabytes are past the budget already; sixteen times as many stop at the same one. The
        // ranges are long so that the budgeted copies outweigh parsing the pages themselves, which grows with their number
        // whatever the budget does and, over thousands of short ranges, comes near the bound in a browser.
        assertTakesTimeCapped(wholeSize = 256, inputOf = ::farEndstreamFile) { bytes ->
            assertFailsWith<PdfLimitException> { PdfTextExtractor.extract(bytes) }
        }
    }

    /** A file of as many pages as [streams], each with a stream whose range runs to the one endstream at its end. */
    private fun farEndstreamFile(streams: Int): ByteArray {
        val objects = mutableListOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [${(1..streams).joinToString(" ") { "${it + 2} 0 R" }}] /MediaBox [0 0 612 792] >>",
        )
        repeat(streams) { objects += "<< /Type /Page /Parent 2 0 R /Contents ${streams + 3 + it} 0 R >>" }
        val builder = StringBuilder("%PDF-1.7\n")
        val offsets = mutableListOf<Int>()
        objects.forEachIndexed { index, item -> offsets += builder.length; builder.append("${index + 1} 0 obj\n$item\nendobj\n") }
        // ASCIIHex stops at its '>', so every stream decodes to one byte while its range runs to the end of the file.
        repeat(streams) { offsets += builder.length; builder.append("${objects.size + it + 1} 0 obj<</Length 999999999 /Filter /ASCIIHexDecode>>stream\n41>\n") }
        builder.append(" ".repeat(8 shl 20)).append("\nendstream\nendobj\n")
        val xref = builder.length
        builder.append("xref\n0 ${offsets.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { builder.append("${it.toString().padStart(10, '0')} 00000 n \n") }
        builder.append("trailer\n<< /Size ${offsets.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        return builder.toString().encodeToByteArray()
    }

    @Test
    fun `a malformed second page does not cost the first`() = runTest {
        val bytes = pages("BT /F1 10 Tf 50 700 Td (hi) Tj ET", "BT /F1 10 Tf 50 700 Td (bye) Tj ET", secondPage = "/MediaBox [0 0 0 0]")
        val extracted = PdfTextExtractor.extract(bytes).pages
        assertEquals(2, extracted.size)
        assertEquals("hi", extracted.first().lines.single().spans.joinToString("") { it.text })
        assertTrue(extracted.last().lines.isEmpty())
        assertEquals(listOf(false, true), extracted.map { it.isUnread })
    }

    @Test
    fun `a page whose contents were cut off the end of the file is unread and one without any is empty`() = runTest {
        val whole = pages("BT /F1 10 Tf 50 700 Td (hi) Tj ET", "BT /F1 10 Tf 50 700 Td (bye) Tj ET")
        val cut = whole.copyOf(whole.decodeToString().indexOf("7 0 obj"))
        assertEquals(listOf(false, true), PdfTextExtractor.extract(cut).pages.map { it.isUnread })

        val empty = whole.decodeToString().replace("/Contents 7 0 R", "               ").encodeToByteArray()
        assertEquals(listOf(false, false), PdfTextExtractor.extract(empty).pages.map { it.isUnread })
    }

    @Test
    fun `a part of a page’s contents that is no stream loses none of its text`() = runTest {
        for (part in listOf("9 0 R", "1 0 R", "<< >>", "[ ]", "null")) {
            val writer = PdfTestWriter()
            writer.add("<< /Type /Catalog /Pages 2 0 R >>")
            writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> >>")
            writer.add("<< /Type /Page /Parent 2 0 R /Contents [5 0 R $part] >>")
            writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
            writer.stream("BT /F1 10 Tf 50 700 Td (hi) Tj ET")
            for (bytes in listOf(writer.write(), writer.write(brokenXref = true))) {
                val page = PdfTextExtractor.extract(bytes).pages.single()
                assertEquals("hi" to false, page.lines.single().spans.joinToString("") { it.text } to page.isUnread, part)
            }
        }
    }

    @Test
    fun `a page of several streams keeps the text of those it still has and is unread for the others`() = runTest {
        val whole = pages("BT /F1 10 Tf 50 700 Td (hi) Tj ET", "BT /F1 10 Tf 50 700 Td (bye) Tj ET").decodeToString().replace("/Contents 6 0 R", "/Contents [6 0 R 7 0 R]")
        val cut = PdfTextExtractor.extract(whole.substringBefore("7 0 obj").encodeToByteArray()).pages
        val undecodable = PdfTextExtractor.extract(whole.replace(Regex("(7 0 obj\\s*<<)"), "$1 /Filter /FlateDecode").encodeToByteArray()).pages
        for (pages in listOf(cut, undecodable)) {
            assertEquals(listOf(true, true), pages.map { it.isUnread })
            assertEquals(listOf("hi", ""), pages.map { page -> page.lines.joinToString("") { line -> line.spans.joinToString("") { it.text } } })
        }
    }

    @Test
    fun `a stray parenthesis in one page stream only loses that page`() = runTest {
        val bytes = pages("BT /F1 10 Tf 50 700 Td (hi) Tj ET", "BT /F1 10 Tf 50 700 Td (bye) Tj ET ) q")
        assertEquals("hi", PdfTextExtractor.extract(bytes).pages.first().lines.single().spans.joinToString("") { it.text })
    }

    @Test
    fun `engraved music is told from a song by its notes outnumbering its letters`() = runTest {
        fun page(notes: Int, font: String = "ABCDEF+Leland") = PdfTestWriter.song(
            "BT /F2 10 Tf 50 700 Td (The Meadow Waltz) Tj /F1 20 Tf 0 -40 Td (${"q".repeat(notes)}) Tj ET",
            font = "/Type /Font /Subtype /Type1 /BaseFont /$font /Encoding /WinAnsiEncoding",
            extra = { it.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>") },
        ).decodeToString().replace("/F1 4 0 R", "/F1 4 0 R /F2 6 0 R")

        assertFailsWith<SheetMusicException> { PdfTextExtractor.extract(page(notes = 40).encodeToByteArray()) }
        PdfTextExtractor.extract(page(notes = 10).encodeToByteArray())
        PdfTextExtractor.extract(page(notes = 40, font = "ABCDEF+LelandText").encodeToByteArray())
    }

    @Test
    fun `a malformed font loses only the text shown in it`() = runTest {
        val bytes = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (Readable text) Tj /F2 10 Tf <0001> Tj ET", extra = { writer ->
            writer.add("<< /Type /Font /Subtype /Type0 /BaseFont /Broken /Encoding /Identity-H /DescendantFonts [7 0 R] >>")
            writer.add("<< /Type /Font /Subtype /CIDFontType2 /W [70000 [500]] >>")
        }).decodeToString().replace("/Font << /F1 4 0 R >>", "/Font << /F1 4 0 R /F2 6 0 R >>").encodeToByteArray()
        assertEquals("Readable text", PdfTextExtractor.extract(bytes).pages.single().lines.single().spans.joinToString("") { it.text })
    }

    @Test
    fun `a document whose only page is malformed is damaged as a whole`() = runTest {
        val bytes = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (hi) Tj ET").decodeToString().replace("/MediaBox [0 0 612 792]", "/MediaBox [0 0 0 0]")
        assertTrue(assertFails { PdfTextExtractor.extract(bytes.encodeToByteArray()) } !is UnreadableDocumentException)
    }

    @Test
    fun `a document of more than two thousand pages is still rejected`() = runTest {
        val count = 2_100
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [${(1..count).joinToString(" ") { "${it + 4} 0 R" }}] /MediaBox [0 0 612 792] /Resources << /Font << /F1 3 0 R >> >> >>")
        writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
        writer.stream("BT /F1 10 Tf 50 700 Td (hi) Tj ET")
        repeat(count) { writer.add("<< /Type /Page /Parent 2 0 R /Contents 4 0 R >>") }
        assertFailsWith<PdfLimitException> { PdfTextExtractor.extract(writer.write()) }
    }

    @Test
    fun `a form that invokes itself is skipped`() = runTest {
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> /XObject << /X 6 0 R >> >> >>")
        writer.add("<< /Type /Page /Parent 2 0 R /Contents 5 0 R >>")
        writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
        writer.stream("BT /F1 10 Tf 50 700 Td (page text) Tj ET /X Do")
        writer.stream("BT /F1 10 Tf 50 650 Td (form) Tj ET /X Do", "/Type /XObject /Subtype /Form /Resources << /Font << /F1 4 0 R >> /XObject << /X 6 0 R >> >>")
        val lines = PdfTextExtractor.extract(writer.write()).pages.single().lines.map { line -> line.spans.joinToString("") { it.text } }
        assertEquals(listOf("page text", "form"), lines.filter { it.isNotEmpty() })
    }

    @Test
    fun `a rotation just short of a quarter turn reads as the nearest one`() = runTest {
        val upright = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (Upright) Tj ET")
        val nearly = upright.decodeToString().replace("<< /Type /Page /Parent 2 0 R", "<< /Type /Page /Rotate 359 /Parent 2 0 R").encodeToByteArray()
        assertEquals(PdfTextExtractor.extract(upright), PdfTextExtractor.extract(nearly))
    }

    @Test
    fun `many full width rows split quickly`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        val rows = 28_000
        val height = rows * 12 + 100
        fun page(fullWidthRows: Boolean) = PdfTestWriter.song(
            buildString {
                append("BT /F1 10 Tf ")
                for (row in 0 until rows) {
                    val y = height - 50 - row * 12
                    if (fullWidthRows && row % 6 == 0) append("10 0 0 1 50 $y Tm (${"W".repeat(8)}) Tj ")
                    else append("10 0 0 1 50 $y Tm (${"L".repeat(3)}) Tj 10 0 0 1 300 $y Tm (${"R".repeat(3)}) Tj ")
                }
                append("ET")
            },
        ).decodeToString().replace("/MediaBox [0 0 612 792]", "/MediaBox [0 0 612 $height]").encodeToByteArray()
        val split = page(fullWidthRows = true)
        val unsplit = page(fullWidthRows = false)
        suspend fun lines(bytes: ByteArray) = PdfTextExtractor.extract(bytes).pages.single().lines.map { line -> line.spans.joinToString("") { it.text } }
        // Measured against the same page without the full-width rows, on the same machine and in the same run, since a CI runner
        // is several times slower than a developer's machine: re-filtering every glyph per full-width row made this page about
        // seven times slower than that one, the single pass about as slow. That depends on the number of rows, so their
        // letters are few and set ten times as wide: an unoptimized iOS test binary takes long over every one of them.
        assertTakesTimeLikeItsTwin(split, unsplit, times = 4) { lines(it) }
        val splitLines = lines(split)
        assertEquals("W".repeat(8), splitLines.first())
        assertEquals("L".repeat(3), splitLines[1])
    }

    @Test
    fun `glyphs mapped to a lone surrogate are skipped`() = runTest {
        suspend fun text(differences: String, content: String) = PdfTextExtractor.extract(
            PdfTestWriter.song("BT /F1 10 Tf 50 700 Td $content Tj ET", "/Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding << /BaseEncoding /WinAnsiEncoding /Differences [$differences] >>"),
        ).pages.single().lines.single().spans.joinToString("") { it.text }
        assertEquals("B", text("65 /uniD800 /B", "(AB)"))
        assertEquals("\ud83d\ude00", text("65 /u1F600", "(A)"))
        assertFalse(PdfTextExtractor.hasLoneSurrogate("a"))
        assertFalse(PdfTextExtractor.hasLoneSurrogate("\ud83d\ude00"))
        assertTrue(PdfTextExtractor.hasLoneSurrogate("\ud83d"))
        assertTrue(PdfTextExtractor.hasLoneSurrogate("\ude00"))
    }

    @Test
    fun `many fonts sharing one width array hit the document budget`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        // Twenty fonts writing 65,536 widths each are past the budget already; sixteen times as many stop at the same one.
        assertTakesTimeCapped(
            wholeSize = 320,
            inputOf = { fonts ->
                val writer = PdfTestWriter()
                writer.add("<< /Type /Catalog /Pages 2 0 R >>")
                writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << ${(1..fonts).joinToString(" ") { "/F$it ${it + 4} 0 R" }} >> >> >>")
                writer.add("<< /Type /Page /Parent 2 0 R /Contents 4 0 R >>")
                writer.stream("BT 50 700 Td " + (1..fonts).joinToString(" ") { "/F$it 10 Tf <0001> Tj" } + " ET")
                repeat(fonts) { writer.add("<< /Type /Font /Subtype /Type0 /BaseFont /Font$it /Encoding /Identity-H /DescendantFonts [${fonts + 5} 0 R] >>") }
                writer.add("<< /Type /Font /Subtype /CIDFontType2 /W ${fonts + 6} 0 R >>")
                writer.add("[0 65535 500]")
                writer.write()
            },
        ) { bytes ->
            assertFailsWith<PdfLimitException> { PdfTextExtractor.extract(bytes) }
        }
    }

    @Test
    fun `many fonts sharing one differences array hit the document budget`() = runTest {
        val fonts = 200
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << ${(1..fonts).joinToString(" ") { "/F$it ${it + 4} 0 R" }} >> >> >>")
        writer.add("<< /Type /Page /Parent 2 0 R /Contents 4 0 R >>")
        writer.stream("BT 50 700 Td " + (1..fonts).joinToString(" ") { "/F$it 10 Tf (a) Tj" } + " ET")
        repeat(fonts) { writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Font$it /Encoding << /Differences ${fonts + 5} 0 R >> >>") }
        writer.add("[0 " + "/uni0041 ".repeat(10_000) + "]")
        assertFailsWith<PdfLimitException> { PdfTextExtractor.extract(writer.write()) }
    }

    @Test
    fun `objects of millions of values together hit the syntax budget`() = runTest {
        val bytes = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (Song) Tj ET", brokenXref = true, extra = { writer ->
            repeat(25) { writer.add("[" + "[]".repeat(PdfSyntaxBudget.MAX_VALUES / 24) + "]") }
        })
        assertFailsWith<PdfLimitException> { PdfTextExtractor.extract(bytes) }
    }

    @Test
    fun `a header after junk is accepted`() = runTest {
        val song = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (hi) Tj ET")
        val extracted = PdfTextExtractor.extract("junk line\n".encodeToByteArray() + song)
        assertEquals("hi", extracted.pages.single().lines.single().spans.joinToString("") { it.text })
        assertFailsWith<IllegalArgumentException> { PdfFile(("x".repeat(1_999) + "\n").encodeToByteArray() + song) }
    }

    @Test
    fun `actual text on one baseline replaces its glyphs`() = runTest {
        suspend fun lines(content: String) = PdfTextExtractor.extract(PdfTestWriter.song(content)).pages.single().lines
            .map { line -> line.spans.joinToString("") { it.text } }.filter { it.isNotEmpty() }
        val shown = "BT /F1 10 Tf 1 0 0 1 60 700 Tm (b) Tj 1 0 0 1 50 700 Tm (a) Tj ET"
        assertEquals(listOf("\u05d0\u05d1"), lines("/Span << /ActualText <FEFF05D005D1> >> BDC $shown EMC"))
        val twoBaselines = "BT /F1 10 Tf 1 0 0 1 60 700 Tm (b) Tj 1 0 0 1 50 680 Tm (a) Tj ET"
        assertEquals(listOf("b", "a"), lines("/Span << /ActualText <FEFF05D005D1> >> BDC $twoBaselines EMC"))
        assertEquals(listOf("kept"), lines("/Span << /ActualText () >> BDC $shown EMC BT /F1 10 Tf 1 0 0 1 50 650 Tm (kept) Tj ET"))
        assertEquals(listOf("a b"), lines("/P << /MCID 0 >> BDC $shown EMC EMC"))
        assertEquals(listOf("a b"), lines("/Artifact BMC $shown EMC"))
    }

    @Test
    fun `actual text spells a cluster whose glyphs map to nothing where they are drawn`() = runTest {
        // Chrome's Telugu: a conjunct's glyphs map to U+0000 and only the ActualText spells them; a vowel sign mapped on
        // its own follows them.
        val font = "/Type /Font /Subtype /Type0 /BaseFont /NotoSansTelugu /Encoding /Identity-H /DescendantFonts [6 0 R] /ToUnicode 7 0 R"
        fun page(content: String) = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td $content ET", font, extra = { writer ->
            writer.add("<< /Type /Font /Subtype /CIDFontType2 /DW 500 >>")
            writer.stream("1 begincodespacerange <0000> <FFFF> endcodespacerange 4 beginbfchar <0001> <0000> <0002> <0C41> <0003> <0C28> <0004> <0C3F> endbfchar")
        })
        suspend fun spans(bytes: ByteArray) = PdfTextExtractor.extract(bytes).pages.single().lines.single().spans
        val cluster = "/Span << /ActualText <FEFF0C1A0C4D0C1A0C41> >> BDC <00010002> Tj EMC"
        assertEquals("నిచ్చున", spans(page("<00030004> Tj $cluster <0003> Tj")).joinToString("") { it.text })
        val unmapped = "/Span << /ActualText <FEFF0C2A0C4D0C300C47> >> BDC <00010001> Tj EMC"
        val spans = spans(page("<0003> Tj $unmapped <0003> Tj"))
        assertEquals("నప్రేన", spans.joinToString("") { it.text })
        assertEquals(55.0, spans[1].start)
        val twoBaselines = "/Span << /ActualText <FEFF0C2A> >> BDC <0001> Tj 0 -20 Td <0003> Tj EMC"
        assertTrue(PdfTextExtractor.extract(page("<0003> Tj $twoBaselines")).pages.single().lines.flatMap { it.spans }.none { it.text.isEmpty() })
    }

    @Test
    fun `nested actual text sequences over many glyphs hit the work budget`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        val shown = "BT /F1 10 Tf 50 700 Td (" + "a".repeat(55_000) + ") Tj 0 -20 Td (" + "a".repeat(55_000) + ") Tj ET "
        val content = "/Span << /ActualText (x) >> BDC ".repeat(1_000) + shown + "EMC ".repeat(1_000)
        assertFailsWith<PdfLimitException> { PdfTextExtractor.extract(PdfTestWriter.song(content)) }
    }

    @Test
    fun `inherited rotation keeps horizontal text and drops the other orientation`() = runTest {
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Rotate 90 /Resources << /Font << /F1 4 0 R >> >> >>")
        writer.add("<< /Type /Page /Contents 5 0 R >>")
        writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>")
        writer.stream("BT /F1 10 Tf 0 1 -1 0 100 50 Tm (Rotated) Tj 1 0 0 1 50 200 Tm (Vertical) Tj ET")
        val line = PdfTextExtractor.extract(writer.write()).pages.single().lines.single()
        assertEquals("Rotated", line.spans.joinToString("") { it.text })
        assertEquals(50.0, line.spans.first().start)
        assertEquals(56.0, line.spans.first().end)
    }

    @Test
    fun `drops running headers and page numbers but keeps paragraph gaps`() = runTest {
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [3 0 R 4 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 5 0 R >> >> >>")
        writer.add("<< /Type /Page /Contents 6 0 R >>")
        writer.add("<< /Type /Page /Contents 7 0 R >>")
        writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>")
        for (page in 1..2) writer.stream("BT /F1 10 Tf 50 780 Td (Songbook $page) Tj 1 0 0 1 50 700 Tm (First) Tj 1 0 0 1 50 684 Tm (Second) Tj 1 0 0 1 50 640 Tm (Third) Tj 1 0 0 1 50 20 Tm ($page) Tj ET")
        val pages = PdfTextExtractor.extract(writer.write()).pages
        assertEquals(2, pages.size)
        pages.forEach { page -> assertEquals(listOf("First", "Second", "", "Third"), page.lines.map { it.spans.joinToString("") { span -> span.text } }) }
    }

    @Test
    fun `drops page count footers on a single page but keeps the same text in the body`() = runTest {
        val bytes = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (1 / 1) Tj " +
            "1 0 0 1 50 684 Tm (Song lyrics) Tj 1 0 0 1 50 20 Tm (1 / 1) Tj ET")
        val lines = PdfTextExtractor.extract(bytes).pages.single().lines
        assertEquals(listOf("1 / 1", "Song lyrics"), lines.map { it.spans.joinToString("") { span -> span.text } })
    }

    @Test
    fun `keeps a time signature at the top of the page`() = runTest {
        val bytes = PdfTestWriter.song("BT /F1 10 Tf 50 780 Td (3/4) Tj 1 0 0 1 50 700 Tm (Song lyrics) Tj 1 0 0 1 50 20 Tm (2 / 3) Tj ET")
        val lines = PdfTextExtractor.extract(bytes).pages.single().lines
        assertEquals(listOf("3/4", "", "Song lyrics", "", "2 / 3"), lines.map { it.spans.joinToString("") { span -> span.text } })
    }

    @Test
    fun `rejects invalid page bounds and cyclic pages without failing the source`() = runTest {
        for (tree in listOf("/Kids [2 0 R]", "/Kids [3 0 R] /MediaBox [0 0 0 0]")) {
            val writer = PdfTestWriter()
            writer.add("<< /Type /Catalog /Pages 2 0 R >>")
            writer.add("<< /Type /Pages $tree >>")
            writer.add("<< /Type /Page >>")
            assertFails { PdfTextExtractor.extract(writer.write()) }
        }
    }

    @Test
    fun `accepts page boxes written with their corners in either order`() = runTest {
        val bytes = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (Flipped) Tj ET").decodeToString().replace("/MediaBox [0 0 612 792]", "/MediaBox [612 792 0 0]")
        assertEquals("Flipped", PdfTextExtractor.extract(bytes.encodeToByteArray()).pages.single().lines.single().spans.joinToString("") { it.text })
    }

    @Test
    fun `recovers from a corrupt compressed xref stream by scanning`() = runTest {
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> >>")
        writer.add("<< /Type /Page /Contents 5 0 R >>")
        writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
        writer.stream("BT /F1 10 Tf 50 700 Td (Recovered) Tj ET")
        val bytes = writer.writeXrefStream(predictor = true)
        // The byte after the zlib header opens the deflate block; 7 is a block type that does not exist.
        val text = CharArray(bytes.size) { (bytes[it].toInt() and 255).toChar() }.concatToString()
        bytes[text.lastIndexOf("stream\n") + "stream\n".length + 2] = 7
        assertEquals("Recovered", PdfTextExtractor.extract(bytes).pages.single().lines.single().spans.joinToString("") { it.text })
    }

    @Test
    fun `reads object streams and xref streams with PNG prediction`() = runTest {
        for (predictor in listOf(false, true)) {
            val writer = PdfTestWriter()
            writer.add("<< /Type /Catalog /Pages 2 0 R >>")
            writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> >>")
            writer.add("<< /Type /Page /Contents 5 0 R >>")
            writer.add("null")
            writer.stream("BT /F1 10 Tf 50 700 Td (Compressed) Tj ET")
            writer.stream("4 0 << /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>", "/Type /ObjStm /N 1 /First 4")
            val bytes = writer.writeXrefStream(mapOf(4 to (6 to 0)), predictor)
            assertEquals("Compressed", PdfTextExtractor.extract(bytes).pages.single().lines.single().spans.joinToString("") { it.text })
        }
        // An index that is off by one still finds the object by the number the header gives it.
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> >>")
        writer.add("<< /Type /Page /Contents 5 0 R >>")
        writer.add("null")
        writer.stream("BT /F1 10 Tf 50 700 Td (Compressed) Tj ET")
        writer.stream("4 0 << /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>", "/Type /ObjStm /N 1 /First 4")
        val bytes = writer.writeXrefStream(mapOf(4 to (6 to 1)))
        assertEquals("Compressed", PdfTextExtractor.extract(bytes).pages.single().lines.single().spans.joinToString("") { it.text })
    }

    @Test
    fun `incremental saves use the latest object and reject cyclic prev chains`() = runTest {
        val base = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (Old) Tj ET")
        val previous = Regex("startxref\\s+([0-9]+)").find(base.decodeToString())!!.groupValues[1]
        val content = "BT /F1 10 Tf 50 700 Td (New) Tj ET"
        val objectBytes = "5 0 obj\n<< /Length ${content.length} >>\nstream\n$content\nendstream\nendobj\n".encodeToByteArray()
        val offset = base.size + objectBytes.size
        val trailer = "xref\n5 1\n${base.size.toString().padStart(10, '0')} 00000 n \ntrailer\n<< /Size 6 /Prev $previous >>\nstartxref\n$offset\n%%EOF\n".encodeToByteArray()
        val updated = base + objectBytes + trailer
        assertEquals("New", PdfTextExtractor.extract(updated).pages.single().lines.single().spans.joinToString("") { it.text })
        // A damaged chain is recoverable by scanning the objects, without following the cycle indefinitely.
        val cyclic = base + objectBytes + trailer.decodeToString().replace("/Prev $previous", "/Prev $offset").encodeToByteArray()
        assertEquals("New", PdfTextExtractor.extract(cyclic).pages.single().lines.single().spans.joinToString("") { it.text })
    }

    @Test
    fun `form XObjects use their resources and matrix and ignore images`() = runTest {
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] /Resources << /XObject << /Form1 6 0 R /Image 7 0 R >> >> >>")
        writer.add("<< /Type /Page /Contents 5 0 R >>")
        writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
        writer.stream("/Image Do /Form1 Do")
        writer.stream("BT /F1 10 Tf 0 0 Td (Form text) Tj ET", "/Subtype /Form /Matrix [1 0 0 1 50 700] /Resources << /Font << /F1 4 0 R >> >>")
        writer.stream(byteArrayOf(1, 2, 3), "/Subtype /Image /Filter /DCTDecode")
        val spans = PdfTextExtractor.extract(writer.write()).pages.single().lines.single().spans
        assertEquals("Form text", spans.joinToString("") { it.text })
        assertEquals(50.0, spans.first().start)
    }

    @Test
    fun `extracts positioned strings in baseline order and recovers broken xref offsets`() = runTest {
        val content = "BT /F1 10 Tf 1 0 0 1 50 700 Tm (Am) Tj 1 0 0 1 92 700 Tm (C) Tj 1 0 0 1 50 688 Tm (Hello world) Tj ET"
        for (broken in listOf(false, true)) {
            val result = PdfTextExtractor.extract(PdfTestWriter.song(content, brokenXref = broken))
            val lines = result.pages.single().lines
            assertEquals(listOf("Am     C", "Hello world"), lines.map { it.spans.joinToString("") { span -> span.text } })
            assertEquals(50.0, lines[0].spans.first().start)
            assertEquals(56.0, lines[0].spans.first().end)
            assertEquals(92.0, lines[0].spans.last().start)
            assertTrue(lines[0].spans.first().isMonospace)
        }
    }

    @Test
    fun `lines carry their baselines growing down the page and the blank line between paragraphs none`() = runTest {
        val content = "BT /F1 10 Tf 1 0 0 1 50 700 Tm (Am) Tj 1 0 0 1 50 687 Tm (Hello world) Tj 1 0 0 1 50 600 Tm (Goodbye) Tj ET"
        val lines = PdfTextExtractor.extract(PdfTestWriter.song(content)).pages.single().lines
        assertEquals(listOf("Am", "Hello world", "", "Goodbye"), lines.map { it.spans.joinToString("") { span -> span.text } })
        val baselines = lines.map { it.baseline }
        assertEquals(null, baselines[2])
        assertEquals(13.0, baselines[1]!! - baselines[0]!!, 0.001)
        assertEquals(87.0, baselines[3]!! - baselines[1]!!, 0.001)
    }

    @Test
    fun `interprets text operators and graphics matrices`() = runTest {
        val content = "q 1 0 0 1 20 10 cm BT /F1 10 Tf 12 TL 1 0 0 1 30 690 Tm [(A) -400 (B)] TJ (C) ' 0 0 (D) \" 0 -12 TD (E) Tj T* (F) Tj 0 -12 Td (G) Tj ET Q"
        val lines = PdfTextExtractor.extract(PdfTestWriter.song(content)).pages.single().lines
        assertEquals(listOf("A B", "C", "D", "E", "F", "G"), lines.map { it.spans.joinToString("") { span -> span.text } })
        assertEquals(50.0, lines[0].spans.first().start)
        assertEquals(60.0, lines[0].spans.last().start)
    }

    @Test
    fun `decodes to Unicode chars ranges arrays ligatures and CID widths`() = runTest {
        val font = "/Type /Font /Subtype /Type0 /BaseFont /Embedded-Bold /Encoding /Identity-H /DescendantFonts [6 0 R] /ToUnicode 7 0 R"
        val bytes = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td <00010002000300040005> Tj ET", font, extra = { writer ->
            writer.add("<< /Type /Font /Subtype /CIDFontType2 /DW 500 /W [1 [1000 200] 3 5 600] >>")
            writer.stream("1 begincodespacerange <0000> <FFFF> endcodespacerange 1 beginbfchar <0001> <0151> endbfchar 1 beginbfrange <0002> <0003> <0041> endbfrange 1 beginbfrange <0004> <0005> [<00660069> <03A9>] endbfrange")
        })
        val spans = PdfTextExtractor.extract(bytes).pages.single().lines.single().spans
        assertEquals("\u0151ABfi\u03a9", spans.joinToString("") { it.text })
        assertEquals(listOf(50.0, 60.0, 62.0, 68.0, 74.0), spans.map { it.start })
        assertTrue(spans.first().isBold)
    }

    @Test
    fun `a ToUnicode entry that is not UTF-16 costs only its own glyph`() = runTest {
        val font = "/Type /Font /Subtype /Type0 /BaseFont /FreeSerif /Encoding /Identity-H /DescendantFonts [6 0 R] /ToUnicode 7 0 R"
        val bytes = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td <0001> Tj ET", font, extra = { writer ->
            writer.add("<< /Type /Font /Subtype /CIDFontType2 >>")
            writer.stream("1 begincodespacerange <0000> <FFFF> endcodespacerange 2 beginbfrange <0001> <0001> <0041> <0002> <0002> <10143> endbfrange")
        })
        assertEquals("A", PdfTextExtractor.extract(bytes).pages.single().lines.single().spans.joinToString("") { it.text })
    }

    @Test
    fun `ToUnicode ranges of entries that are not UTF-16 hit the document budget`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        // A hundred ranges of 65,536 entries each are past the budget already; sixteen times as many stop at the same one.
        val font = "/Type /Font /Subtype /Type0 /BaseFont /FreeSerif /Encoding /Identity-H /DescendantFonts [6 0 R] /ToUnicode 7 0 R"
        assertTakesTimeCapped(
            wholeSize = 1_600,
            inputOf = { ranges ->
                PdfTestWriter.song("BT /F1 10 Tf 50 700 Td <0001> Tj ET", font, extra = { writer ->
                    writer.add("<< /Type /Font /Subtype /CIDFontType2 >>")
                    writer.stream("1 begincodespacerange <0000> <FFFF> endcodespacerange $ranges beginbfrange " + "<0000> <FFFF> <41> ".repeat(ranges) + "endbfrange")
                })
            },
        ) { bytes ->
            assertFailsWith<PdfLimitException> { PdfTextExtractor.extract(bytes) }
        }
    }

    @Test
    fun `supports WinAnsi MacRoman standard and glyph name differences`() = runTest {
        val encodings = listOf(
            "/WinAnsiEncoding" to ("<E9>" to "\u00e9"),
            "/MacRomanEncoding" to ("<8E>" to "\u00e9"),
            "/StandardEncoding" to ("<AE>" to "\ufb01"),
            "<< /BaseEncoding /WinAnsiEncoding /Differences [65 /ohungarumlaut /uhungarumlaut /uni0416 /u1F600] >>" to ("<41424344>" to "\u0151\u0171\u0416\ud83d\ude00"),
        )
        for ((encoding, pair) in encodings) {
            val bytes = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td ${pair.first} Tj ET", "/Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding $encoding")
            assertEquals(pair.second, PdfTextExtractor.extract(bytes).pages.single().lines.single().spans.joinToString("") { it.text })
        }
        assertEquals("\u03a9", PdfFont.glyphName("Omegagreek"))
        assertEquals("\u0416", PdfFont.glyphName("Zhecyrillic"))
    }

    @Test
    fun `scanned malformed and unmapped documents are unreadable`() = runTest {
        assertFails { PdfTextExtractor.extract(PdfTestWriter.song("q Q")) }
        assertFails { PdfTextExtractor.extract("not a pdf".encodeToByteArray()) }
        assertFails { PdfTextExtractor.extract(PdfTestWriter.song("BT /F1 10 Tf (abc) Tj ET", "/Type /Font /Subtype /Type1 /BaseFont /Unknown")) }
        assertEquals("text", PdfTextExtractor.extract(PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (text) Tj ET")).pages.single().lines.single().spans.joinToString("") { it.text })
    }

    @Test
    fun `an encrypted document is told apart from an unreadable one`() = runTest {
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 792] >>")
        writer.add("<< /Type /Page /Contents 4 0 R >>")
        writer.stream("\u0001\u0002 not what was written \u0003")
        writer.add("<< /Filter /Standard /V 2 /R 3 /Length 128 /P -1340 >>")
        val trailer = "/Root 1 0 R /Encrypt 5 0 R"
        assertFailsWith<ProtectedDocumentException> { PdfTextExtractor.extract(writer.write(trailer)) }
        // The recovery scan finds it as well, where the cross-reference table is broken.
        assertFailsWith<ProtectedDocumentException> { PdfTextExtractor.extract(writer.write(trailer, brokenXref = true)) }
        // So does the one a page brings about by naming an object the table does not list.
        val page = PdfTestWriter.song("BT /F1 10 Tf 50 700 Td (text) Tj ET")
        val missing = page.decodeToString().replace("/F1 4 0 R", "/F1 9 0 R").encodeToByteArray()
        assertFailsWith<ProtectedDocumentException> { PdfTextExtractor.extract(missing + "trailer\n<< /Encrypt 5 0 R >>\n".encodeToByteArray()) }
    }

    @Test
    fun `a pdf’s italic text is read as italic`() = runTest {
        val italic = PdfTestWriter.song(
            content = "BT /F1 10 Tf 50 700 Td (Ring out) Tj ET",
            font = "/Type /Font /Subtype /Type1 /BaseFont /Helvetica-Italic /Encoding /WinAnsiEncoding",
        )
        assertTrue(PdfTextExtractor.extract(italic).pages.single().lines.single().spans.all { it.isItalic })
    }

    /** A document of one page showing [content], with the entries of [page]. */
    private fun pageOf(content: String, page: String): ByteArray {
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [3 0 R] /Resources << /Font << /F1 4 0 R >> >> $page >>")
        writer.add("<< /Type /Page /Parent 2 0 R /Contents 5 0 R >>")
        writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
        writer.stream(content)
        return writer.write()
    }

    private fun pages(first: String, second: String, secondPage: String = ""): ByteArray {
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [3 0 R 4 0 R] /MediaBox [0 0 612 792] /Resources << /Font << /F1 5 0 R >> >> >>")
        writer.add("<< /Type /Page /Parent 2 0 R /Contents 6 0 R >>")
        writer.add("<< /Type /Page /Parent 2 0 R /Contents 7 0 R $secondPage >>")
        writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
        writer.stream(first)
        writer.stream(second)
        return writer.write()
    }
}
