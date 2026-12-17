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
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProGridWriterTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private fun grid(vararg lines: String) = text("{title: Song}", "{start_of_grid}", *lines, "{end_of_grid}", "Words after")

    private fun heard(text: String, environment: Int = 0) = ChordProGrids.gridsOf(ChordProParser.parse(text))
        .single { it.environment == environment }.bars.map { bar -> bar.chords.joinToString(" ") { "${it.name ?: "-"}:${it.cells}" } }

    private fun lane(text: String, environment: Int = 0) = ChordProGridWriter.barsOf(text, environment).map { it.cells }

    /** Writes [edit], checks that making it again changes nothing, and gives back what it wrote. */
    private fun twice(edit: (String) -> String, text: String): String {
        val once = edit(text)
        if (once != text) assertEquals(once, edit(once), "a second write changed the text")
        return once
    }

    private fun setBar(line: Int, bar: Int, vararg cells: List<String>, environment: Int = 0) = { text: String ->
        ChordProGridWriter.withBar(text, environment, line, bar, cells.toList())
    }

    @Test
    fun `the lane is the written bars of the chord lines with their cells`() {
        val text = grid("Intro |: C . G~D / | % :| x2", "|S d . d u | d d d d |", "| N.C. | %% | | Am |")
        assertEquals(
            listOf(listOf(listOf("C"), listOf(), listOf("G", "D"), listOf()), listOf(), listOf(listOf("N.C.")), listOf(), listOf(), listOf(listOf("Am"))),
            lane(text),
        )
        assertEquals(listOf(0 to 0, 0 to 1, 2 to 0, 2 to 1, 2 to 2, 2 to 3), ChordProGridWriter.barsOf(text, 0).map { it.line to it.bar })
        assertEquals(listOf(1, 2), ChordProGridWriter.barsOf(text, 0).map { it.written.repeatedBars }.filter { it > 0 })
    }

    @Test
    fun `every bar written back as read leaves the text byte for byte`() {
        val text = text(
            "{start_of_grid shape=\"1+4x2+1\"}",
            "A   |: C  .  G~D  /  |1 Am . . . :|2 F . . . |.  Coda",
            "{comment: louder}",
            "|S   d    .  d~u  d  |  d  d  u  d  |",
            "",
            "G | D | Em | C",
            "| %% | | % |",
            "{end_of_grid}",
        ).replace("\n", "\r\n")
        ChordProGridWriter.barsOf(text, 0).forEach { bar ->
            assertEquals(text, ChordProGridWriter.withBar(text, 0, bar.line, bar.bar, bar.cells))
        }
    }

    @Test
    fun `a changed chord is written in place of the old one and every other line is kept`() {
        val text = grid("| G . . . | C . . . |  x2", "{c: twice}", "| D . . . | G . . . |")
        val written = twice(setBar(0, 1, listOf("Am"), listOf(), listOf(), listOf()), text)
        assertEquals(grid("| G . . . | Am . . . |  x2", "{c: twice}", "| D . . . | G . . . |"), written)
        assertEquals(listOf("G:4.0", "Am:4.0", "G:4.0", "Am:4.0", "D:4.0", "G:4.0"), heard(written))
    }

    @Test
    fun `a bar split into cells and a cell into halves is read back as written`() {
        val text = grid("| G | C |")
        val split = twice(setBar(0, 0, listOf("G"), listOf(), listOf(), listOf("D")), text)
        assertEquals(grid("| G . . D | C |"), split)
        val halves = twice(setBar(0, 1, listOf("C", "G")), split)
        assertEquals(grid("| G . . D | C~G |"), halves)
        assertEquals(listOf(listOf(listOf("G"), listOf(), listOf(), listOf("D")), listOf(listOf("C", "G"))), lane(halves))
        assertEquals(listOf("G:3.0 D:1.0", "C:0.5 G:0.5"), heard(halves))
    }

    @Test
    fun `a bar is added before another or at the end of its line`() {
        val text = grid("|: G | C :|")
        val before = ChordProGridWriter.withBarAdded(text, 0, 0, 0, listOf(listOf("Em")))
        assertEquals(grid("|: Em | G | C :|"), before)
        val after = ChordProGridWriter.withBarAdded(before, 0, 0, 3, listOf(listOf("D"), listOf("D7")))
        assertEquals(grid("|: Em | G | C | D D7 :|"), after)
        assertEquals(listOf("Em", "G", "C", "D D7", "Em", "G", "C", "D D7"), heard(after).map { bar -> bar.split(" ").joinToString(" ") { it.substringBefore(':') } })
    }

    @Test
    fun `a removed bar keeps the bar line that says more`() {
        val text = grid("| A |: B | C :| D |")
        assertEquals(grid("|: B | C :| D |"), ChordProGridWriter.withBarRemoved(text, 0, 0, 0))
        assertEquals(grid("| A |: C :| D |"), ChordProGridWriter.withBarRemoved(text, 0, 0, 1))
        assertEquals(grid("| A |: B :| D |"), ChordProGridWriter.withBarRemoved(text, 0, 0, 2))
        assertEquals(grid("| A |: B | C :|"), ChordProGridWriter.withBarRemoved(text, 0, 0, 3))
        assertEquals(grid("| A | D |"), ChordProGridWriter.withBarRemoved(grid("| A |: B :| D |"), 0, 0, 1))
    }

    @Test
    fun `a line left with no bar goes and the grid’s last bar stays`() {
        val text = grid("| A | B |", "| C |", "|S d u |")
        assertEquals(grid("| A | B |"), ChordProGridWriter.withBarRemoved(text, 0, 1, 0))
        assertEquals(grid("| C |"), ChordProGridWriter.withBarRemoved(grid("| C |"), 0, 0, 0))
    }

    @Test
    fun `a strum row keeps its strokes under their bars`() {
        val text = grid("| G . . . | C . . . |", "|S d . d u | d d u u |")
        val split = twice(setBar(0, 1, listOf("C"), listOf("D")), text)
        assertEquals(grid("| G . . . | C . D . |", "|S d . d u | d d u u |"), split)
        val added = ChordProGridWriter.withBarAdded(split, 0, 0, 2, listOf(listOf("Em")))
        assertEquals(grid("| G . . . | C . D . | Em . . . |", "|S d . d u | d d u u | d d u u |"), added)
        val removed = ChordProGridWriter.withBarRemoved(added, 0, 0, 0)
        assertEquals(grid("| C . D . | Em . . . |", "|S d d u u | d d u u |"), removed)
        assertEquals(heard(grid("| C . D . | Em . . . |", "|S d d u u | d d u u |")), heard(removed))
    }

    @Test
    fun `a 3 by 4 grid keeps its three cells a bar`() {
        val text = text("{time: 3/4}", "{start_of_grid}", "| G . . | D . . |", "|S d d d | d d d |", "{end_of_grid}")
        val written = twice(setBar(0, 1, listOf("D"), listOf("D7"), listOf("G")), text)
        assertEquals(text("{time: 3/4}", "{start_of_grid}", "| G . . | D D7 G |", "|S d d d | d d d |", "{end_of_grid}"), written)
        val grid = ChordProGrids.gridsOf(ChordProParser.parse(written)).single()
        assertEquals("3/4", grid.time)
        assertEquals(listOf("G:3.0", "D:1.0 D7:1.0 G:1.0"), heard(written))
    }

    @Test
    fun `a line without outer bar lines gains one only where a cell would read as a label`() {
        val text = grid("G | D | Em | C")
        assertEquals(grid("A | D | Em | C"), ChordProGridWriter.withBar(text, 0, 0, 0, listOf(listOf("A"))))
        val noChord = ChordProGridWriter.withBar(text, 0, 0, 3, listOf(listOf("N.C.")))
        assertEquals(grid("G | D | Em | N.C. |"), noChord)
        assertEquals(listOf(listOf(listOf("G")), listOf(listOf("D")), listOf(listOf("Em")), listOf(listOf("N.C."))), lane(noChord))
    }

    @Test
    fun `the bar a two bar repeat covers written over makes it a one bar repeat`() {
        val text = grid("| A | B | %% | |")
        val written = twice(setBar(0, 3, listOf("C")), text)
        assertEquals(grid("| A | B | % | C |"), written)
        assertEquals(listOf("A:1.0", "B:1.0", "B:1.0", "C:1.0"), heard(written))
    }

    @Test
    fun `chord names are written as one cell each and a sign is no chord`() {
        val written = ChordProGridWriter.withBar(grid("| G |"), 0, 0, 0, listOf(listOf(" A m "), listOf("%"), listOf("B|7", "C~")))
        assertEquals(grid("| Am . B7~C |"), written)
    }

    @Test
    fun `only the named grid is edited and a bar that is not there changes nothing`() {
        val text = text("{start_of_grid}", "| A |", "{end_of_grid}", "{start_of_grid}", "", "| B |", "{end_of_grid}")
        assertEquals(text("{start_of_grid}", "| A |", "{end_of_grid}", "{start_of_grid}", "", "| C |", "{end_of_grid}"), ChordProGridWriter.withBar(text, 1, 0, 0, listOf(listOf("C"))))
        assertEquals(text, ChordProGridWriter.withBar(text, 2, 0, 0, listOf(listOf("C"))))
        assertEquals(text, ChordProGridWriter.withBar(text, 0, 0, 1, listOf(listOf("C"))))
        assertEquals(text, ChordProGridWriter.withBarAdded(text, 0, 1, 0, listOf(listOf("C"))))
    }

    @Test
    fun `a bar added to or taken from a row leaving out its outer bar lines loses no other bar`() {
        val g = listOf(listOf("G"))
        assertEquals(grid("| C foo | G |"), ChordProGridWriter.withBarAdded(grid("C foo"), 0, 0, 1, g))
        assertEquals(grid("| G | C foo |"), ChordProGridWriter.withBarAdded(grid("C foo"), 0, 0, 0, g))
        assertEquals(grid("| C :|"), ChordProGridWriter.withBarRemoved(grid("C | D :|"), 0, 0, 1))
        assertEquals(grid("| D :|"), ChordProGridWriter.withBarRemoved(grid("C | D :|"), 0, 0, 0))
    }
}
