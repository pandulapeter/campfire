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

import com.pandulapeter.campfire.chordpro.assertTakesTimeInProportion
import com.pandulapeter.campfire.chordpro.syntax.GridShapes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProGridRowBreaksTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private fun grid(vararg lines: String, start: String = "{start_of_grid}") = text("{title: Song}", start, *lines, "{end_of_grid}", "Words after")

    /** The grid written as [lines] broken by the standard, checked to play the same and to be kept as it is a second time. */
    private fun broken(vararg lines: String, start: String = "{start_of_grid}"): String {
        val before = grid(*lines, start = start)
        val after = ChordProGridRowBreaks.withStandardRows(before)
        assertEquals(heardGridsOf(before), heardGridsOf(after), "the grid plays otherwise")
        assertEquals(after, ChordProGridRowBreaks.withStandardRows(after), "a second pass changed the text")
        return after
    }

    private fun assertKept(vararg lines: String, start: String = "{start_of_grid}") =
        assertEquals(grid(*lines, start = start), broken(*lines, start = start))

    @Test
    fun `a grid already four bars to a line is kept byte for byte`() {
        assertKept("|  C .  G  |  D | Em |   C  |", "\t| G | D |")
        assertKept("|: C | D | E | F :|", "|: G | A :|")
    }

    @Test
    fun `lines are filled four bars each from the top and the last holds the rest`() {
        assertEquals(grid("| C | D | E | F |", "| G | A |"), broken("| C | D |", "| E | F | G |", "| A |"))
        assertEquals(grid("| C | D | E | F |", "| G | A | B | C |", "| D |"), broken("| C | D | E | F | G | A | B | C | D |"))
    }

    @Test
    fun `a line split at a bar line writes its closing half above and its opening half below`() {
        assertEquals(grid("|: C | D | E |1 F :|", "|2 G | A | B | C |"), broken("|: C | D | E |1 F :|2 G | A | B | C |"))
        assertEquals(grid("|: C | D | E | F :|", "|: G | A :|"), broken("|: C | D | E | F :|: G | A :|"))
        assertEquals(grid("| C | D | E | F |", "|: G | A :|"), broken("| C | D | E | F |: G | A :|"))
        assertEquals(grid("| C | D | E | F ||", "| G |"), broken("| C | D | E | F || G |"))
    }

    @Test
    fun `lines join where their bar lines make one`() {
        assertEquals(grid("|: C | D |1 E :|2 F |", "| G |"), broken("|: C | D |1 E :|", "|2 F | G |"))
        assertEquals(grid("|: C | D :|: E | F :|"), broken("|: C | D :|", "|: E | F :|"))
        assertEquals(grid("| C | D | E | F |"), broken("| C | D |", "| E | F |"))
        assertEquals(grid("| C :| D |"), broken("| C :|", "| D |"))
    }

    @Test
    fun `two bar lines that make no one stay a break`() {
        assertKept("| C | D ||", "|: E | F :|")
        assertKept("| C | D |.", "|2 E | F |")
    }

    @Test
    fun `a two bar repeat at the end of a line covers the first bar of the next however the lines break`() {
        assertEquals(grid("| C | D | E | %% |", "| | F |"), broken("| C | D | E |", "| %% | | F |"))
        assertEquals(grid("| C | D | %% | |", "| E | F | G |"), broken("| C | D | %% |", "| | E | F | G |"))
    }

    @Test
    fun `a line with a margin label text or a count after its bars is never joined or split`() {
        assertKept("| C | D |", "Coda | E | F |", "| G |")
        assertKept("| C | D | x2", "| E |")
        assertKept("| C | D | fine", "| E |")
        assertKept("| C | D | E | F | G | x2")
    }

    @Test
    fun `a chord line with a strum row under it and the strum row are never joined or split`() {
        assertKept("| C | D |", "|S d u | d u |", "| E |")
    }

    @Test
    fun `a line missing an outer bar line or continued over several is never joined or split`() {
        assertKept("C | D", "| E | F |")
        assertKept("| C | D |", "| E | \\", "F |")
        assertKept("| C |2> D |", "| E |")
    }

    @Test
    fun `lines among the rows stay where they stand and end the run`() {
        assertEquals(
            grid("| C | D | E |", "# a note", "| F | G | A | B |", "| C | D |", "", "| E |"),
            broken("| C | D | E |", "# a note", "| F |", "| G | A | B | C | D |", "", "| E |"),
        )
        assertKept("| C | D |", "{x_campfire_hidden}", "| E | F |")
    }

    @Test
    fun `a shape naming measures sets the bars of a line and one naming cells does not`() {
        assertEquals(8, GridShapes.measuresOf("8x4"))
        assertEquals(2, GridShapes.measuresOf("shape=\"1+2x4+1\" label=Verse"))
        assertNull(GridShapes.measuresOf("4"))
        assertNull(GridShapes.measuresOf("Verse"))
        val eight = "{start_of_grid: 8x4}"
        assertEquals(grid("| C | D | E | F | G | A | B | C |", start = eight), broken("| C | D | E | F |", "| G | A | B | C |", start = eight))
        val two = "{start_of_grid shape=\"2x4\"}"
        assertEquals(grid("| C | D |", "| E | F |", start = two), broken("| C | D | E | F |", start = two))
        assertKept("| C | D | E | F |", start = "{start_of_grid: 2}")
    }

    @Test
    fun `a shape naming more measures than a number holds puts every bar on one line`() {
        val huge = "{start_of_grid: 99999999999x4}"
        assertEquals(grid("| C | D | E | F |", start = huge), broken("| C | D |", "| E | F |", start = huge))
        assertKept("| C | D |", start = "{start_of_grid: 2147483647x4}")
    }

    @Test
    fun `a bar added or removed breaks the lines from its own to the end of its run and none above`() {
        val before = grid("| A | B |", "| C | D | E | F |", "| G |")
        val added = ChordProGridWriter.withBarAdded(before, environment = 0, line = 1, bar = 4, cells = listOf(listOf("X")))
        assertEquals(grid("| A | B |", "| C | D | E | F |", "| X | G |"), added)
        val removed = ChordProGridWriter.withBarRemoved(grid("| C | D | E | F |", "| G | A | B | C |", "", "| D |"), 0, line = 0, bar = 0)
        assertEquals(grid("| D | E | F | G |", "| A | B | C |", "", "| D |"), removed)
    }

    @Test
    fun `every grid of a long text is broken in time proportional to it`() {
        assertTakesTimeInProportion(
            wholeSize = 32_000,
            inputOf = { size ->
                val grids = (0 until size / 8).joinToString("\n") { "{start_of_grid}\n| C | D |\n| E | F | G |\n{end_of_grid}" }
                val long = List(size / 2) { "| C | D | E |" }.joinToString("\n", prefix = "{start_of_grid}\n", postfix = "\n{end_of_grid}\n")
                "$grids\n$long"
            },
        ) { text -> ChordProGridRowBreaks.withStandardRows(text) }
    }
}
