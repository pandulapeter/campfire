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
import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PdfRunningLinesTest {

    @Test
    fun `a numbered footer on every page is dropped while the text the pages share is kept`() = runTest {
        val pages = extract(4) { page ->
            val header = if (page == 1) "1 0 0 1 50 780 Tm (Songbook) Tj " else ""
            header + "1 0 0 1 50 700 Tm (Verse $page) Tj 1 0 0 1 50 400 Tm (The same chorus) Tj 1 0 0 1 50 20 Tm (Page $page of 4) Tj"
        }

        assertEquals(listOf("Songbook", "Verse 1", "The same chorus"), pages.first())
        (2..4).forEach { page -> assertEquals(listOf("Verse $page", "The same chorus"), pages[page - 1]) }
    }

    @Test
    fun `a header on half of the pages is a running header`() = runTest {
        val pages = extract(4) { page ->
            val header = if (page <= 2) "1 0 0 1 50 780 Tm (Songbook) Tj " else ""
            header + "1 0 0 1 50 700 Tm (Verse $page) Tj"
        }

        assertEquals((1..4).map { listOf("Verse $it") }, pages)
    }

    @Test
    fun `a header and a footer printed at both margins are dropped from a short last page read as columns`() = runTest {
        val pages = extract(3) { page ->
            val body = if (page < 3) (0 until 30).joinToString(" ") { "1 0 0 1 50 ${700 - it * 20} Tm (Line $page $it of a song sung across the whole width of its page) Tj" }
            else "1 0 0 1 50 700 Tm (The end) Tj 1 0 0 1 50 680 Tm (Fade out) Tj"
            "1 0 0 1 0 780 Tm (Song by Someone) Tj 1 0 0 1 380 780 Tm (https://example.com/song?id=12) Tj " +
                "1 0 0 1 0 20 Tm ($page of 3) Tj 1 0 0 1 480 20 Tm (26/10/2026, 14:25) Tj $body"
        }

        assertEquals(listOf("The end", "Fade out"), pages.last())
        assertEquals(30, pages.first().size)
    }

    @Test
    fun `a section heading that opens two pages is kept`() = runTest {
        val pages = extract(3) { page ->
            val heading = when (page) { 2 -> "1 0 0 1 50 780 Tm (Verse 2) Tj "; 3 -> "1 0 0 1 50 780 Tm (Verse 6) Tj "; else -> "" }
            heading + "1 0 0 1 50 700 Tm (A line sung on page $page) Tj"
        }

        assertEquals(listOf("Verse 2", "A line sung on page 2"), pages[1])
        assertEquals(listOf("Verse 6", "A line sung on page 3"), pages[2])
    }

    @Test
    fun `the titles of a few songs counted as their pages are stay`() = runTest {
        val pages = extract(12) { page ->
            val title = if (page in 4..8) "1 0 0 1 50 780 Tm (Psalm ${page + 19}) Tj " else ""
            title + "1 0 0 1 50 700 Tm (A line sung on page $page) Tj"
        }

        assertEquals((23..27).map { "Psalm $it" }, pages.subList(3, 8).map { it.first() })
    }

    @Test
    fun `a chapter’s header with a year in it is dropped after its first page`() = runTest {
        val pages = extract(20) { page ->
            (if (page in 4..9) "1 0 0 1 50 780 Tm (Our own songs 2013) Tj " else "") + "1 0 0 1 50 700 Tm (A line sung on page $page) Tj"
        }

        assertEquals(listOf("Our own songs 2013", "A line sung on page 4"), pages[3])
        (5..9).forEach { assertEquals(listOf("A line sung on page $it"), pages[it - 1]) }
    }

    @Test
    fun `a section label opening two pages over the same lines is kept`() = runTest {
        val pages = extract(3) { page ->
            val chorus = "1 0 0 1 50 740 Tm (Chorus) Tj 1 0 0 1 50 722 Tm (The chorus sung again) Tj 1 0 0 1 50 708 Tm (And its last line) Tj "
            "1 0 0 1 50 780 Tm (Songbook) Tj " + (if (page == 1) "" else chorus) + "1 0 0 1 50 500 Tm (A line sung on page $page) Tj"
        }

        assertEquals(listOf("A line sung on page 1"), pages[0])
        (2..3).forEach { page -> assertEquals(listOf("Chorus", "The chorus sung again", "And its last line", "A line sung on page $page"), pages[page - 1]) }
    }

    @Test
    fun `a footer lifted above the bottom margin is dropped when it ends every page at the same place`() = runTest {
        val pages = extract(3) { page ->
            val body = (0 until 4 + page).joinToString(" ") { "1 0 0 1 50 ${700 - it * 14} Tm (Line $it sung on page $page) Tj" }
            "$body 1 0 0 1 50 72 Tm (An Album \\(1999\\)) Tj 1 0 0 1 50 20 Tm (1 / 1) Tj"
        }

        (1..3).forEach { page -> assertEquals((0 until 4 + page).map { "Line $it sung on page $page" }, pages[page - 1]) }
    }

    @Test
    fun `a footer lifted above the bottom margin is dropped from pages of one column and of two`() = runTest {
        val pages = extract(8) { page ->
            fun column(x: Int) = (0 until 20).joinToString(" ") { "1 0 0 1 $x ${700 - it * 14} Tm (Line $it on page $page) Tj" }
            val part = if (page <= 4) "Part I" else "Part II"
            "${column(50)} ${if (page % 2 == 0) column(330) else ""} 1 0 0 1 50 72 Tm ($part) Tj 1 0 0 1 480 72 Tm (${page + 10}) Tj"
        }

        assertEquals((1..8).map { page -> List(if (page % 2 == 0) 2 else 1) { List(20) { "Line $it on page $page" } }.flatten() }, pages.map { page -> page.filter { it != "Part I" } })
    }

    @Test
    fun `a header set under a wide top margin is dropped after its first page while the titles under it stay`() = runTest {
        val parts = listOf("hills", "sea", "road")
        val pages = extract(12) { page ->
            val part = "Songs of the ${parts[(page - 1) / 4]}"
            "1 0 0 1 200 700 Tm ($part) Tj 1 0 0 1 50 670 Tm (Title $page) Tj ${(0 until 5).joinToString(" ") { "1 0 0 1 50 ${640 - it * 14} Tm (Line $it on page $page) Tj" }}"
        }

        assertEquals(listOf(1, 5, 9), (1..12).filter { page -> pages[page - 1].any { it.startsWith("Songs of") } })
        assertEquals((1..12).map { "Title $it" }, pages.map { page -> page.first { it.startsWith("Title") } })
    }

    @Test
    fun `the names atop a book’s pages stay where most differ`() = runTest {
        val names = listOf("The Rowans", "The Rowans", "The Rowans", "Alder", "Birch", "Cedar")
        val pages = extract(6) { page -> "1 0 0 1 50 700 Tm (${names[page - 1]}) Tj 1 0 0 1 50 670 Tm (Line on page $page) Tj" }

        assertEquals(names, pages.map { it.first() })
    }

    @Test
    fun `a header parted from its page number by a rule is dropped from a chapter of a few pages`() = runTest {
        val pages = extract(12) { page -> "1 0 0 1 50 780 Tm (Songs of the ${if (page < 6) "hills" else "sea"}____${page + 6}) Tj 1 0 0 1 50 700 Tm (Line on page $page) Tj" }

        assertEquals((1..12).map { listOf("Line on page $it") }, pages)
    }

    @Test
    fun `the chords opening most pages at the same place are no header`() = runTest {
        val pages = extract(4) { page -> "1 0 0 1 50 700 Tm (G        C        ${if (page == 1) "D" else "G"}) Tj 1 0 0 1 50 688 Tm (A line sung on page $page) Tj 1 0 0 1 50 600 Tm (And one more of page $page) Tj" }

        (1..3).forEach { assertEquals(listOf("G        C        G", "A line sung on page ${it + 1}", "And one more of page ${it + 1}"), pages[it]) }
    }

    @Test
    fun `a page number lifted above the bottom margin is dropped where it counts the pages`() = runTest {
        fun pages(number: (Int) -> Int) = List(4) { index -> "1 0 0 1 50 700 Tm (Verse $index) Tj 1 0 0 1 50 100 Tm (${number(index)}) Tj" }

        assertEquals((0..3).map { listOf("Verse $it") }, extract(4) { page -> pages { it + 6 }[page - 1] })
        assertEquals(listOf("Verse 0", "7"), extract(4) { page -> pages { it * it + 7 }[page - 1] }.first())
    }

    @Test
    fun `a songbook’s footer counting each song’s pages is dropped`() = runTest {
        val footers = listOf("Page 1 of 1", "Page 1 of 3", "Page 2 of 3", "Page 3 of 3")
        val pages = extract(4) { page -> "1 0 0 1 50 700 Tm (A line sung on page $page) Tj 1 0 0 1 50 20 Tm (${footers[page - 1]}) Tj" }

        assertEquals((1..4).map { listOf("A line sung on page $it") }, pages)
    }

    @Test
    fun `a time signature opening each page at the same place is kept`() = runTest {
        val signatures = listOf("6/8", "3/4", "2/4", "3/4")
        val pages = extract(4) { page -> "1 0 0 1 50 780 Tm (${signatures[page - 1]}) Tj 1 0 0 1 50 700 Tm (A line sung on page $page) Tj" }

        assertEquals((1..4).map { listOf(signatures[it - 1], "A line sung on page $it") }, pages)
    }

    @Test
    fun `numbered titles larger than the text stay however many pages in a row they open`() = runTest {
        fun page(number: Int, size: Int) = "/F1 $size Tf 1 0 0 1 50 750 Tm (Psalm $number) Tj /F1 10 Tf 1 0 0 1 50 700 Tm (A line sung on page $number) Tj 1 0 0 1 50 680 Tm (And one more on page $number) Tj"

        // Over a part of the document, and over all of it.
        assertEquals((8..21).map { "Psalm $it" }, extract(30) { if (it in 8..21) page(it, size = 14) else "1 0 0 1 50 700 Tm (Another page $it) Tj" }.subList(7, 21).map { it.first() })
        assertEquals((1..14).map { "Psalm $it" }, extract(14) { page(it, size = 14) }.map { it.first() })
        // One no larger than the text, or as large as it is over the title itself, is a header.
        assertEquals((1..14).map { "A line sung on page $it" }, extract(14) { page(it, size = 10) }.map { it.first() })
        assertEquals((1..14).map { "Song ${"ABCDEFGHIJKLMN"[it - 1]}" }, extract(14) { "/F1 12 Tf 1 0 0 1 50 725 Tm (Song ${"ABCDEFGHIJKLMN"[it - 1]}) Tj ${page(it, size = 14)}" }.map { it.first() })
    }

    @Test
    fun `a header larger than the text that counts the pages is no title`() = runTest {
        fun page(number: Int, header: String) = "/F1 12 Tf 1 0 0 1 50 750 Tm ($header) Tj /F1 10 Tf 1 0 0 1 50 700 Tm (A line sung on page $number) Tj 1 0 0 1 50 680 Tm (And one more on page $number) Tj"
        val headers = listOf<(Int) -> String>({ "Page $it" }, { "Strana $it" }, { "Pag. $it" }, { "Blad $it" }, { "Green River - $it" }, { "Green River - page $it of 14" }, { "Green River $it" }, { "Camp Songbook 2019 $it" })
        headers.forEach { header ->
            assertEquals((1..14).map { "A line sung on page $it" }, extract(14) { page(it, header(it)) }.map { it.first() })
            assertEquals((8..21).map { "A line sung on page $it" }, extract(30) { if (it in 8..21) page(it, header(it)) else "1 0 0 1 50 700 Tm (Another page $it) Tj" }.subList(7, 21).map { it.first() })
        }
        assertEquals(listOf("Rowan", "A line sung on page 2", "A line sung on page 3"), extract(3) { page(it, if (it == 1) "Rowan" else "Page $it") }.map { it.first() })
    }

    @Test
    fun `chords and a call for the chorus ending most pages at one height are no footer`() = runTest {
        listOf("G  D  G", "Chorus", "Repeat chorus").forEach { end ->
            // Six pages of eight share it, then all of them.
            listOf(6, 8).forEach { count ->
                val pages = extract(8) { page ->
                    "1 0 0 1 50 700 Tm (A line sung on page $page) Tj 1 0 0 1 50 200 Tm (${if (page <= count) end else "And so ends page $page"}) Tj"
                }
                assertEquals(List(count) { end }, pages.take(count).map { it.last() })
            }
        }
    }

    @Test
    fun `a footer that reads as a chorus but counts the pages or holds a long number is dropped`() = runTest {
        listOf<(Int) -> String>({ "Ref. 1234" }, { "Chorus $it" }).forEach { foot ->
            val pages = extract(8) { "1 0 0 1 50 700 Tm (A line sung on page $it) Tj 1 0 0 1 50 200 Tm (${foot(it)}) Tj" }

            assertEquals((1..8).map { listOf("A line sung on page $it") }, pages)
        }
    }

    @Test
    fun `a chapter’s name on every other page of its stretch is dropped after its first`() = runTest {
        val pages = extract(20) { page ->
            val header = if (page in 6..12 && page % 2 == 0) "1 0 0 1 ${if (page % 4 == 0) 50 else 80} 780 Tm (Songs of the sea) Tj " else ""
            header + "1 0 0 1 50 700 Tm (A line sung on page $page) Tj"
        }

        assertEquals((1..20).map { listOfNotNull("Songs of the sea".takeIf { _ -> it == 6 }, "A line sung on page $it") }, pages)
    }

    @Test
    fun `a footer counting the pages of a part of the document is dropped on either side`() = runTest {
        val pages = extract(20) { page ->
            val footer = if (page > 14) "1 0 0 1 ${if (page % 2 == 0) 50 else 400} 20 Tm (Songbook ${page + 7}) Tj " else ""
            footer + "1 0 0 1 50 700 Tm (A line sung on page $page) Tj"
        }

        assertEquals((1..20).map { listOf("A line sung on page $it") }, pages)
    }

    @Test
    fun `numbered titles of one name on pages in a row and a line under a title are kept`() = runTest {
        val pages = extract(20) { page ->
            val title = when (page) { in 4..6 -> "$page. Magnificat"; in 14..17 -> "Psalm ${page + 9}"; else -> "Song of page ${"abcdefghijklmnopqrst"[page - 1]}" }
            "1 0 0 1 50 780 Tm ($title) Tj 1 0 0 1 50 765 Tm (${if (page in 9..12) "Traditional" else "By $title"}) Tj 1 0 0 1 50 700 Tm (A line sung on page $page) Tj"
        }

        assertEquals("4. Magnificat", pages[3].first())
        assertEquals("6. Magnificat", pages[5].first())
        (14..17).forEach { assertEquals("Psalm ${it + 9}", pages[it - 1].first()) }
        (9..12).forEach { assertEquals("Traditional", pages[it - 1][1]) }
    }

    @Test
    fun `a song’s own capo - label - or chords atop a few pages in a row are kept`() = runTest {
        listOf("Capo 2", "Chorus", "G   D", "4/4").forEach { text ->
            val pages = extract(20) { page ->
                (if (page in 6..9) "1 0 0 1 50 780 Tm ($text) Tj " else "") + "1 0 0 1 50 700 Tm (A line sung on page $page) Tj"
            }
            (6..9).forEach { assertEquals(text, pages[it - 1].first()) }
        }
    }

    @Test
    fun `a song’s title is kept on its first page where it runs over all the others`() = runTest {
        val pages = extract(4) { page ->
            val title = if (page == 1) "/F1 18 Tf 1 0 0 1 150 745 Tm (Riverlight) Tj /F1 10 Tf " else "1 0 0 1 260 770 Tm (Riverlight) Tj "
            title + "1 0 0 1 50 700 Tm (A line sung on page $page) Tj"
        }

        assertEquals(listOf("Riverlight", "A line sung on page 1"), pages.first())
        (2..4).forEach { assertEquals(listOf("A line sung on page $it"), pages[it - 1]) }
    }

    @Test
    fun `the last line of a refrain ending a few pages in a row is kept`() = runTest {
        val pages = extract(20) { page ->
            val refrain = if (page in 9..11) " 1 0 0 1 50 ${70 + page} Tm (All of us together) Tj 1 0 0 1 50 ${50 + page} Tm (Sing it once again) Tj" else ""
            "1 0 0 1 50 700 Tm (A line sung on page $page) Tj$refrain"
        }

        (9..11).forEach { assertEquals(listOf("A line sung on page $it", "All of us together", "Sing it once again"), pages[it - 1]) }
    }

    @Test
    fun `a page count written out is this page’s own only`() {
        assertTrue(PdfRunningLines.isPageCount("2 of 3", page = 2, pageCount = 3))
        assertTrue(PdfRunningLines.isPageCount("Page 2 of 3", page = 2, pageCount = 3))
        assertFalse(PdfRunningLines.isPageCount("2 of 3", page = 1, pageCount = 3))
        assertFalse(PdfRunningLines.isPageCount("One of 3", page = 1, pageCount = 3))
    }

    @Test
    fun `a top margin of as many lines as its page takes time in proportion to them`() {
        assertTakesTimeInProportion(
            wholeSize = 20_000,
            inputOf = { size ->
                val lines = List(size) { PdfLineLayout.Line(listOf(ChordSheet.Span("Line $it", 0.0, 10.0, 0.1)), 1.0 + it * 0.03) }
                PdfTextExtractor.Page(lines, height = 1_000_000.0, edges = lines)
            },
        ) { page ->
            PdfRunningLines.runningLines(listOf(page, page))
        }
    }

    @Test
    fun `a top margin of page numbers between lines of text takes time in proportion to them`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        assertTakesTimeInProportion(
            wholeSize = 120_000,
            inputOf = { size ->
                val content = (0 until size).joinToString(" ") { "1 0 0 1 0 ${999_000.0 - it * 0.05} Tm (${if (it % 2 == 0) "1" else "a"}) Tj" }
                val writer = PdfTestWriter()
                writer.add("<< /Type /Catalog /Pages 2 0 R >>")
                writer.add("<< /Type /Pages /Kids [3 0 R] /MediaBox [0 0 612 999999] /Resources << /Font << /F1 4 0 R >> >> >>")
                writer.add("<< /Type /Page /Parent 2 0 R /Contents 5 0 R >>")
                writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
                writer.stream("BT /F1 0.1 Tf $content ET")
                size to writer.write()
            },
        ) { (size, document) ->
            assertEquals(size / 2, PdfTextExtractor.extract(document).pages.single().lines.size)
        }
    }

    /** The lines of a document of [count] pages in 10-point Courier, each page's content made by [content]. */
    private suspend fun extract(count: Int, content: (page: Int) -> String): List<List<String>> {
        val writer = PdfTestWriter()
        writer.add("<< /Type /Catalog /Pages 2 0 R >>")
        writer.add("<< /Type /Pages /Kids [${(1..count).joinToString(" ") { "${it + 3} 0 R" }}] /MediaBox [0 0 612 792] /Resources << /Font << /F1 3 0 R >> >> >>")
        writer.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
        (1..count).forEach { writer.add("<< /Type /Page /Parent 2 0 R /Contents ${it + count + 3} 0 R >>") }
        (1..count).forEach { writer.stream("BT /F1 10 Tf ${content(it)} ET") }
        return PdfTextExtractor.extract(writer.write()).pages.map { page ->
            page.lines.map { line -> line.spans.joinToString("") { it.text } }.filter { it.isNotEmpty() }
        }
    }
}
