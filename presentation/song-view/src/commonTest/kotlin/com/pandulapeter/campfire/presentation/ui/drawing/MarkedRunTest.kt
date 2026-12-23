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
import androidx.compose.ui.unit.IntSize
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.DrawnRun
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.songLayout.foldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.groupIntoRuns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where the strokes of a tab, a grid, or notation are on the slots it is drawn as. */
class MarkedRunTest {

    private fun placesOf(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines.groupIntoRuns() }
        .mapNotNull { run -> run.first().foldableKind()?.let { RunPiece.Place(run, it, tune = null) } }

    /** Every line a row [ROW] tall, or as many as it takes narrower than that. */
    private fun rowsOf(place: RunPiece.Place, width: Int) = (if (width < WIDE) 2 else 1).let { rows ->
        RunRows(heights = List(place.run.size * rows) { ROW }, lines = List(place.run.size * rows) { it / rows })
    }

    /** The slots of the [index]-th run of [text], one under the other from [top]. */
    private fun slotsOf(text: String, index: Int = 0, piece: Int = 0, slots: Int, width: Int = WIDE, top: Float = 0f, isAtEnd: Boolean = false): List<MarkedRun> {
        val places = placesOf(text)
        val geometry = RunGeometry(pieces = places.runPieces()[index], fontSize = 10f, slotCount = slots, whole = places[index], rowsOf = ::rowsOf)
        return List(slots) { slot -> MarkedRun(geometry, piece, slot, isAtEnd).also { it.coordinates = PlacedAt(Offset(0f, top + slot * ROW), IntSize(width, ROW.toInt())) } }
    }

    private fun MarkedRun.drawn(points: List<Offset>) = markOf(points, LyricMark.Tool.PEN, LyricMark.Color.RED)

    private fun MarkedRun.drawn(point: Offset) = drawn(listOf(point))

    private val tab = "{sot}\ne|-0-|\nB|-1-|\nG|-2-|\n{eot}"

    @Test
    fun `a stroke is drawn on one slot alone and where it was drawn`() {
        val slots = slotsOf(tab, slots = 3)
        slots.forEachIndexed { slot, place ->
            val points = listOf(Offset(12f, 3f), Offset(40f, 9f))
            val mark = assertNotNull(place.drawn(points))
            assertNull(mark.position)
            assertEquals(slot, slots.indexOfFirst { it.piecesOf(mark).isNotEmpty() })
            assertEquals(1, slots.sumOf { it.piecesOf(mark).size })
            assertEquals(points, place.piecesOf(mark).single().points)
        }
    }

    @Test
    fun `a stroke beside a run is its first slot’s above it and its last one’s below`() {
        val slots = slotsOf(tab, slots = 3)
        assertEquals(1, slots.first().piecesOf(assertNotNull(slots.first().drawn(Offset(5f, -300f)))).size)
        assertEquals(1, slots.last().piecesOf(assertNotNull(slots.last().drawn(Offset(5f, 400f)))).size)
        // Under the last row of its column, with the run going on in the next one.
        val middle = assertNotNull(slots[1].drawn(Offset(5f, 90f)))
        assertEquals(listOf(0, 1, 0), slots.map { it.piecesOf(middle).size })
    }

    @Test
    fun `a stroke stays on its row where the run is one slot and slots without rows own nothing`() {
        val one = slotsOf(tab, slots = 1).single()
        assertEquals(60f, one.bounds?.height)
        val slots = slotsOf(tab, slots = 5)
        assertEquals(listOf(true, true, true, false, false), slots.map { it.bounds != null })
        assertNull(slots.last().drawn(Offset.Zero))
    }

    @Test
    fun `a stroke on a tab cut by a blank line is told from one on its first part`() {
        val text = "{sot}\ne|-0-|\nB|-1-|\n\ne|-2-|\nB|-3-|\n{eot}"
        val first = slotsOf(text, index = 0, slots = 1).single()
        val second = slotsOf(text, index = 1, slots = 1).single()
        listOf(-5f, 10f, 45f).forEach { y ->
            val onFirst = assertNotNull(first.drawn(Offset(5f, y)))
            val onSecond = assertNotNull(second.drawn(Offset(5f, y)))
            assertEquals(1 to 0, first.piecesOf(onFirst).size to second.piecesOf(onFirst).size)
            assertEquals(0 to 1, first.piecesOf(onSecond).size to second.piecesOf(onSecond).size)
            assertEquals(Offset(5f, y), second.piecesOf(onSecond).single().points.single())
        }
    }

    @Test
    fun `two tabs drawn as one run hold their own strokes`() {
        val text = "$tab\n$tab"
        assertEquals(listOf(2), placesOf(text).runPieces().map { it.size })
        val second = slotsOf(text, piece = 1, slots = 6)
        val mark = assertNotNull(second[4].drawn(Offset(5f, 5f)))
        assertEquals(listOf(4), second.indices.filter { second[it].piecesOf(mark).isNotEmpty() })
        assertEquals(listOf(50, 250), mark.path)
        assertEquals(listOf(false, false, false, true, true, true), second.map { it.bounds != null })
    }

    @Test
    fun `a stroke of a right to left song is measured from the end of the line`() {
        val wide = slotsOf(tab, slots = 1, width = WIDE, isAtEnd = true).single()
        val wider = slotsOf(tab, slots = 1, width = WIDE + 50, isAtEnd = true).single()
        assertEquals(Offset(WIDE + 40f, 5f), wider.piecesOf(assertNotNull(wide.drawn(Offset(WIDE - 10f, 5f)))).single().points.single())
    }

    @Test
    fun `a part whose start is in another section owns nothing and a hidden grid neither`() {
        val pieces = placesOf("{sos}\n{sot}\ne|-0-|\n{c: Again}\ne|-1-|\n{eot}\n{eos}")
        assertEquals(listOf(DrawnRun(DrawnRun.Kind.TAB, 0)), pieces.take(1).runPieces().flatten().map { it.run })
        assertTrue(pieces.drop(1).isNotEmpty() && pieces.drop(1).runPieces().flatten().isEmpty())
        assertTrue(placesOf("{sog}\n{x_campfire_hidden}\n| C |\n{eog}").runPieces().flatten().isEmpty())
    }

    private companion object {
        const val ROW = 20f
        const val WIDE = 200
    }
}
