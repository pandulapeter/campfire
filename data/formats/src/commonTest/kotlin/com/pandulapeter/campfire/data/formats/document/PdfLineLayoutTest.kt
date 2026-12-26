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
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PdfLineLayoutTest {

    @Test
    fun `chords set in monospace behind the words of each line stay on their lines`() {
        val page = (0 until 4).flatMap { glyphs("Few words here", 50.0, 100.0 + it * 12, isMonospace = false) + glyphs("C G", 300.0, 100.0 + it * 12, isMonospace = true) }

        assertEquals(List(4) { "Few words here C G" }, texts(PdfLineLayout.buildLines(page, height = 792.0) {}))
    }

    @Test
    fun `a superscript belongs to the word it follows - never a line of its own`() = runTest {
        val content = "BT /F1 20 Tf 1 0 0 1 50 700 Tm ([Capo 2) Tj /F1 13 Tf 1 0 0 1 134 707 Tm (nd) Tj " +
            "/F1 20 Tf 1 0 0 1 149.6 700 Tm (]) Tj 1 0 0 1 50 670 Tm (H) Tj /F1 13 Tf 1 0 0 1 62 666 Tm (2) Tj " +
            "/F1 20 Tf 1 0 0 1 69.8 670 Tm (O) Tj 1 0 0 1 50 640 Tm (Lyric line) Tj " +
            // Half of the type's size above it, the most a chord's suffix is raised, and a rounding more.
            "1 0 0 1 50 600 Tm (D) Tj /F1 13 Tf 1 0 0 1 62 610.2 Tm (4) Tj ET"
        val lines = PdfTextExtractor.extract(PdfTestWriter.song(content)).pages.single().lines

        assertEquals(listOf("[Capo 2nd]", "H2O", "Lyric line", "D4"), lines.map { line -> line.spans.joinToString("") { it.text } })
    }

    @Test
    fun `a line of text starting where one beside the huge letters of a banner ends is no part of it`() {
        val beside = glyphs("Sign up", 50.0, 100.0, isMonospace = false) + PdfLineLayout.Positioned(ChordSheet.Span("80%", 300.0, 360.0, 36.0), 100.0)
        val line = glyphs("Paper boat", 85.0, 119.0, isMonospace = false)

        assertEquals("Paper boat", texts(PdfLineLayout.rows(beside + line) {}).last())
    }

    @Test
    fun `an accidental raised beside its letter in type as large belongs to it`() {
        fun glyph(text: String, start: Double, y: Double, size: Double) = PdfLineLayout.Positioned(ChordSheet.Span(text, start, start + 6.0, size), y)
        // As the LaTeX songs package sets a B flat over a lyric, in the names of the Romance languages.
        val chord = listOf(glyph("S", 50.0, 100.0, 12.0), glyph("I", 56.0, 100.0, 12.0), glyph("\u266d", 62.0, 97.34, 10.9))
        val lyric = listOf(glyph("l", 50.0, 110.0, 12.0), glyph("a", 56.0, 110.0, 12.0))

        assertEquals(listOf("SI\u266d", "la"), PdfLineLayout.rows(chord + lyric) {}.map { it.text })
    }

    @Test
    fun `a seventh raised over its chord belongs to it in a line starting with a letter as tall as two and after a blank`() {
        val row = glyphs("Sing it   H", 50.0, 100.0, isMonospace = false) + PdfLineLayout.Positioned(ChordSheet.Span("1", 30.0, 45.0, 31.0), 100.0)
        fun suffix(text: String, start: Double) = text.mapIndexed { index, character -> PdfLineLayout.Positioned(ChordSheet.Span(character.toString(), start + index * 3.0, start + (index + 1) * 3.0, 5.0), 96.0) }

        assertTrue(texts(PdfLineLayout.rows(row + suffix("7", 105.0)) {}).single().endsWith("H7"))
        assertTrue(texts(PdfLineLayout.rows(row + suffix(" Maj7", 105.0)) {}).single().endsWith("HMaj7"))
    }

    @Test
    fun `what is raised left of a word read from the right belongs to it`() {
        val word = glyphs("םולש", 50.0, 100.0, isMonospace = false)
        val raised = PdfLineLayout.Positioned(ChordSheet.Span("2", 47.0, 50.0, 5.0), 96.0)

        assertEquals(listOf("שלום2"), texts(PdfLineLayout.rows(word + raised) {}))
        assertEquals(2, PdfLineLayout.rows(glyphs("mill", 50.0, 100.0, isMonospace = false) + raised) {}.size)
    }

    @Test
    fun `a line of text over a line of blanks in larger type is raised on nothing`() {
        fun blank(start: Double, size: Double) = PdfLineLayout.Positioned(ChordSheet.Span(" ", start, start + size / 4, size), 105.0)

        assertEquals("Sing it", PdfLineLayout.rows(glyphs("Sing it", 50.0, 100.0, isMonospace = false) + blank(50.0, 4.0) + blank(300.0, 12.0)) {}.first { it.text.isNotBlank() }.text)
    }

    @Test
    fun `the figures raised over two chords of a row belong to them where a blank of theirs stands apart`() {
        fun raised(text: String, start: Double) = PdfLineLayout.Positioned(ChordSheet.Span(text, start, start + 4.0, 5.0), 96.0)
        val row = glyphs("Sing it   F G d/a", 50.0, 100.0, isMonospace = false)

        assertEquals("Sing it   F7 G d9/a", texts(PdfLineLayout.rows(row.map { if (it.span.start < 125.0) it else it.copy(span = it.span.copy(start = it.span.start + 5.0, end = it.span.end + 5.0)) } + raised("7", 104.9) + raised(" ", 115.0) + raised("9", 125.0)) {}).single())
    }

    @Test
    fun `thousands of tiny runs beside a few lines take time in proportion to them`() {
        assertTakesTimeInProportion(
            wholeSize = 20_000,
            inputOf = { size ->
                (0 until 5).flatMap { line ->
                    val y = line * 2_000.0
                    listOf(PdfLineLayout.Positioned(ChordSheet.Span("H", 0.0, 600.0, 1_000.0), y)) +
                        List(size) { PdfLineLayout.Positioned(ChordSheet.Span("r", 600.0 + it * 0.06, 600.06 + it * 0.06, 0.1), y + 1.0 + it * 0.023) }
                }
            },
        ) { glyphs ->
            PdfLineLayout.rows(glyphs) {}
        }
    }

    @Test
    fun `a baseline of glyphs all set far apart takes time in proportion to them`() {
        assertTakesTimeInProportion(
            wholeSize = 200_000,
            inputOf = { size -> List(size) { PdfLineLayout.Positioned(ChordSheet.Span("a", it * 50.0, it * 50.0 + 5.0, 8.0), 100.0) } },
        ) { glyphs ->
            PdfLineLayout.rows(glyphs) {}
        }
    }

    /** [text] set from [start] at [y], a glyph every [width] points, in monospace where [isMonospace] says. */
    private fun glyphs(text: String, start: Double, y: Double, isMonospace: Boolean, width: Double = 5.0) = text.mapIndexed { index, character ->
        PdfLineLayout.Positioned(ChordSheet.Span(character.toString(), start + index * width, start + (index + 1) * width, 8.0, isMonospace = isMonospace), y)
    }

    private fun texts(lines: List<PdfLineLayout.Line>) = lines.map { it.text.trim() }

    @Test
    fun `a control printed far beside a monospace row on its baseline is a line of its own`() {
        val row = glyphs("Cm      G", 300.0, 100.0, isMonospace = true)
        val button = glyphs("Change key", 50.0, 100.3, isMonospace = false)

        assertEquals(listOf("Change key", "Cm      G"), texts(PdfLineLayout.rows(button + row) {}))
    }

    @Test
    fun `a control printed right of a monospace chord row leaves the row over its lyric`() {
        val button = glyphs("Change key", 300.0, 100.3, isMonospace = false)
        val row = glyphs("Cm      G", 50.0, 100.0, isMonospace = true)
        val lyric = glyphs("Hello there world", 50.0, 112.0, isMonospace = true)

        assertEquals(listOf("Change key", "Cm      G", "Hello there world"), texts(PdfLineLayout.rows(row + button + lyric) {}))
    }

    @Test
    fun `a control printed left of a monospace chord row on a right-to-left page leaves the row over its lyric`() {
        val button = glyphs("Change key", 50.0, 100.3, isMonospace = false)
        val row = glyphs("Am", 300.0, 100.0, isMonospace = true)
        val lyric = glyphs("שלום עולם אחד שתיים שלוש", 230.0, 112.0, isMonospace = true)

        val lines = texts(PdfLineLayout.rows(button + row + lyric) {})
        assertEquals(listOf("Change key", "Am"), lines.take(2))
        assertEquals(3, lines.size)
    }

    @Test
    fun `a monospace chord row keeps its wide gaps`() {
        val row = glyphs("Am", 50.0, 100.0, isMonospace = true) + glyphs("G", 250.0, 100.0, isMonospace = true)

        assertEquals(1, PdfLineLayout.rows(row) {}.size)
    }

    @Test
    fun `a proportional line keeps a monospace word set a little apart`() {
        val line = glyphs("Play", 50.0, 100.0, isMonospace = false) + glyphs("Am", 80.0, 100.0, isMonospace = true)

        assertEquals(1, PdfLineLayout.rows(line) {}.size)
    }

    @Test
    fun `two columns are read one after the other`() = runTest {
        val left = (1..6).map { Placed(50, 700 - it * 12, "Left $it") }
        val right = (1..6).map { Placed(320, 700 - it * 12, "Right $it") }

        assertEquals((1..6).map { "Left $it" } + (1..6).map { "Right $it" }, lines(left + right))
    }

    @Test
    fun `each line names its column and a title over both columns names none`() = runTest {
        val title = Placed(50, 740, "T".repeat(55))
        val left = (1..6).map { Placed(50, 700 - it * 12, "Left $it") }
        val right = (1..6).map { Placed(320, 700 - it * 12, "Right $it") }
        val lines = PdfTextExtractor.extract(PdfTestWriter.song(content(listOf(title) + left + right))).pages.single().lines
            .filter { line -> line.spans.any { it.text.isNotBlank() } }

        assertEquals(listOf<Int?>(null) + List(6) { 0 } + List(6) { 1 }, lines.map { it.column })
    }

    @Test
    fun `a right column shorter than the left one is still read after it`() = runTest {
        val left = (1..6).map { Placed(50, 700 - it * 12, "Left $it") }
        val right = (1..2).map { Placed(320, 700 - it * 12, "Right $it") }

        assertEquals((1..6).map { "Left $it" } + (1..2).map { "Right $it" }, lines(left + right))
    }

    @Test
    fun `a short second column of widely typed chord rows is one though a line crosses its gutter`() = runTest {
        val left = (0 until 20).map { Placed(50, 700 - it * 12, "A longer lyric on the left") }
        val right = (0 until 5).flatMap { listOf(Placed(320, 700 - it * 24, "G".padStart(30)), Placed(320, 688 - it * 24, "Right $it")) }
        val crossing = Placed(50, 700 - 20 * 12, "A closing line that goes on well past the first column and into the second one")

        val read = lines(left + right + crossing)

        assertEquals(List(20) { "A longer lyric on the left" }, read.take(20))
        assertEquals("Right 0", read[21])
    }

    @Test
    fun `chord rows padded with spaces over the gutter do not cut the columns into bands`() = runTest {
        val left = (1..8).flatMap { listOf(Placed(50, 712 - it * 24, "Am   C".padEnd(55)), Placed(50, 700 - it * 24, "Left lyric $it")) }
        val right = (1..8).flatMap { listOf(Placed(320, 712 - it * 24, "G    D"), Placed(320, 700 - it * 24, "Right lyric $it")) }
        fun column(side: String) = (1..8).flatMap { listOf(if (side == "Left") "Am   C" else "G    D", "$side lyric $it") }

        assertEquals(column("Left") + column("Right"), lines(left + right).map { it.trim() })
    }

    @Test
    fun `a chord row typed with spaces between its chords has no gutter among them`() = runTest {
        val song = (0 until 4).flatMap { listOf(Placed(50, 712 - it * 24, "Am        Dm   G"), Placed(50, 700 - it * 24, if (it < 2) "Few words" else "Few words more here")) }

        assertEquals(song.map { it.text }, lines(song))
    }

    @Test
    fun `a chord past the end of its lyric stays in the first column`() = runTest {
        val left = (0 until 5).flatMap { listOfNotNull(Placed(50, 700 - it * 28, "C     Am             Dm"), Placed(226, 700 - it * 28, "G").takeIf { _ -> it < 2 }, Placed(50, 688 - it * 28, "Lyric line on the left side")) }
        val right = (0 until 5).flatMap { listOf(Placed(300, 700 - it * 28, "F     Dm"), Placed(300, 688 - it * 28, "Lyric line on the right")) }
        val lines = lines(listOf(Placed(236, 730, "Played in C major")) + left + right).map { it.replace(Regex(" +"), " ").trim() }

        assertEquals(listOf("Played in C major") + List(5) { listOf(if (it < 2) "C Am Dm G" else "C Am Dm", "Lyric line on the left side") }.flatten() + List(5) { listOf("F Dm", "Lyric line on the right") }.flatten(), lines)
    }

    @Test
    fun `a chord row typed over a lyric crossing the gutter is not cut by it`() = runTest {
        val left = (0 until 6).map { Placed(50, 700 - it * 12, "Lyric line on the left") }
        val right = (0 until 6).map { Placed(300, 700 - it * 12, "Lyric line on the right") }
        val whole = listOf(Placed(50, 616, "C                                             G"), Placed(50, 604, "One lyric line that goes over the gutter to the right"))
        val lines = lines(left + right + whole)

        assertEquals(whole.map { it.text }, lines.takeLast(2))
    }

    @Test
    fun `chords printed in a column of their own beside the words stay on their lines`() = runTest {
        val chords = listOf("C G", "a F", "C G C", "d")
        val page = (0..7).flatMap { listOf(Placed(50, 700 - it * 14, "Paper boat upon the river $it"), Placed(330, 700 - it * 14, chords[it % 4])) }

        assertEquals((0..7).map { "Paper boat upon the river $it ${chords[it % 4]}" }, lines(page).map { it.trim().replace(Regex(" +"), " ") })
    }

    @Test
    fun `chords beside the words stay on their lines though the song opens with a row of them`() = runTest {
        val chords = listOf("C G", "a F", "C G C", "d")
        val page = listOf(Placed(50, 714, "C  G  F  G")) + (0..7).flatMap { listOf(Placed(50, 700 - it * 14, "Paper boat upon the river $it"), Placed(330, 700 - it * 14, chords[it % 4])) }

        assertEquals("Paper boat upon the river 0 C G", lines(page)[1].trim().replace(Regex(" +"), " "))
    }

    @Test
    fun `the sevenths raised over the chords behind the words stay on their lines`() = runTest {
        val song = (0 until 6).flatMap { listOf(Placed(50, 700 - it * 17, "Few words here".padEnd(40) + "C  F  G", size = 14), Placed(419, 706 - it * 17, "7", size = 8)) }
        val lines = lines(song).map { it.replace(Regex(" +"), " ").trim() }

        assertEquals(List(6) { "Few words here C F7 G" }, lines)
    }

    @Test
    fun `the sevenths raised over the chords behind the words are none of the line they are level with`() = runTest {
        // The words are set at a step of their own, so a seventh is level with a line of theirs, or has one between it and its chord.
        val chords = (0 until 6).flatMap { listOf(Placed(300, 700 - it * 17, "C  F  G", size = 14), Placed(333, 706 - it * 17, "7", size = 8)) }
        val words = listOf(706, 687, 675, 655, 638, 621).map { Placed(50, it, "Few words here", size = 9) }
        val lines = lines(words + chords).map { it.replace(Regex(" +"), " ").trim() }

        assertEquals(6, lines.count { it.endsWith("C F7 G") }, lines.toString())
        assertEquals(6, lines.count { it.startsWith("Few words here") }, lines.toString())
    }

    @Test
    fun `a chord standing clear of the words of the lyric close under its row stays in the row`() = runTest {
        // The gaps of the lyric are where the chords over it start, as a word begins with its chord.
        val song = (0 until 5).flatMap { listOf(Placed(50, 705 - it * 30, "G", size = 8), Placed(122, 705 - it * 30, "D", size = 8), Placed(50, 700 - it * 30, "Because    my friend", size = 12)) }

        assertEquals(5, lines(song).count { it.replace(Regex(" +"), " ").trim() == "G D" }, lines(song).toString())
    }

    @Test
    fun `a second column of few lines and mostly chords stays a column beside a song`() = runTest {
        val left = listOf("Ref:", "G   D", "Paper boat upon the river", "C   G", "Lantern in the window").mapIndexed { index, text -> Placed(50, 700 - index * 14, text) }
        val right = listOf("a   F", "Down to the sea we go", "C   G").mapIndexed { index, text -> Placed(330, 700 - index * 14, text) }

        assertEquals((left + right).map { it.text.replace(Regex(" +"), " ") }, lines(left + right).map { it.trim().replace(Regex(" +"), " ") })
    }

    @Test
    fun `the chords of one row set at uneven heights are one row`() = runTest {
        val page = listOf(Placed(50, 704, "Am"), Placed(120, 700, "G"), Placed(200, 704, "C"), Placed(50, 688, "Paper boat upon the river and the sea"))

        assertEquals(listOf("Am" + " ".repeat(10) + "G" + " ".repeat(12) + "C", "Paper boat upon the river and the sea"), lines(page).map { it.trimEnd() })
    }

    @Test
    fun `a line printed twice to look bold is read once`() = runTest {
        val shown = listOf(0.0, 0.3).joinToString(" ") { "BT /F1 12 Tf 1 0 0 1 ${50 + it} 700 Tm (All still hills) Tj ET" }

        assertEquals("All still hills", PdfTextExtractor.extract(PdfTestWriter.song(shown)).pages.single().lines.single().spans.joinToString("") { it.text })
    }

    @Test
    fun `a line printed twice with its second print set off is read once`() = runTest {
        val rows = listOf(Placed(50, 700, "The old mill"), Placed(57, 700, "The old mill"), Placed(50, 688, "Do"), Placed(57, 688, "Do"), Placed(150, 688, "Sol"), Placed(157, 688, "Sol"), Placed(50, 676, "La la la la"))

        assertEquals(listOf("The old mill", "Do Sol", "La la la la"), lines(rows).map { it.replace(Regex(" +"), " ") })
    }

    @Test
    fun `a letter and the mark over it printed twice are read once`() = runTest {
        val shown = listOf(0.0, 0.3).joinToString(" ") { x ->
            listOf("e" to x, "'" to x + 0.1).joinToString(" ") { (text, at) -> "BT /F1 12 Tf 1 0 0 1 ${50 + at} 700 Tm ($text) Tj ET" }
        }

        val text = PdfTextExtractor.extract(PdfTestWriter.song(shown)).pages.single().lines.single().spans.joinToString("") { it.text }
        assertEquals("e'", text.filterNot(Char::isWhitespace))
    }

    @Test
    fun `a title over both columns is read before them`() = runTest {
        val title = Placed(50, 740, "T".repeat(55))
        val left = (1..6).map { Placed(50, 700 - it * 12, "Left $it") }
        val right = (1..6).map { Placed(320, 700 - it * 12, "Right $it") }

        assertEquals(listOf(title.text) + left.map { it.text } + right.map { it.text }, lines(listOf(title) + left + right))
    }

    @Test
    fun `a header line over the gutter does not move the gutter into a column’s long chord row`() = runTest {
        val header = listOf(Placed(50, 760, "Song"), Placed(280, 740, "Key: C"))
        val chords = listOf(50 to "C", 110 to "G", 170 to "C/B", 230 to "Am", 270 to "G").map { (x, chord) -> Placed(x, 640, chord) }
        val left = (1..8).filter { it != 5 }.map { Placed(50, 700 - it * 12, "Left lyric line number $it of the song") }
        val right = (1..8).map { Placed(320, 700 - it * 12, "Right column line $it") }

        assertEquals(
            listOf("Song", "Key: C") + left.take(4).map { it.text } + "C G C/B Am G" + left.drop(4).map { it.text } + right.map { it.text },
            lines(header + chords + left + right).map { it.replace(Regex(" +"), " ") },
        )
    }

    @Test
    fun `a title and credit centred over the gutter but clear of the left column are read before both columns`() = runTest {
        val header = listOf(Placed(300, 760, "Title of the song"), Placed(320, 745, "By Someone"))
        val left = (1..6).map { Placed(50, 700 - it * 12, "Left lyric $it") }
        val right = (1..6).map { Placed(420, 700 - it * 12, "Right lyric $it") }

        assertEquals((header + left + right).map { it.text }, lines(header + left + right))
    }

    @Test
    fun `chord rows with wide gaps over lyrics spanning the page are one column`() = runTest {
        val rows = (0 until 3).flatMap { verse ->
            val y = 700 - verse * 24
            listOf(Placed(50, y, "Am"), Placed(330, y, "G"), Placed(50, y - 12, "l".repeat(58)))
        }

        assertEquals(List(3) { listOf("Am G", "l".repeat(58)) }.flatten(), lines(rows).map { it.replace(Regex(" +"), " ") })
    }

    @Test
    fun `a chord row with a wide gap is one line when only the lines crossing that gap have text right of it`() = runTest {
        val placed = listOf(
            Placed(40, 740, "Song"),
            Placed(40, 724, "Key: F#m"),
            Placed(40, 708, "Capo: 2, chords as they"),
            Placed(40, 694, "sound"),
            Placed(40, 670, "Verse"),
            Placed(40, 654, "F#m Bm"),
            Placed(120, 654, "F#m E"),
            Placed(40, 640, "Hello world and more"),
            Placed(40, 624, "F#m"),
            Placed(40, 610, "here"),
            Placed(290, 40, "1 / 1"),
        )

        assertEquals(
            listOf("Song", "Key: F#m", "Capo: 2, chords as they", "sound", "Verse", "F#m Bm F#m E", "Hello world and more", "F#m", "here"),
            lines(placed).map { it.replace(Regex(" +"), " ") }.filter { it != "1 / 1" },
        )
    }

    @Test
    fun `a heading wider than the first column’s lyrics is read before a short second column that starts beside it`() = runTest {
        val heading = listOf(
            Placed(40, 740, "Everything At Once", size = 22),
            Placed(40, 720, "The Testers", size = 13),
            Placed(40, 704, "Key: Bb  Capo: 3  Tempo: 96  Time: 6/8", size = 13),
        )
        val left = (1..10).map { Placed(40, 680 - it * 24, "Lyric line $it", size = 13) }
        val right = listOf(745, 728, 700, 686, 672).zip(listOf("Solo", "Am F C G", "Outro", "C G C", "Fade out")) { y, text -> Placed(430, y, text, size = 13) }
        val pageNumber = Placed(300, 40, "1 / 1")

        assertEquals((heading + left + right).map { it.text }, lines(heading + left + right + pageNumber).filter { it != "1 / 1" })
    }

    @Test
    fun `a chord far left of a right-aligned page whose lines are each one span is not read as a column`() = runTest {
        val placed = listOf(
            Placed(500, 740, "Title line", isWhole = true),
            Placed(518, 722, "Key: Am"),
            Placed(530, 700, "Verse"),
            Placed(400, 684, "G"),
            Placed(548, 684, "Em"),
            Placed(396, 670, "A lyric that is long enough", isWhole = true),
            Placed(530, 654, "C"),
            Placed(554, 654, "G"),
            Placed(464, 640, "A shorter lyric line", isWhole = true),
            Placed(548, 624, "E7"),
            Placed(482, 610, "The last lyric", isWhole = true),
            Placed(290, 40, "1 / 1"),
        )

        assertEquals(listOf("Title line", "Key: Am", "Verse", "G Em", "A lyric that is long enough", "C G", "A shorter lyric line", "E7", "The last lyric"), lines(placed).map { it.replace(Regex(" +"), " ") }.filter { it != "1 / 1" })
    }

    @Test
    fun `a page number centred across the gutter does not join a lyric ending at the column’s edge to the line beside it`() = runTest {
        val left = (1..8).map { Placed(40, 700 - it * 24, if (it == 4) "L".repeat(35) else "l$it".padEnd(30, 'l')) }
        val right = (1..8).map { Placed(290, 700 - it * 24, "r$it".padEnd(30, 'r')) }
        val footer = Placed(254, 40, "Page 2 / 3", size = 6)

        assertEquals((left + right).map { it.text }, lines(left + right + footer).filter { it != "Page 2 / 3" })
    }

    @Test
    fun `a credit set at the first column’s right edge is not cut because the footer crosses the gutter`() = runTest {
        val left = (1..8).map { if (it == 3) Placed(244, 700 - it * 24, "Ann") else Placed(50, 700 - it * 24, "l$it".padEnd(32, 'l')) }
        val right = (1..8).map { Placed(290, 706 - it * 24, "r$it".padEnd(31, 'r')) }
        val footer = Placed(262, 40, "Ballad")

        assertEquals((left + right + footer).map { it.text }, lines(left + right + footer))
    }

    @Test
    fun `a title over a short second column does not hide that column`() = runTest {
        val title = Placed(40, 740, "T".repeat(43))
        val left = (1..25).map { Placed(40, 720 - it * 12, "l$it".padEnd(12, 'l')) }
        val right = (1..5).map { Placed(200, 720 - it * 12, "r$it".padEnd(17, 'r')) }

        assertEquals((listOf(title) + left + right).map { it.text }, lines(listOf(title) + left + right))
    }

    @Test
    fun `a page count above the bottom margin band is still left out`() = runTest {
        val placed = (1..6).map { Placed(50, 700 - it * 14, "Lyric line $it") } + Placed(290, 80, "1 / 1", size = 9)

        assertEquals((1..6).map { "Lyric line $it" }, lines(placed))
    }

    @Test
    fun `a time signature as the lowest line above the bottom margin band stays`() = runTest {
        val placed = (1..6).map { Placed(50, 700 - it * 14, "Lyric line $it") } + Placed(290, 80, "3/4")

        assertEquals((1..6).map { "Lyric line $it" } + "3/4", lines(placed))
    }

    @Test
    fun `chord diagrams over the song are left out while a chord row in small type stays`() = runTest {
        val names = listOf("C", "Am", "F", "G7").mapIndexed { index, name -> Placed(60 + index * 120, 740, name, size = 8) }
        val frets = listOf("x 3 2 0 1 0", "x 0 2 2 1 0", "1 3 3 2 1 1", "3 2 0 0 0 1").mapIndexed { index, frets ->
            Placed(50 + index * 120, 700, frets, size = 6)
        }
        val song = listOf(
            Placed(50, 660, "Verse", size = 11),
            Placed(50, 646, "C        Am", size = 9),
            Placed(50, 632, "Lyric line one", size = 12),
            Placed(50, 618, "F        G7", size = 9),
            Placed(50, 604, "Lyric line two", size = 12),
        )

        assertEquals(song.map { it.text.replace(Regex(" +"), " ") }, lines(names + frets + song).map { it.replace(Regex(" +"), " ").trim() })
    }

    @Test
    fun `a small chord-only outro over a page number is kept`() = runTest {
        assertContains(lines(outroOver(Placed(290, 60, "3", size = 8))).map { it.replace(Regex(" +"), " ").trim() }, "G C D G")
    }

    @Test
    fun `a small chord-only outro over a page number between dashes is kept`() = runTest {
        assertContains(lines(outroOver(Placed(280, 60, "- 3 -", size = 8))).map { it.replace(Regex(" +"), " ").trim() }, "G C D G")
    }

    @Test
    fun `a column that ends early is found under a header over its gutter`() = runTest {
        val header = Placed(50, 760, "Songs of the river and of the hills and of the sea and of all the nights between")
        val left = (1..12).map { Placed(50, 700 - it * 14, "Paper boat upon the river $it") }
        val right = (1..3).map { Placed(330, 700 - it * 14, "Down to the sea we go $it") }

        assertEquals((listOf(header) + left + right).map { it.text }, lines(listOf(header) + left + right).map { it.trim() })
    }

    @Test
    fun `a line filling its column up to the gutter is no line over it`() = runTest {
        val left = (1..10).map { Placed(50, 700 - it * 14, if (it == 4) "Lanterns in every window of the old town wall" else if (it == 6) "Paper boats are going down the river to the" else "Paper boat upon the river $it") }
        val right = (1..10).filter { it != 6 }.map { Placed(327, 700 - it * 14, "Down to the sea we go $it") }

        assertEquals((left + right).map { it.text }, lines(left + right).map { it.trim() })
    }

    @Test
    fun `chords printed right of the words in rows of their own stay beside them`() = runTest {
        val words = (0..8).map { Placed(50, 700 - it * 14, "Paper boat upon the river $it") }
        val chords = listOf(697, 679, 661).map { Placed(330, it, "C F G") }

        assertEquals((words + chords).sortedByDescending { it.y }.map { it.text }, lines(words + chords).map { it.trim() })
    }

    @Test
    fun `chord diagrams printed right of the words are named beside none of them`() = runTest {
        val words = (0..12).map { Placed(50, 700 - it * 14, "Paper boat upon $it") }
        val chords = (0..3).map { Placed(330, 700 - it * 56, "Edim   x12020") }

        assertEquals((words + chords).map { it.text }, lines(words + chords).map { it.trim() })
    }

    @Test
    fun `chords named with their fingerings are told from credits with their years`() {
        assertTrue(PdfGutter.areFingerings(listOf("Edim x12020", "Em   022000", "C x32010")))
        assertTrue(PdfGutter.areFingerings(listOf("G - 320003", "C (332010)", "Em = 022000", "022000 Em")))
        assertEquals(false, PdfGutter.areFingerings(listOf("J. Smith 1972", "The Band 1980", "Anna 2001")))
    }

    @Test
    fun `chords printed right of the words of each of two columns stay beside them`() = runTest {
        val words = (0..11).flatMap { listOf(Placed(40, 700 - it * 14, "Paper boat upon $it"), Placed(320, 700 - it * 14, "Lantern lit for $it")) }
        val left = (0..11 step 2).map { Placed(200, 694 - it * 14, "C F G") }
        val right = (1..11 step 2).map { Placed(480, 694 - it * 14, "D A E") }
        fun read(placed: List<Placed>) = placed.sortedByDescending { it.y }.map { it.text }

        assertEquals(read(words.filter { it.x == 40 } + left) + read(words.filter { it.x == 320 }), lines(words + left).map { it.trim() })
        assertEquals(read(words.filter { it.x == 40 } + left) + read(words.filter { it.x == 320 } + right), lines(words + left + right).map { it.trim() })
    }

    @Test
    fun `the counts and strokes of a strumming pattern beside a song are read in its rows`() {
        fun row(signs: String, y: Double) = signs.filter { it != ' ' }.mapIndexed { index, sign -> glyphs(sign.toString(), 300.0 + index * 18, y, isMonospace = false) }.flatten()
        val words = (0 until 16).flatMap { glyphs("Paper boat upon the river", 50.0, 100.0 + it * 12, isMonospace = false) }
        val patterns = (0 until 4).flatMap { row("1 & 2 & 3 & 4 &", 100.0 + it * 48) + row("D U D U D U D U", 112.0 + it * 48) }

        assertEquals(8, texts(PdfLineLayout.buildLines(words + patterns, height = 792.0) {}).count { it == "1 & 2 & 3 & 4 &" || it == "D U D U D U D U" })
    }

    @Test
    fun `the staves of a page of engraved music are read across the page`() {
        // A system of two halves with a bar line's gap between them, the notes read as the private characters of their font.
        val page = (0 until 12).flatMap { row ->
            val text = if (row % 2 == 0) "\uE050 \uE0A4 \uE0A4" else "sail a boat"
            glyphs(text, 50.0, 100.0 + row * 14, isMonospace = false) + glyphs(text, 300.0, 100.0 + row * 14, isMonospace = false)
        }

        assertEquals(12, texts(PdfLineLayout.buildLines(page, height = 792.0) {}).size)
    }

    @Test
    fun `the credits at the right margin of a page’s songs are no column`() = runTest {
        val words = (0..6).map { Placed(50, 700 - it * 14, "Paper boat $it") } + (0..6).map { Placed(50, 560 - it * 14, "Down to the sea $it") }
        val credits = listOf(Placed(400, 693, "A Songwriter"), Placed(400, 553, "Another One"))

        assertEquals((words + credits).sortedByDescending { it.y }.map { it.text }, lines(words + credits).map { it.trim() })
    }

    @Test
    fun `a small chord row over a small count row is kept`() = runTest {
        val placed = listOf(
            Placed(50, 660, "G   C   D   G", size = 9),
            Placed(50, 648, "1 & 2 & 3 & 4 &", size = 9),
            Placed(50, 632, "Lyric line one", size = 12),
            Placed(50, 618, "Lyric line two", size = 12),
        )

        assertContains(lines(placed).map { it.replace(Regex(" +"), " ").trim() }, "G C D G")
    }

    /** A song in 12 pt ending in a 9 pt chord-only row, with [footer] in 8 pt far below it. */
    private fun outroOver(footer: Placed) = listOf(
        Placed(50, 700, "Lyric line one", size = 12),
        Placed(50, 686, "Lyric line two", size = 12),
        Placed(50, 672, "Lyric line three", size = 12),
        Placed(50, 652, "G   C   D   G", size = 9),
        footer,
    )

    /**
     * A string shown in Courier, 0.6 of its [size] a glyph, with its baseline starting at [x], [y]; one [isWhole] is
     * carried by an `ActualText`, which makes it one span, as Campfire's export writes a right-to-left run.
     */
    private data class Placed(val x: Int, val y: Int, val text: String, val size: Int = 10, val isWhole: Boolean = false)

    private fun content(placed: List<Placed>) = placed.joinToString(" ") {
        val shown = "BT /F1 ${it.size} Tf 1 0 0 1 ${it.x} ${it.y} Tm (${it.text}) Tj ET"
        if (it.isWhole) "/Span << /ActualText (${it.text}) >> BDC $shown EMC" else shown
    }

    private suspend fun lines(placed: List<Placed>): List<String> = PdfTextExtractor.extract(PdfTestWriter.song(content(placed))).pages.single().lines
        .map { line -> line.spans.joinToString("") { it.text } }
        .filter { it.isNotEmpty() }
}
