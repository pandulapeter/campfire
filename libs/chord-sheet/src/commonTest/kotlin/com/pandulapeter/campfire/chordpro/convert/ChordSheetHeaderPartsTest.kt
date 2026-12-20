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
}
