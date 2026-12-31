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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import com.pandulapeter.campfire.presentation.ui.songLayout.ContinuationTextIndent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Strokes on lines as Compose lays them out. */
internal class MarkedLineTest {

    init {
        registerComposeUiRuntime()
    }

    private val density = Density(1f)
    private val measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), density, LayoutDirection.Ltr)

    /** As a line of lyrics is drawn, the rows it goes on in set in. */
    private fun styleOf(isRightToLeft: Boolean, size: Int = 20) =
        TextStyle(fontSize = size.sp, textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr, textIndent = ContinuationTextIndent)

    private fun lineOf(text: String, width: Int = 2_000, isRightToLeft: Boolean = false, size: Int = 20): MarkedLine {
        val style = styleOf(isRightToLeft, size)
        val layout = measurer.measure(text, style, constraints = Constraints(minWidth = width, maxWidth = width), density = density)
        return MarkedLine(density = density, places = WordPlaces(), layout = { layout })
    }

    private fun MarkedLine.drawn(points: List<Offset>) = assertNotNull(markOf(points, LyricMark.Tool.HIGHLIGHTER, LyricMark.Color.YELLOW))

    private fun assertNear(expected: List<Offset>, actual: List<Offset>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (a, b) -> assertTrue((a - b).getDistance() < 0.3f, "$a and $b") }
    }

    @Test
    fun `a stroke stands where it was drawn - along the words or not and in either direction`() {
        listOf("There is a house in New Orleans" to false, "יש בית בניו אורלינס Orleans 24 עכשיו" to true).forEach { (text, isRightToLeft) ->
            val line = lineOf(text, width = 400, isRightToLeft = isRightToLeft)
            val from = if (isRightToLeft) 250f else 30f
            listOf(
                listOf(Offset(from, 15f), Offset(from + 120f, 14f)),
                listOf(Offset(from + 120f, 15f), Offset(from, 14f)),
                listOf(Offset(from, 5f), Offset(from + 60f, 0f), Offset(from + 60f, 25f), Offset(from, 25f), Offset(from, 6f)),
                listOf(Offset(from, 15f)),
            ).forEach { points -> assertNear(points, line.piecesOf(line.drawn(points)).single().points) }
        }
    }

    @Test
    fun `a line highlighted from end to end is still so where it is wrapped - larger - and back`() {
        val text = "There is a house in New Orleans they call the Rising Sun"
        val line = lineOf(text)
        val end = assertNotNull(line.piecesOf(line.drawn(listOf(Offset(-4f, 12f), Offset(1_900f, 12f)))).single().points.last())
        assertEquals(1_900f, end.x, 0.5f)
        val mark = line.drawn(listOf(Offset(-4f, 12f), Offset(500f, 12f)))
        assertNotNull(mark.reach)
        val wrapped = lineOf(text, width = 200, size = 24)
        val pieces = wrapped.piecesOf(mark)
        assertTrue(pieces.size > 2)
        assertEquals(pieces.indices.toList(), pieces.map { it.row })
        pieces.zipWithNext().forEach { (piece, next) ->
            assertTrue(piece.points.last().x >= piece.right, "Row ${piece.row} is highlighted to its end.")
            assertTrue(next.points.first().x <= next.left, "Row ${next.row} is highlighted from its start.")
        }
    }

    @Test
    fun `a circle hangs from its word and is not along the words`() {
        val circle = lineOf("There is a house").drawn(listOf(Offset(10f, 0f), Offset(60f, 0f), Offset(60f, 25f), Offset(10f, 25f), Offset(10f, 1f)))
        assertNull(circle.reach)
    }

    @Test
    fun `a circle around several words stays around them where they wrap and one around a single word keeps its shape`() {
        val text = "There is a house in New Orleans"
        val line = lineOf(text)
        val style = TextStyle(fontSize = 20.sp)
        val layout = measurer.measure(text, style, density = density)
        fun around(words: String): List<Offset> {
            val left = layout.getBoundingBox(text.indexOf(words)).left - 4f
            val right = layout.getBoundingBox(text.indexOf(words) + words.lastIndex).right + 4f
            return listOf(Offset(left, 1f), Offset(right, 1f), Offset(right, 26f), Offset(left, 26f), Offset(left, 2f))
        }
        assertNull(line.drawn(around("house")).reach)
        val mark = line.drawn(around("house in New"))
        assertNear(around("house in New"), line.piecesOf(mark).single().points)
        val pieces = lineOf(text, width = 170).piecesOf(mark)
        assertEquals(listOf(0, 1), pieces.map { it.row })
        assertTrue(pieces.last().points.maxOf { it.x } < 120f)
        // A word written by hand over the lyrics is around none of theirs.
        assertNull(line.drawn(around("house in New").map { it.copy(y = it.y / 4 - 14f) } + Offset(100f, -30f)).reach)
    }

    @Test
    fun `a stroke on a chord’s name stays on it at any distance and among the words and is not drawn without the chords`() {
        val name = measurer.measure("Am", TextStyle(fontSize = 20.sp), density = density)
        fun above(lineHeight: Int, chords: ChordNames? = ChordNames.Above(listOf(6), listOf(name))): Pair<MarkedLine, Offset> {
            val alignment = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None)
            val layout = measurer.measure("There is a house", TextStyle(fontSize = 20.sp, lineHeight = lineHeight.sp, lineHeightStyle = alignment), density = density)
            val center = Offset(layout.getHorizontalPosition(6, true) + name.size.width / 2f, name.size.height / 2f)
            return MarkedLine(density, WordPlaces(), { layout }, chords = chords) to center
        }
        fun around(center: Offset, width: Float) = listOf(Offset(-width, -12f), Offset(width, -12f), Offset(width, 12f), Offset(-width, 12f), Offset(-width, -11f)).map { center + it }
        val (line, center) = above(lineHeight = 60)
        val mark = line.drawn(around(center, name.size.width / 2f + 8f))
        assertEquals(true to 6, mark.isOnChord to mark.position)
        val (taller, centerThere) = above(lineHeight = 90)
        assertNear(around(centerThere, name.size.width / 2f + 8f), taller.piecesOf(mark).single().points)
        assertEquals(emptyList(), above(lineHeight = 60, chords = null).first.piecesOf(mark))
        // Written by hand near the name, wider than it or beside it.
        assertEquals(false, line.drawn(around(center, name.size.width / 2f + 40f)).isOnChord)
        assertEquals(false, line.drawn(around(center + Offset(60f, 0f), 15f)).isOnChord)
        val inline = measurer.measure("There [Am]is a house", TextStyle(fontSize = 20.sp), density = density)
        val among = MarkedLine(density, WordPlaces(listOf(6), listOf(10)), { inline }, chords = ChordNames.Inline(listOf(6), listOf(6..9)))
        assertEquals(inline.getBoundingBox(6).left - 8f, among.piecesOf(mark).single().points.first().x, 0.5f)
    }

    @Test
    fun `strokes on a line laid out shorter than its chords’ places are drawn within the words there`() {
        // The editor's Visual pane lays the words out as the field has them, which may be letters ahead of the line composed.
        val layout = measurer.measure("There [A", TextStyle(fontSize = 20.sp), density = density)
        val line = MarkedLine(density, WordPlaces(listOf(6), listOf(10)), { layout }, chords = ChordNames.Inline(listOf(6), listOf(6..9)))
        val onChord = LyricMark(tool = LyricMark.Tool.PEN, color = LyricMark.Color.RED, position = 6, path = listOf(0, 0, 9, 0), isOnChord = true)
        listOf(onChord, onChord.copy(isOnChord = false), onChord.copy(isOnChord = false, position = 9, reach = LyricMark.Reach(15, 100))).forEach { mark ->
            assertTrue(line.piecesOf(mark).flatMap { it.points }.all { it.x in -1f..layout.size.width + 60f })
        }
        val brackets = layout.getBoundingBox(7).center
        assertFalse(line.drawn(listOf(brackets - Offset(8f, 0f), brackets + Offset(8f, 0f))).isOnChord)
    }

    @Test
    fun `a stroke on a chord among the words is its name’s alone only where it is on none of their letters`() {
        val text = "There [Am]is a house"
        val layout = measurer.measure(text, TextStyle(fontSize = 20.sp), density = density)
        val line = MarkedLine(density, WordPlaces(listOf(6), listOf(10)), { layout }, chords = ChordNames.Inline(listOf(6), listOf(6..9)))
        fun isOnChord(words: String, isCircle: Boolean): Boolean {
            val left = layout.getBoundingBox(text.indexOf(words)).left - 2f
            val right = layout.getBoundingBox(text.indexOf(words) + words.lastIndex).right + 2f
            val circle = listOf(Offset(left, 1f), Offset(right, 1f), Offset(right, 26f), Offset(left, 26f), Offset(left, 2f))
            return line.drawn(if (isCircle) circle else listOf(Offset(left, 14f), Offset(right, 14f))).isOnChord
        }
        listOf(true, false).forEach { isCircle ->
            assertEquals(listOf(true, false), listOf("[Am]", "[Am]is").map { isOnChord(it, isCircle) })
        }
    }

    @Test
    fun `a circle around several words read from the right stays around them to the end of the last`() {
        fun around(text: String, words: String): List<Offset> {
            val style = styleOf(isRightToLeft = true)
            val layout = measurer.measure(text, style, constraints = Constraints(minWidth = 2_000, maxWidth = 2_000), density = density)
            val right = layout.getBoundingBox(text.indexOf(words)).right + 4f
            val left = layout.getBoundingBox(text.indexOf(words) + words.lastIndex).left - 4f
            return listOf(Offset(left, 1f), Offset(right, 1f), Offset(right, 26f), Offset(left, 26f), Offset(left, 2f))
        }
        listOf("בית בניו אורלינס", "בית בניו א").forEach { words ->
            val text = "יש $words עכשיו"
            val line = lineOf(text, isRightToLeft = true)
            val mark = line.drawn(around(text, words))
            assertEquals(text.indexOf(words) to text.indexOf(words) + words.length, mark.position to mark.reach?.position)
            assertTrue(assertNotNull(mark.reach).distance < 0)
            assertNear(around(text, words), line.piecesOf(mark).single().points)
            listOf(200, 120, 60).forEach { width ->
                val style = styleOf(isRightToLeft = true)
                val layout = measurer.measure(text, style, constraints = Constraints(minWidth = width, maxWidth = width), density = density)
                val rows = layout.getLineForOffset(text.indexOf(words))..layout.getLineForOffset(text.indexOf(words) + words.lastIndex)
                assertEquals(rows.toList(), lineOf(text, width, isRightToLeft = true).piecesOf(mark).map { it.row }, "$words in $width")
            }
        }
    }

    @Test
    fun `a stroke ending at a wrapped row’s end does not reach into the next`() {
        val line = lineOf("There is a house in New Orleans they call", width = 200)
        val mark = line.drawn(listOf(Offset(2f, 12f), Offset(198f, 12f)))
        assertEquals(listOf(0), line.piecesOf(mark).map { it.row })
    }

    /** The words of [text] drawn [width] wide that the highlighter of [mark] is not over, each a quarter of a letter in from its edges. */
    private fun bareWordsOf(text: String, mark: LyricMark, width: Int, isRightToLeft: Boolean): List<String> {
        val style = styleOf(isRightToLeft)
        val layout = measurer.measure(text, style, constraints = Constraints(minWidth = width, maxWidth = width), density = density)
        val pieces = lineOf(text, width, isRightToLeft).piecesOf(mark)
        return Regex("\\S+").findAll(text).filterNot { word ->
            word.range.all { offset ->
                val x = layout.getBoundingBox(offset).center.x
                pieces.any { piece -> piece.row == layout.getLineForOffset(offset) && x in maxOf(piece.left, piece.points.minOf { it.x })..minOf(piece.right, piece.points.maxOf { it.x }) }
            }
        }.map { it.value }.toList()
    }

    @Test
    fun `words of both directions highlighted are still so where they are wrapped and nothing else is`() {
        val hebrew = "יש בית בניו אורלינס"
        listOf(
            "$hebrew Rising Sun of Orleans" to true,
            "Rising Sun of Orleans $hebrew" to true,
            "There is a house $hebrew" to false,
            "$hebrew $hebrew" to false,
            "יש בית Rising Sun of Orleans בניו אורלינס" to true,
        ).forEach { (text, isRightToLeft) ->
            val line = lineOf(text, width = 700, isRightToLeft = isRightToLeft)
            val bounds = lineBoundsOf(text, isRightToLeft)
            listOf(listOf(bounds.first, bounds.second), listOf(bounds.second, bounds.first)).forEach { (from, to) ->
                val mark = line.drawn(listOf(Offset(from, 12f), Offset(to, 12f)))
                assertEquals(emptyList(), bareWordsOf(text, mark, width = 700, isRightToLeft), text)
                assertEquals(emptyList(), bareWordsOf(text, mark, width = 200, isRightToLeft), text)
                assertEquals(emptyList(), bareWordsOf(text, mark, width = 120, isRightToLeft), text)
            }
        }
    }

    @Test
    fun `a phrase in the other direction highlighted alone is what is highlighted where it is wrapped`() {
        val text = "יש בית Rising Sun of Orleans בניו אורלינס"
        val style = styleOf(isRightToLeft = true)
        val layout = measurer.measure(text, style, constraints = Constraints(minWidth = 700, maxWidth = 700), density = density)
        val left = layout.getBoundingBox(text.indexOf('R')).left
        val right = layout.getBoundingBox(text.lastIndexOf("s ")).right
        listOf(left to right, right to left).forEach { (from, to) ->
            val mark = lineOf(text, width = 700, isRightToLeft = true).drawn(listOf(Offset(from, 12f), Offset(to, 12f)))
            assertEquals(text.indexOf('R') to text.lastIndexOf("s ") + 1, mark.position to mark.reach?.position)
            listOf(700, 200, 120).forEach { width -> assertEquals(listOf("יש", "בית", "בניו", "אורלינס"), bareWordsOf(text, mark, width, isRightToLeft = true)) }
        }
    }

    private fun lineBoundsOf(text: String, isRightToLeft: Boolean): Pair<Float, Float> {
        val style = styleOf(isRightToLeft)
        val layout = measurer.measure(text, style, constraints = Constraints(minWidth = 700, maxWidth = 700), density = density)
        return layout.getLineLeft(0) to layout.getLineRight(0)
    }
}
