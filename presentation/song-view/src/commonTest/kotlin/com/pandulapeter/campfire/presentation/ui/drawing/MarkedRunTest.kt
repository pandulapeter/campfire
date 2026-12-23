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
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.DrawnRunPlaces
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.DrawnRun
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabWrapper
import com.pandulapeter.campfire.presentation.ui.notation.NotationNoteBox
import com.pandulapeter.campfire.presentation.ui.notation.NotationRunSystem
import com.pandulapeter.campfire.presentation.ui.notation.NotationStaff
import com.pandulapeter.campfire.presentation.ui.notation.NotationUpright
import com.pandulapeter.campfire.presentation.ui.notation.notationRunLayout
import com.pandulapeter.campfire.presentation.ui.songLayout.GridBarLayout
import com.pandulapeter.campfire.presentation.ui.songLayout.GridMetrics
import com.pandulapeter.campfire.presentation.ui.songLayout.foldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.gridBarLinesOf
import com.pandulapeter.campfire.presentation.ui.songLayout.gridRunLayout
import com.pandulapeter.campfire.presentation.ui.songLayout.groupIntoRuns
import com.pandulapeter.campfire.presentation.ui.songLayout.monospaceText
import com.pandulapeter.campfire.presentation.ui.songView.TabRunRow
import com.pandulapeter.campfire.presentation.ui.songView.tabRunLayout
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where the strokes of a tab, a grid, or notation are on the slots it is drawn as, at every width. */
class MarkedRunTest {

    private fun placesOf(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines.groupIntoRuns() }
        .mapNotNull { run -> run.first().foldableKind()?.let { RunPiece.Place(run, it, tune = null) } }

    /** The slots [layout] draws [pieces] as, [width] wide, as the strokes on the [piece]-th see them. */
    private fun slotsOf(pieces: List<RunPiece>, piece: Int, width: Int, layout: RunLayout): List<MarkedRun> {
        val slots = layout.tops.size - 1
        val geometry = RunGeometry(pieces = pieces, fontSize = FONT, slotCount = slots) { layout }
        return List(slots) { slot ->
            val size = IntSize(width, (layout.tops[slot + 1] - layout.tops[slot]).toInt())
            MarkedRun(geometry, piece, slot).also { it.coordinates = PlacedAt(Offset(0f, layout.tops[slot]), size) }
        }
    }

    /** The slots of the [index]-th run of [text], a tab in rows of [columns] characters [COLUMN] wide, its strings [ROW] apart. */
    private fun tabOf(text: String, index: Int = 0, piece: Int = 0, columns: Int = 100, left: Float = 0f): List<MarkedRun> {
        val places = placesOf(text)
        val pieces = places.runPieces()[index]
        val lines = places[index].run.map { it.monospaceText.orEmpty() }
        val rows = ChordProTabWrapper.wrapLines(lines, columns).map { row -> TabRunRow(row, row.map { ROW }, gap = ROW) }
        return slotsOf(pieces, piece, width = 1000, tabRunLayout(lines, pieces.map { it.lines }, rows, rows.map { it.heights.sum() + it.gap }, COLUMN, left))
    }

    private fun gridOf(text: String, width: Int): List<MarkedRun> {
        val place = placesOf(text).single()
        val pieces = listOf(place).runPieces().single()
        val grid = GridBarLayout(gridBarLinesOf(place.run.map { (it as ChordProLine.Grid).tokens }), GridMetrics(em = FONT, textHeight = FONT), { it.length * FONT }, { it.length * FONT })
        val lines = grid.lines.indices.map { grid.placeLine(it, width.toFloat()) }
        return slotsOf(pieces, piece = 0, width, gridRunLayout(lines, pieces.map { it.lines }, lines.map { it.height }, grid.metrics.boxHeight, left = 0f))
    }

