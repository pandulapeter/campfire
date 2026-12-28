/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Strokes going down over several lines of lyrics, drawn on one layout of a section and shown on others. */
internal class SectionStrokesTest {

    init {
        registerComposeUiRuntime()
    }

    private val density = Density(1f)
    private val measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), density, LayoutDirection.Ltr)
    private val labels = DefaultSectionLabels("Verse", "Chorus", "Bridge", "Tab", "Grid", "ABC", "LilyPond", "SVG", "Intro", "Pre-chorus", "Solo", "Outro")
    private val surface = PlacedAt(Offset.Zero, IntSize(4_000, 4_000))

    private class Line(val item: Int, val marked: MarkedLine, val layout: TextLayoutResult, val lyrics: ChordProLine.Lyrics, val left: Float, val top: Float) {
        val firstBaseline = top + layout.firstBaseline
        val lastBaseline = top + layout.lastBaseline
    }

    /** The only section of [text], its lines under one another in columns of [linesPerColumn] items; [drawing] where it is drawn on. */
    private inner class Page(
        text: String,
        val drawing: SongDrawing? = null,
        lineHeight: Int = 30,
        width: Int = 1_000,
        areChordsShown: Boolean = true,
        linesPerColumn: Int = Int.MAX_VALUE,
        isRightToLeft: Boolean = false,
    ) {
        val section = prepareSongLyrics(ChordProParser.parse(text), areChordsShown, labels).sections.filterIsInstance<RenderSection.Lines>().single()
        val strokes = SectionStrokes(section, drawing, blankLineHeight = lineHeight)
        val lines = buildList {
            var top = 0f
            section.sectionItems.forEachIndexed { item, sectionItem ->
                if (item % linesPerColumn == 0) top = 0f
                val lyrics = (sectionItem as? SectionItem.Line)?.line as? ChordProLine.Lyrics
                if (lyrics == null) {
                    top += lineHeight
                    return@forEachIndexed
                }
                val style = TextStyle(fontSize = 20.sp, lineHeight = lineHeight.sp, textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr)
                val layout = measurer.measure(lyrics.text, style, constraints = Constraints(minWidth = width, maxWidth = width), density = density)
                val marked = MarkedLine(density = density, places = WordPlaces(), layout = { layout }, place = DrawnLine(strokes, item))
                val left = item / linesPerColumn * 1_500f
                marked.coordinates = PlacedAt(Offset(left, top), layout.size)
                strokes.add(item, marked)
                strokes.writtenLineOf(item)?.let { drawing?.lines?.add(it, marked) }
                add(Line(item, marked, layout, lyrics, left, top))
                top += layout.size.height
            }
        }

        fun line(start: String) = lines.first { it.lyrics.text.startsWith(start) }

        /** Where the middle of the first letter of [word] is. */
        fun middleOf(word: String): Offset {
            val line = lines.first { word in it.lyrics.text }
            val offset = line.lyrics.text.indexOf(word) + word.length / 2
            return Offset(line.left + line.layout.getBoundingBox(offset).center.x, line.top + line.layout.getLineBaseline(line.layout.getLineForOffset(offset)) - 6f)
        }

        fun draw(points: List<Offset>, tool: LyricMark.Tool = LyricMark.Tool.PEN): LyricMark {
            val drawing = checkNotNull(drawing)
            assertTrue(drawing.add(tool) { drawing.lines.markOf(points, it, LyricMark.Color.RED, surface) })
            return drawing.lines.marksAt(points.first(), surface, drawing::marksOn).values.first().last()
        }

        /** What of the strokes is drawn on each line, by its item, in the page's coordinates. */
        fun drawn(): Map<Int, List<StrokePiece>> = lines.associate { line ->
            val marks = if (drawing == null) line.lyrics.marks else strokes.writtenLineOf(line.item)?.let(drawing::marksOn).orEmpty()
            val pieces = line.marked.passing.flatMap { it.pieces } + marks.flatMap(line.marked::piecesOf)
            line.item to pieces.map { piece ->
                StrokePiece(piece.row, piece.points.map { it + Offset(line.left, line.top) }, piece.left, piece.right, piece.top + line.top, piece.bottom + line.top)
            }
        }.filterValues { it.isNotEmpty() }

        fun heights() = drawn().values.flatten().first().points.let { points -> points.minOf { it.y } to points.maxOf { it.y } }
    }

    private fun drawnOn(text: String, width: Int = 1_000, areChordsShown: Boolean = true, linesPerColumn: Int = Int.MAX_VALUE, isRightToLeft: Boolean = false) =
        Page(text, SongDrawing(text, text), width = width, areChordsShown = areChordsShown, linesPerColumn = linesPerColumn, isRightToLeft = isRightToLeft)

    private fun box(from: Offset, to: Offset, margin: Float = 14f): List<Offset> {
        val left = minOf(from.x, to.x) - margin
        val right = maxOf(from.x, to.x) + margin
        val top = minOf(from.y, to.y) - margin
        val bottom = maxOf(from.y, to.y) + margin
        return listOf(Offset(left, top), Offset(right, top), Offset(right, bottom), Offset(left, bottom), Offset(left, top + 1f))
    }

    /** A bracket [x] from the left of the page, from the top of the words of the line starting with [first] to the bottom of [last]'s. */
    private fun Page.bracket(first: String, last: String, x: Float = 2f) =
        listOf(Offset(x, line(first).firstBaseline - 14f), Offset(x + 1f, line(last).lastBaseline + 4f))

    @Test
    fun `a bracket from a wrapped line’s last row down past shorter lines is kept`() {
        val text = "There is a house down in New Orleans they call the Rising Sun\nSomebody told me\nEverybody went\nNobody ever came\nTomorrow I go"
        // Over the middle of the row's short first word at some of these, and never of the last line's long one.
        for (reach in 10..50 step 4) {
            val page = drawnOn(text, width = 400)
            val top = page.line("There").also { assertTrue(it.layout.lineCount > 1) }.lastBaseline - 6f
            val bottom = page.line("Tomorrow").lastBaseline
            assertNotNull(page.draw(listOf(Offset(reach.toFloat(), top), Offset(2f, top), Offset(2f, bottom), Offset(reach.toFloat(), bottom))).fall, "Reaching $reach pixels.")
        }
    }

    private fun assertNear(expected: List<Offset>, actual: List<Offset>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (a, b) -> assertTrue((a - b).getDistance() < 0.5f, "$a and $b") }
    }

    private val verse = "{sov}\nOne two three four\nFive six seven eight\nNine ten eleven twelve\nLast line here\n{eov}"

    @Test
    fun `a stroke over several lines stands where it was drawn and each line draws only the part level with it`() {
        listOf(false, true).forEach { isRightToLeft ->
            val page = drawnOn(verse, isRightToLeft = isRightToLeft)
            val points = box(page.middleOf("two"), page.middleOf("eleven"))
            assertNotNull(page.draw(points).fall)
            val drawn = page.drawn()
            assertEquals(page.lines.take(3).map { it.item }.toSet(), drawn.keys)
            val pieces = drawn.values.map { it.single() }
            pieces.forEach { assertNear(points, it.points) }
            assertTrue(pieces.first().top.isInfinite() && pieces.last().bottom.isInfinite())
            pieces.zipWithNext().forEach { (piece, next) -> assertEquals(piece.bottom, next.top) }
        }
    }

    @Test
    fun `a stroke over several lines reaches from the first to the last at any line height and with a blank line between`() {
        listOf(verse, verse.replace("\nNine", "\n\nNine")).forEach { text ->
            val page = drawnOn(text)
            // Bent halfway between the two baselines, which is where it stays.
            val middle = Offset(-10f, (page.line("One").firstBaseline + page.line("Nine").lastBaseline) / 2)
            val points = page.bracket("One", "Nine").let { (from, to) -> listOf(from, middle, to) }
            assertNull(assertNotNull(page.draw(points).fall).position)
            val written = page.drawing!!.applyTo(text)
            listOf(24, 30, 55).forEach { lineHeight ->
                val shown = Page(written, lineHeight = lineHeight)
                val (top, bottom) = shown.heights()
                assertEquals(shown.line("One").firstBaseline - 14f, top, 0.5f)
                assertEquals(shown.line("Nine").lastBaseline + 4f, bottom, 0.5f)
                val bend = shown.drawn().values.first().single().points.minBy { it.x }
                assertEquals((shown.line("One").firstBaseline + shown.line("Nine").lastBaseline) / 2, bend.y, 0.5f)
            }
        }
    }

    @Test
    fun `a stroke around words stays on their rows and one beside the lines goes over all of theirs where they wrap`() {
        val page = drawnOn(verse)
        page.draw(box(page.middleOf("two"), page.middleOf("six")))
        val around = Page(page.drawing!!.applyTo(verse), width = 130)
        assertTrue(around.line("One").layout.lineCount > 1)
        around.heights().let { (top, bottom) ->
            assertEquals(around.middleOf("two").y - 14f, top, 0.5f)
            assertEquals(around.middleOf("six").y + 14f, bottom, 0.5f)
        }
        val beside = drawnOn(verse)
        beside.draw(beside.bracket("One", "Nine"))
        val shown = Page(beside.drawing!!.applyTo(verse), width = 130)
        shown.heights().let { (top, bottom) ->
            assertEquals(shown.line("One").firstBaseline - 14f, top, 0.5f)
            assertEquals(shown.line("Nine").lastBaseline + 4f, bottom, 0.5f)
        }
    }

    @Test
    fun `a stroke beside two lines and one on a single line are the line’s own as they always were`() {
        val page = drawnOn(verse)
        val beside = page.bracket("One", "Five", x = 600f)
        val single = listOf(Offset(2f, page.line("Five").firstBaseline - 6f), Offset(150f, page.line("Five").firstBaseline - 6f))
        listOf(beside, single, listOf(page.middleOf("ten"))).forEach { points ->
            val alone = page.lines.map { line -> line.marked.markOf(points.map { it - Offset(0f, line.top) }, LyricMark.Tool.PEN, LyricMark.Color.RED) }
            val mark = page.draw(points)
            assertTrue(mark in alone)
            assertNull(mark.fall)
        }
    }

    @Test
    fun `a highlighter through the words of two lines goes down over both`() {
        val page = drawnOn(verse)
        val points = listOf("One", "three").map { page.middleOf(it) + Offset(0f, 2f) } + listOf("Five", "seven").map { page.middleOf(it) - Offset(0f, 2f) }
        assertEquals(1, page.draw(points, LyricMark.Tool.HIGHLIGHTER).fall?.lines)
    }

    @Test
    fun `a stroke from a line of chords hangs from the first with words and counts the lines the lyrics alone leave out`() {
        val text = "{sov}\n[Am] [C]\nOne two\n[G] [D]\nThree four\nFive six\nSeven eight\n{eov}"
        val withChords = drawnOn(text)
        val chords = withChords.lines.first()
        assertEquals(3, withChords.draw(listOf(Offset(2f, chords.firstBaseline - 14f), Offset(3f, withChords.line("Five").lastBaseline + 4f))).fall?.lines)
        val written = withChords.drawing!!.applyTo(text)
        assertTrue(written.lines()[2].startsWith("{x_campfire_mark"))
        val lyricsAlone = drawnOn(text, areChordsShown = false)
        assertEquals(3, lyricsAlone.draw(lyricsAlone.bracket("One", "Five")).fall?.lines)
        val shown = Page(written, areChordsShown = false)
        assertEquals(shown.line("Five").lastBaseline + 4f, shown.heights().second, 0.5f)
        assertEquals(3, shown.drawn().size)
    }

    @Test
    fun `lines of chords past a change that cuts the section are left out of what a stroke counts in the lyrics alone too`() {
        val stroke = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" down=\"3\" drop=\"450\" path=\"0 0 0 450\"}"
        val shown = Page("{sov}\n$stroke\nOne\n{transpose: 2}\n[G] [D]\nTwo\nThree\nFour\n{eov}", areChordsShown = false)
        assertEquals(listOf("One", "Two", "Three"), shown.drawn().keys.map { item -> shown.lines.first { it.item == item }.lyrics.text })
    }

    @Test
    fun `a stroke beside whole lines under a part of one hangs from the first of them with words`() {
        val text = "{sov}\nOne two three four\n[Am] [C]\nFive\nSix\nSeven\n{eov}"
        val page = drawnOn(text, width = 130)
        assertEquals(2, page.line("One").layout.lineCount)
        assertEquals(2, page.draw(listOf(Offset(2f, page.line("One").lastBaseline - 8f), Offset(3f, page.line("Seven").lastBaseline + 4f))).fall?.lines)
        assertTrue(page.drawing!!.applyTo(text).lines()[3].startsWith("{x_campfire_mark"))
    }

    @Test
    fun `a stroke goes down no further than the lines follow one another`() {
        val text = "{sov}\nOne two\nThree four\nFive six\nSeven eight\n{eov}"
        val page = drawnOn(text)
        page.draw(page.bracket("One", "Seven"))
        val shown = Page(page.drawing!!.applyTo(text).replace("Five", "{c: Softly}\nFive"))
        assertEquals(shown.line("Three").lastBaseline + 4f, shown.heights().second, 0.5f)
        val alone = Page(page.drawing.applyTo(text).replace("Three", "{c: Softly}\nThree"))
        val piece = alone.drawn().values.single().single()
        assertTrue(piece.isWhole)
        assertEquals(page.line("Seven").lastBaseline - page.line("One").firstBaseline + 18f, piece.points.last().y - piece.points.first().y, 0.5f)
    }

    @Test
    fun `a stroke is not stretched over lines of two columns but one drawn in a single column is on both`() {
        val apart = drawnOn(verse, linesPerColumn = 2)
        assertNull(apart.draw(listOf(Offset(2f, 2f), Offset(3f, 150f))).fall)
        val page = drawnOn(verse)
        page.draw(page.bracket("One", "Last"))
        val shown = Page(page.drawing!!.applyTo(verse), linesPerColumn = 2)
        val drawn = shown.drawn()
        assertEquals(4, drawn.size)
        assertEquals(2f, drawn.values.first().single().points.first().x, 0.5f)
        assertEquals(1_502f, drawn.values.last().single().points.first().x, 0.5f)
        assertEquals(shown.line("Last").lastBaseline + 4f, drawn.values.last().single().points.last().y, 0.5f)
    }

    @Test
    fun `the eraser finds a stroke over several lines anywhere it is drawn and nowhere beside it`() {
        val text = verse.replace("\nNine", "\n\nNine")
        val page = drawnOn(text)
        val drawing = page.drawing!!
        listOf(page.bracket("One", "Nine"), box(page.middleOf("two"), page.middleOf("eleven"), margin = 40f)).forEach { points ->
            val mark = page.draw(points)
            points.zipWithNext().flatMap { (from, to) -> (0..20).map { from + (to - from) * (it / 20f) } }.forEach { point ->
                assertEquals(setOf(mark), drawing.lines.marksAt(point, surface, drawing::marksOn)[1]?.toSet(), "$point")
            }
            val (top, bottom) = points.minOf { it.y } to points.maxOf { it.y }
            listOf(Offset(points.first().x, top - 12f), Offset(points.first().x, bottom + 12f)).forEach { assertTrue(drawing.lines.marksAt(it, surface, drawing::marksOn).isEmpty()) }
            drawing.undo()
        }
    }

    @Test
    fun `the eraser takes a stroke over several lines out on any of them and undo brings it back on all`() {
        val page = drawnOn(verse)
        val mark = page.draw(page.bracket("One", "Last"))
        val drawing = page.drawing!!
        assertTrue(drawing.lines.marksAt(Offset(80f, page.line("Nine").firstBaseline), surface, drawing::marksOn).isEmpty())
        drawing.beginStroke(isPen = false, isErasing = true)
        drawing.eraseTo(Offset(2f, page.line("Nine").firstBaseline), surface)
        assertEquals(emptyMap(), page.drawn())
        drawing.undo()
        assertEquals(4, page.drawn().size)
        assertEquals(listOf(mark), drawing.marksOn(1))
    }

    @Test
    fun `a straight stroke over several lines is one straight line on all of them at any line height and width`() {
        val page = drawnOn(verse)
        val points = listOf(page.middleOf("two") - Offset(0f, 8f), page.middleOf("twelve") + Offset(0f, 8f))
        assertEquals(4, page.draw(points).path.size)
        page.drawn().values.forEach { assertNear(points, it.single().points) }
        listOf(24 to 1_000, 55 to 1_000, 30 to 130).forEach { (lineHeight, width) ->
            val pieces = Page(page.drawing!!.applyTo(verse), lineHeight = lineHeight, width = width).drawn().values.map { it.single() }
            assertEquals(3, pieces.size)
            pieces.forEach { piece ->
                assertEquals(2, piece.points.size)
                assertNear(pieces.first().points, piece.points)
            }
            pieces.zipWithNext().forEach { (piece, next) -> assertEquals(piece.bottom, next.top) }
        }
    }
}
