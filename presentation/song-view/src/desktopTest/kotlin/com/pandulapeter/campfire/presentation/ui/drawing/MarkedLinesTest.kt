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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which of a page's lines a stroke hangs from, and what the eraser finds under it. */
internal class MarkedLinesTest {

    init {
        registerComposeUiRuntime()
    }

    private val density = Density(1f)
    private val measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), density, LayoutDirection.Ltr)
    private val surface = PlacedAt(Offset.Zero, IntSize(400, 300))

    private fun lineAt(offset: Offset, words: String = "There is a house in New Orleans", isAttached: Boolean = true): MarkedLine {
        val layout = measurer.measure(words, TextStyle(fontSize = 20.sp), density = density)
        return MarkedLine(density = density, places = WordPlaces(), layout = { layout }).also { it.coordinates = PlacedAt(offset, layout.size, isAttached) }
    }

    private fun MarkedLines.drawn(points: List<Offset>) = markOf(points, LyricMark.Tool.PEN, LyricMark.Color.RED, surface)

    @Test
    fun `a stroke hangs from the line its middle is nearest`() {
        val lines = MarkedLines().apply {
            add(3, lineAt(Offset(10f, 20f)))
            add(5, lineAt(Offset(10f, 120f)))
        }
        assertEquals(3, lines.drawn(listOf(Offset(20f, 25f), Offset(60f, 40f)))?.first)
        assertEquals(5, lines.drawn(listOf(Offset(20f, 25f), Offset(20f, 220f)))?.first)
        assertEquals(5, lines.drawn(listOf(Offset(390f, 290f)))?.first)
    }

    @Test
    fun `a stroke never hangs from a line of the page beside or one gone from the screen`() {
        val lines = MarkedLines().apply {
            add(3, lineAt(Offset(10f, 20f)))
            add(5, lineAt(Offset(410f, 200f)))
            add(7, lineAt(Offset(10f, 200f), isAttached = false))
        }
        assertEquals(3, lines.drawn(listOf(Offset(380f, 210f), Offset(398f, 220f)))?.first)
        assertNull(MarkedLines().apply { add(5, lineAt(Offset(410f, 200f))) }.drawn(listOf(Offset(380f, 210f))))
        assertNull(MarkedLines().drawn(listOf(Offset(380f, 210f))))
    }

    @Test
    fun `the eraser finds a stroke where it is drawn and on every line showing it`() {
        val lines = MarkedLines().apply {
            add(3, lineAt(Offset(10f, 20f)))
            add(3, lineAt(Offset(10f, 220f)))
            add(5, lineAt(Offset(10f, 120f)))
        }
        val (line, mark) = checkNotNull(lines.drawn(listOf(Offset(20f, 30f), Offset(100f, 32f), Offset(50f, 45f))))
        fun touchedAt(x: Float, y: Float) = lines.marksAt(Offset(x, y), surface) { if (it == line) listOf(mark) else emptyList() }
        assertEquals(mapOf(3 to listOf(mark)), touchedAt(60f, 31f).mapValues { it.value.distinct() })
        assertEquals(mapOf(3 to listOf(mark)), touchedAt(60f, 231f).mapValues { it.value.distinct() })
        assertEquals(emptyMap(), touchedAt(60f, 131f))
        assertEquals(emptyMap(), touchedAt(200f, 31f))
    }

    /** What is laid out at [offset] of the screen with no scale between them. */
    private class PlacedAt(private val offset: Offset, override val size: IntSize, override val isAttached: Boolean = true) : LayoutCoordinates {
        override val providedAlignmentLines = emptySet<AlignmentLine>()
        override val parentLayoutCoordinates = null
        override val parentCoordinates = null
        override fun windowToLocal(relativeToWindow: Offset) = relativeToWindow - offset
        override fun localToWindow(relativeToLocal: Offset) = relativeToLocal + offset
        override fun localToRoot(relativeToLocal: Offset) = relativeToLocal + offset
        override fun localPositionOf(sourceCoordinates: LayoutCoordinates, relativeToSource: Offset) = sourceCoordinates.localToRoot(relativeToSource) - offset
        override fun localBoundingBoxOf(sourceCoordinates: LayoutCoordinates, clipBounds: Boolean) = Rect(localPositionOf(sourceCoordinates, Offset.Zero), sourceCoordinates.size.toSize())
        override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
    }
}