    /** [tune] on two staves with [perSystem] of its notes to a system, every second of them on the lower one. */
    private fun notationOf(tune: String, perSystem: Int, shown: (Int) -> Boolean = { true }, scale: Float = 1f): List<MarkedRun> {
        val pieces = placesOf("{start_of_abc}\n$tune\n{end_of_abc}").runPieces().single()
        val systems = DrawnRunPlaces.tuneNotesOf(tune).withIndex().filter { shown(it.index) }.chunked(perSystem).map { notes ->
            NotationRunSystem(
                width = 400f,
                height = 100f,
                notes = notes.mapIndexed { index, (number, offset) ->
                    val top = if (number % 2 == 0) 20f else 70f
                    NotationNoteBox(offset, left = 50f + index * 40f, top = top, right = 60f + index * 40f, bottom = top + 10f)
                },
                staff = NotationStaff(barLines = listOf(NotationUpright(90f, 10f, 40f), NotationUpright(90f, 60f, 90f), NotationUpright(200f, 10f, 40f)), musicStart = 50f),
            )
        }
        return slotsOf(pieces, piece = 0, width = 400, notationRunLayout(tune, systems, scale, left = 0f))
    }

    private fun MarkedRun.drawn(first: Offset, last: Offset? = null) = markOf(listOfNotNull(first, last), LyricMark.Tool.PEN, LyricMark.Color.RED)

    private fun mark(position: Int, anchor: LyricMark.Anchor, to: Int? = null, span: Int = 0, path: List<Int> = listOf(0, 0)) =
        LyricMark(LyricMark.Tool.PEN, LyricMark.Color.RED, position, path, to?.let { LyricMark.Reach(it, span) }, anchor)

    /** Which slots draw [mark], each with where its first point is. */
    private fun List<MarkedRun>.pointsOf(mark: LyricMark) = flatMapIndexed { slot, run -> run.piecesOf(mark).map { slot to it.points.first() } }

    @Test
    fun `a stroke on a note of a tab is drawn on one slot alone and where it was drawn`() {
        val slots = tabOf(TAB, columns = 13)
        assertTrue(slots.size > 1)
        slots.forEachIndexed { slot, run ->
            val points = listOf(Offset(42f, 23f), Offset(44f, 29f))
            val mark = assertNotNull(run.drawn(points.first(), points.last()))
            assertEquals(LyricMark.Anchor.NOTE, mark.anchor)
            assertEquals(listOf(slot), slots.indices.filter { slots[it].piecesOf(mark).isNotEmpty() })
            run.piecesOf(mark).single().points.zip(points).forEach { (now, then) -> assertEquals(0f, (now - then).getDistance(), 0.1f) }
        }
    }

    @Test
    fun `a stroke on a note of a tab is on the same note in rows of any width and moved to the end of the line`() {
        val mark = mark(position = 3, LyricMark.Anchor.NOTE)
        // The middle of the fret 13 on the second string, the line’s characters 13 and 14.
        assertEquals(listOf(0 to Offset(140f, 30f)), tabOf(TAB).pointsOf(mark))
        assertEquals(listOf(0 to Offset(440f, 30f)), tabOf(TAB, left = 300f).pointsOf(mark))
        val wrapped = tabOf(TAB, columns = 13)
        val (slot, point) = wrapped.pointsOf(mark).single()
        assertEquals(1, slot)
        assertEquals(30f, point.y)
        assertEquals(mark.copy(path = listOf(0, 0)), wrapped[slot].drawn(point))
    }

    @Test
    fun `a stroke over several notes of a tab ends on them in whichever rows they are`() {
        val whole = tabOf(TAB).single()
        val mark = assertNotNull(whole.drawn(Offset(20f, 5f), Offset(250f, 5f)))
        assertEquals(0 to 5, mark.position to mark.reach?.position)
        val wrapped = tabOf(TAB, columns = 13)
        val pieces = wrapped.map { it.piecesOf(mark) }
        assertTrue(pieces.size > 1 && pieces.all { it.size == 1 })
        // The last piece ends as far past the last note as the stroke was drawn past it.
        val last = wrapped.pointsOf(mark(position = 5, LyricMark.Anchor.NOTE)).single().second
        val lastWhole = tabOf(TAB).pointsOf(mark(position = 5, LyricMark.Anchor.NOTE)).single().second
        assertEquals(250f - lastWhole.x, pieces.last().single().points.last().x - last.x, 0.1f)
    }

    @Test
    fun `a stroke on a tab cut by a blank line is told from one on its first part`() {
        val text = "{sot}\ne|-0-|\nB|-1-|\n\ne|-2-|\nB|-3-|\n{eot}"
        val first = tabOf(text, index = 0).single()
        val second = tabOf(text, index = 1).single()
        val onFirst = assertNotNull(first.drawn(Offset(5f, 5f)))
        val onSecond = assertNotNull(second.drawn(Offset(5f, 5f)))
        assertEquals(listOf(0, 1), listOf(onFirst.position, onSecond.position))
        assertEquals(listOf(1, 0, 0, 1), listOf(first.piecesOf(onFirst), second.piecesOf(onFirst), first.piecesOf(onSecond), second.piecesOf(onSecond)).map { it.size })
    }

