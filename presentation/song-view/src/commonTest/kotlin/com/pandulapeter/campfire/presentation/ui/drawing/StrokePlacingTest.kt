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
import com.pandulapeter.campfire.chordpro.model.LyricMark
import kotlin.test.Test
import kotlin.test.assertEquals

/** Strokes on lines whose characters are ten pixels wide, in a font of a hundred, so that a pixel is a hundredth. */
class StrokePlacingTest {

    private val along = LyricMark(LyricMark.Tool.HIGHLIGHTER, LyricMark.Color.YELLOW, position = 2, path = listOf(-3, -30, 104, -30), reach = LyricMark.Reach(position = 12, distance = 100))
    private val circle = along.copy(tool = LyricMark.Tool.PEN, reach = null)

    /** Rows of [length] characters from [left] on, or to it from the right. */
    private fun piecesOn(mark: LyricMark, length: Int, gap: Float = 10f, isRightToLeft: Boolean = false): List<StrokePiece> {
        val width = length * gap
        return mark.piecesOn(
            rows = List(5) { WordRow(left = 0f, right = width, baseline = 50f + 100f * it) },
            startOf = { position -> WordStart(row = position / length, x = (position % length * gap).let { if (isRightToLeft) width - it else it }) },
            fontSize = 100f,
            isRightToLeft = isRightToLeft,
        )
    }

    private fun List<StrokePiece>.described() = map { Triple(it.row, it.points, it.left..it.right) }

    private val everywhere = Float.NEGATIVE_INFINITY..Float.POSITIVE_INFINITY

    @Test
    fun `a stroke on words standing as they did is as it was drawn`() {
        val drawn = listOf(Triple(0, listOf(Offset(17f, 20f), Offset(124f, 20f)), everywhere))
        assertEquals(drawn, piecesOn(along, length = 40).described())
        assertEquals(drawn, piecesOn(circle, length = 40).described())
    }

    @Test
    fun `a stroke along words moved apart is stretched between them and one that is not keeps its shape`() {
        assertEquals(listOf(Triple(0, listOf(Offset(37f, 20f), Offset(244f, 20f)), everywhere)), piecesOn(along, length = 40, gap = 20f).described())
        assertEquals(listOf(Triple(0, listOf(Offset(37f, 20f), Offset(144f, 20f)), everywhere)), piecesOn(circle, length = 40, gap = 20f).described())
    }

    @Test
    fun `a stroke along words wrapped over three rows is a piece on each - its ends reaching past them`() {
        assertEquals(
            listOf(
                Triple(0, listOf(Offset(17f, 20f), Offset(124f, 20f)), Float.NEGATIVE_INFINITY..50f),
                Triple(1, listOf(Offset(-33f, 120f), Offset(74f, 120f)), 0f..50f),
                Triple(2, listOf(Offset(-83f, 220f), Offset(24f, 220f)), 0f..Float.POSITIVE_INFINITY),
            ),
            piecesOn(along, length = 5).described(),
        )
    }

    @Test
    fun `a stroke drawn from its end is placed as one drawn from its start`() {
        val backwards = along.copy(position = 12, path = listOf(4, -30, -103, -30), reach = LyricMark.Reach(position = 2, distance = -100))
        assertEquals(piecesOn(along, length = 5).map { it.row to it.points }, piecesOn(backwards, length = 5).map { it.row to it.points.reversed() })
        assertEquals(piecesOn(along, length = 40, gap = 20f).map { it.points }, piecesOn(backwards, length = 40, gap = 20f).map { it.points.reversed() })
    }

    @Test
    fun `a stroke along right-to-left words is wrapped from the right`() {
        val leftwards = along.copy(path = listOf(3, -30, -104, -30), reach = LyricMark.Reach(position = 12, distance = -100))
        assertEquals(listOf(Offset(383f, 20f), Offset(276f, 20f)), piecesOn(leftwards, length = 40, isRightToLeft = true).single().points)
        assertEquals(
            listOf(0f..Float.POSITIVE_INFINITY, 0f..60f, Float.NEGATIVE_INFINITY..60f),
            piecesOn(leftwards.copy(reach = LyricMark.Reach(position = 14, distance = -120)), length = 6, isRightToLeft = true).map { it.left..it.right },
        )
    }

    @Test
    fun `a stroke whose words no longer follow one another keeps its shape`() {
        assertEquals(1, piecesOn(along.copy(position = 12, reach = LyricMark.Reach(position = 2, distance = 100)), length = 5).size)
        assertEquals(1, piecesOn(along.copy(reach = LyricMark.Reach(position = 2, distance = 100)), length = 5).size)
    }
}
