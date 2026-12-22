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
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import kotlin.test.Test
import kotlin.test.assertEquals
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

    private fun lineOf(text: String, width: Int = 2_000, isRightToLeft: Boolean = false, size: Int = 20): MarkedLine {
        val style = TextStyle(fontSize = size.sp, textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr)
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
    fun `a stroke ending at a wrapped row’s end does not reach into the next`() {
        val line = lineOf("There is a house in New Orleans they call", width = 200)
        val mark = line.drawn(listOf(Offset(2f, 12f), Offset(198f, 12f)))
        assertEquals(listOf(0), line.piecesOf(mark).map { it.row })
    }
}