    @Test
    fun `two tabs drawn as one run hold their own strokes and number their own notes`() {
        val tab = "{sot}\ne|-0-|\nB|-1-|\n{eot}"
        assertEquals(listOf(2), placesOf("$tab\n$tab").runPieces().map { it.size })
        val points = List(2) { piece -> tabOf("$tab\n$tab", piece = piece).pointsOf(mark(0, LyricMark.Anchor.NOTE)).single() }
        assertEquals(listOf(0 to Offset(35f, 10f), 0 to Offset(35f, 50f)), points)
    }

    @Test
    fun `a stroke over one staff of a tab of several is on its notes alone`() {
        val run = tabOf("{sot}\ne|-0-1-|\nB|-----|\ne|-2-3-|\nB|-----|\n{eot}").single()
        val onFirst = assertNotNull(run.drawn(Offset(30f, 5f), Offset(60f, 5f)))
        val onSecond = assertNotNull(run.drawn(Offset(30f, 52f), Offset(60f, 52f)))
        assertEquals(listOf(0 to 1, 2 to 3), listOf(onFirst, onSecond).map { it.position to it.reach?.position })
        assertEquals(listOf(5f, 52f), listOf(onFirst, onSecond).map { run.piecesOf(it).single().points.first().y })
        val across = mark(position = 0, LyricMark.Anchor.NOTE, to = 3, span = 200, path = listOf(0, 0, 200, 0))
        assertTrue(run.piecesOf(across).size == 2)
    }

    @Test
    fun `a stroke on a note past the end of a tab cut shorter is on its last note and one on a bar of a tab on none`() {
        val slots = tabOf(TAB)
        assertEquals(slots.pointsOf(mark(5, LyricMark.Anchor.NOTE)), slots.pointsOf(mark(500, LyricMark.Anchor.NOTE)))
        assertTrue(slots.pointsOf(mark(0, LyricMark.Anchor.BAR)).isEmpty())
        assertTrue(gridOf(GRID, width = 400).pointsOf(mark(0, LyricMark.Anchor.NOTE)).isEmpty())
    }

    @Test
    fun `a tab without a fret is drawn on by its lines`() {
        val run = tabOf("{sot}\ne|---|\nB|---|\n{eot}").single()
        val mark = assertNotNull(run.drawn(Offset(12f, 28f)))
        assertEquals(LyricMark.Anchor.LINE to 1, mark.anchor to mark.position)
        assertEquals(Offset(12f, 28f), run.piecesOf(mark).single().points.single())
    }

    @Test
    fun `a stroke on Hebrew text in a tab block stays on its first words where the line is cut`() {
        val text = "{sot}\nשלום עולם יפה מאוד\n{eot}"
        val mark = mark(0, LyricMark.Anchor.LINE, path = listOf(-200, 0))
        val (whole, cut) = listOf(100, 10).map { columns ->
            val lines = placesOf(text).single().run.map { it.monospaceText.orEmpty() }
            val rows = ChordProTabWrapper.wrapPreformatted(lines, columns, ChordNotation.STANDARD).map { row -> TabRunRow(row, row.map { ROW }, gap = ROW) }
            val layout = tabRunLayout(lines, listOf(lines.indices), rows, rows.map { it.heights.sum() + it.gap }, COLUMN, left = 0f)
            rows.first().lines.single().text.length to slotsOf(placesOf(text).runPieces().single(), 0, width = 1000, layout).pointsOf(mark).single().second.x
        }
        assertTrue(cut.first < whole.first)
        assertEquals(whole.first * COLUMN - whole.second, cut.first * COLUMN - cut.second)
    }

    @Test
    fun `frets written without a dash between them leave the notes after them where they are`() {
        val slots = tabOf("{sot}\ne|-10121314-5-|\nB|----------7-|\n{eot}")
        val count = DrawnRunPlaces.countIn(placesOf("{sot}\ne|-10121314-5-|\nB|----------7-|\n{eot}").single().run)
        assertEquals(Offset(125f, 10f), slots.pointsOf(mark(count - 1, LyricMark.Anchor.NOTE)).single().second)
    }

