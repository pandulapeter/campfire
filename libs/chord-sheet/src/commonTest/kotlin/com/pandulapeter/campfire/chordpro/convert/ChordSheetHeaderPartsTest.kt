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

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordSheetHeaderPartsTest {

    /** [text] written in reading order over glyphs drawn from [right] leftwards, [width] each, a word space where [gaps] say. */
    private fun rightToLeft(text: String, right: Double, width: Double = 6.0, gaps: Map<Int, Double> = emptyMap()): ChordSheet.Span {
        var x = right
        val pieces = text.mapIndexed { index, character ->
            x -= gaps[index] ?: 0.0
            ChordSheet.Span(character.toString(), x - width, x, 10.0).also { x -= width }
        }
        return ChordSheet.Span(text, pieces.minOf { it.start }, pieces.maxOf { it.end }, 10.0, pieces = pieces)
    }

    private fun texts(line: ChordSheet.Line) = ChordSheetHeaderParts.split(listOf(line)).map { PlacedLine.text(it.line.spans) to it.isHeaderPart }

    @Test
    fun `a right-to-left header line drawn in two parts far apart is split into them in reading order`() {
        // "שיר יפה", then far to its left "פרסומת" (an advertisement) on the same baseline.
        val span = rightToLeft("שיר יפה פרסומת", right = 400.0, gaps = mapOf(8 to 200.0))
        assertEquals(
            listOf("שיר יפה" to false, "פרסומת" to true),
            texts(ChordSheet.Line(listOf(span))),
        )
    }

    @Test
    fun `a right-to-left header line of letters all drawn far apart takes time in proportion to them`() {
        assertTakesTimeInProportion(
            wholeSize = 200_000,
            inputOf = { size -> ChordSheet.Line(listOf(rightToLeft("\u05e9".repeat(size), right = size * 100.0, gaps = (1 until size).associateWith { 50.0 }))) },
        ) { line ->
            ChordSheetHeaderParts.split(listOf(line))
        }
    }

    @Test
    fun `a right-to-left header line with only word spaces stays one line`() {
        val text = "שיר יפה"
        assertEquals(listOf(text to false), texts(ChordSheet.Line(listOf(rightToLeft(text, right = 400.0)))))
    }

    /** A line of [parts], each from where it starts, in 10-point type. */
    private fun parts(vararg parts: Pair<String, Double>) = ChordSheet.Line(
        parts.flatMap { (text, x) -> text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), x + index * 6.0, x + (index + 1) * 6.0, 10.0) } },
    )

    @Test
    fun `a lyric with its chords printed at the right margin stays one line`() {
        assertEquals(1, ChordSheetHeaderParts.split(listOf(parts("Paper boat on the river" to 40.0, "a G" to 300.0))).size)
        val song = listOf(parts("Paper Boat" to 40.0), parts("Paper boat on the river" to 40.0, "d" to 300.0))
        assertEquals(2, ChordSheetHeaderParts.split(song).size)
    }

    @Test
    fun `a chord row with a word that is no chord in it is not split at its gaps`() {
        assertEquals(1, ChordSheetHeaderParts.split(listOf(parts("Am" to 40.0, "C(G)" to 100.0, "D" to 200.0, "twice" to 300.0, "G" to 400.0))).size)
    }

    @Test
    fun `a first chord row of small Latin names is not split at its gaps`() {
        assertEquals(1, ChordSheetHeaderParts.split(listOf(parts("la" to 40.0, "mi-" to 100.0))).size)
        assertEquals(1, ChordSheetHeaderParts.split(listOf(parts("la\u2010" to 40.0, "mi\u2010" to 100.0))).size)
        assertEquals(1, ChordSheetHeaderParts.split(listOf(parts("Paper boat on the river" to 40.0, "la mi" to 300.0))).size)
        assertEquals(1, ChordSheetHeaderParts.split(listOf(parts("rem" to 40.0, "lam" to 100.0, "Sol" to 200.0, "Fa" to 300.0))).size)
    }

    @Test
    fun `a title of notes keeps the artist beside it a part of its own`() {
        assertEquals(listOf("Do Re Mi" to false, "Paper Boats" to true), texts(parts("Do Re Mi" to 40.0, "Paper Boats" to 300.0)))
    }

    @Test
    fun `a key printed beside the title is a part of its own`() {
        assertEquals(listOf("Paper Boat" to false, "G" to true), texts(parts("Paper Boat" to 40.0, "G" to 300.0)))
    }
}
