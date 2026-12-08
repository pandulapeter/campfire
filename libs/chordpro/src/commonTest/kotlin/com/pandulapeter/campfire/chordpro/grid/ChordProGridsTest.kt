/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.GridToken
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordProGridsTest {

    private fun grids(vararg lines: String) = ChordProGrids.gridsOf(ChordProParser.parse(lines.joinToString("\n")))

    private fun PlayableGrid.heard() = bars.map { bar -> bar.chords.joinToString(" ") { it.name ?: "-" } }

    @Test
    fun `two grid environments are two grids`() {
        val grids = grids("{start_of_grid: Intro}", "| A | B |", "{end_of_grid}", "{start_of_grid: Outro}", "| C |", "{end_of_grid}")
        assertEquals(listOf(0 to "Intro", 1 to "Outro"), grids.map { it.environment to it.label })
        assertEquals(listOf(listOf("A", "B"), listOf("C")), grids.map { it.heard() })
    }

    @Test
    fun `a grid where nothing sounds is offered as silent bars`() {
        val grids = grids("{start_of_grid}", "| . . | % |", "{end_of_grid}", "{start_of_grid}", "| C |", "{end_of_grid}")
        assertEquals(listOf(0, 1), grids.map { it.environment })
        assertTrue(grids.first().bars.all { bar -> bar.chords.all { it.name == null } })
        assertTrue(grids("[C]Words only").isEmpty())
        assertTrue(grids("{start_of_grid}", "|S d u d u |", "{end_of_grid}").isEmpty())
    }

    @Test
    fun `a repeat across a blank line inside one environment plays as one repeat`() {
        val grid = grids("{start_of_grid}", "|: A |", "", "| B :|", "| C |", "{end_of_grid}").single()
        assertEquals(listOf("A", "B", "A", "B", "C"), grid.heard())
        assertEquals(listOf(0, 1, 0, 1, 2), grid.bars.map { it.line })
    }

    @Test
    fun `a repeat across directives that cut the section plays as one repeat`() {
        val grid = grids("{start_of_grid}", "|: A |", "{c: louder}", "{transpose: 2}", "| B :|", "{time: 3/4}", "| C |", "{end_of_grid}").single()
        assertEquals(listOf("A", "B", "A", "B", "C"), grid.heard())
    }

    @Test
    fun `a bar’s identity is the line it is drawn on whatever section that line is in`() {
        val song = ChordProParser.parse(listOf("{start_of_grid}", "| A |", "", "| B | C |", "{end_of_grid}").joinToString("\n"))
        val drawn = song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Grid>()
        val bar = ChordProGrids.gridsOf(song).single().bars.last()
        val line = drawn.single { it.environment == 0 && it.line == bar.line }
        assertEquals("C", ChordProGridBars.linesOf(listOf(line.tokens)).single().bars[bar.bar].cells.single().let { (it as GridToken.Chord).name })
    }

    @Test
    fun `the tempo and time at a grid’s first line hold for all of it`() {
        val grids = grids(
            "{tempo: 90}", "{time: 4/4}", "[C]Words",
            "{start_of_grid}", "| A |", "{time: 3/4}", "{tempo: 120}", "| B |", "{end_of_grid}",
            "{start_of_grid}", "| C |", "{end_of_grid}",
        )
        assertEquals(listOf("90" to "4/4", "120" to "3/4"), grids.map { it.tempo to it.time })
        assertEquals(listOf("A", "B"), grids.first().heard())
    }

    @Test
    fun `a recalled chorus adds no grid`() {
        val grids = grids("{start_of_chorus}", "{start_of_grid}", "| A |", "{end_of_grid}", "{end_of_chorus}", "{chorus}")
        assertEquals(listOf(listOf("A")), grids.map { it.heard() })
    }

    @Test
    fun `chord names are the given song’s so the transposed song gives the drawn names`() {
        val song = ChordProParser.parse("{start_of_grid}\n| A |\n{transpose: 2}\n| C |\n{end_of_grid}")
        assertEquals(listOf("A", "C"), ChordProGrids.gridsOf(song).single().heard())
        assertEquals(listOf("A", "D"), ChordProGrids.gridsOf(ChordProTransposer.transpose(song, 0)).single().heard())
    }
}