    @Test
    fun `a stroke on a bar of a grid is on it however many boxes stand in a row`() {
        val wide = gridOf(GRID, width = 1000).single()
        val narrow = gridOf(GRID, width = 60).single()
        val mark = mark(position = 2, LyricMark.Anchor.BAR)
        val (inRow, below) = listOf(wide, narrow).map { it.piecesOf(mark).single().points.single() }
        assertTrue(inRow.x > below.x && below.y > inRow.y)
        listOf(wide to inRow, narrow to below).forEach { (run, point) -> assertEquals(mark, run.drawn(point)) }
        val along = assertNotNull(wide.drawn(wide.piecesOf(mark(0, LyricMark.Anchor.BAR)).single().points.single(), inRow))
        assertEquals(0 to 2, along.position to along.reach?.position)
        assertEquals(2, narrow.piecesOf(along).size)
    }

    @Test
    fun `a stroke on a note of a tune is on it on its own staff however the tune is broken into systems`() {
        val long = notationOf(TUNE, perSystem = 8)
        val short = notationOf(TUNE, perSystem = 3, scale = 0.5f)
        (0..7).forEach { note ->
            val mark = mark(position = note, LyricMark.Anchor.NOTE)
            assertEquals(note / 3, short.pointsOf(mark).single().first)
            assertEquals(mark, long.single().drawn(long.pointsOf(mark).single().second))
        }
        // Over the upper staff's notes alone, and on its own staff on every system.
        val along = assertNotNull(long.single().drawn(Offset(50f, 25f), Offset(220f, 25f)))
        assertEquals(0 to 4, along.position to along.reach?.position)
        assertEquals(listOf(0, 1), short.pointsOf(along).map { it.first })
        assertTrue(short.flatMap { it.piecesOf(along) }.flatMap { it.points }.all { it.y < 30f })
    }

    @Test
    fun `a stroke on a part of a score that is not shown is not drawn and is not moved to another part`() {
        val upper = notationOf(TUNE, perSystem = 8, shown = { it % 2 == 0 })
        assertTrue(upper.pointsOf(mark(position = 3, LyricMark.Anchor.NOTE)).isEmpty())
        assertEquals(1, upper.pointsOf(mark(position = 4, LyricMark.Anchor.NOTE)).size)
        assertEquals(4, upper.single().drawn(upper.pointsOf(mark(position = 4, LyricMark.Anchor.NOTE)).single().second)?.position)
    }

    @Test
    fun `a slot holding nothing a stroke hangs from owns none`() {
        val pieces = placesOf(TAB).runPieces().single()
        val empty = slotsOf(pieces, piece = 0, width = 100, RunLayout(blockHeights = listOf(ROW), rows = emptyList(), pieces = listOf(PiecePlaces()))).single()
        assertNull(empty.bounds)
        assertNull(empty.drawn(Offset.Zero))
        assertTrue(empty.piecesOf(mark(0, LyricMark.Anchor.NOTE)).isEmpty())
    }

    @Test
    fun `a part whose start is in another section owns nothing and a hidden grid neither`() {
        val pieces = placesOf("{sos}\n{sot}\ne|-0-|\n{c: Again}\ne|-1-|\n{eot}\n{eos}")
        assertEquals(listOf(DrawnRun(DrawnRun.Kind.TAB, 0)), pieces.take(1).runPieces().flatten().map { it.run })
        assertTrue(pieces.drop(1).isNotEmpty() && pieces.drop(1).runPieces().flatten().isEmpty())
        assertTrue(placesOf("{sog}\n{x_campfire_hidden}\n| C |\n{eog}").runPieces().flatten().isEmpty())
    }

    @Test
    fun `a tab of thousands of bars is laid out in time in proportion to them`() = assertTakesTimeInProportion(
        wholeSize = 6400,
        inputOf = { size -> "-0-1-|".repeat(size).let { "{sot}\ne|$it\nB|$it\n{eot}" } },
    ) { tabOf(it, columns = 40).first().bounds }

    private companion object {
        const val ROW = 20f
        const val COLUMN = 10f
        const val FONT = 10f
        const val TAB = "{sot}\ne|-0---2---|---0----7-|\nB|---1-----|-13-----8-|\n{eot}"
        const val GRID = "{sog}\n| C | G | Am | F |\n{eog}"
        const val TUNE = "X:1\nK:C\nV:1\nCD^EF|GABc|"
    }
}
