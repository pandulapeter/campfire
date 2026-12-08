/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.assertTakesTimeInProportion
import com.pandulapeter.campfire.chordpro.edit.ChordProProblem.Kind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordProProblemsTest {

    /** Each problem with the text it stands on, which is what a reader of a failure wants to see. */
    private fun problems(text: String) = ChordProProblems.of(text).map { it.kind to text.substring(it.range) }

    private fun grid(vararg lines: String) = (listOf("{start_of_grid}") + lines + "{end_of_grid}").joinToString("\n")

    private fun style(time: String?, vararg tracks: String) =
        (listOf("{x_campfire_style: name=\"Rock\"" + (time?.let { " time=\"$it\"" } ?: "") + "}") + tracks.map { "{x_campfire_track: $it}" }).joinToString("\n")

    @Test
    fun `a song whose grid and style read as written has no problem`() {
        val text = "{title: Song}\n" + style("4/4", "kick: x . x .", "rhythm guitar: x x x x | 3 - 5 ~", "bass: strum", "# kick: q") +
            "\n" + grid("Intro |: G . C~G . | Am N.C. % . :| x3", "|S d~u . . . |", "| G |1 C :|2 D |", "| Em | x2") + "\n[G]La"
        assertEquals(emptyList(), problems(text))
    }

    @Test
    fun `a track of an instrument Campfire does not play and a step it cannot read are marked where written`() {
        assertEquals(
            listOf(Kind.UNKNOWN_INSTRUMENT to "theremin", Kind.UNREADABLE_STEP to "q", Kind.UNREADABLE_STEP to "xx"),
            problems(style(null, "theremin: x . x .", "kick: x q . xx")),
        )
    }

    @Test
    fun `a bar that does not divide into the style’s resolution is marked with its steps`() {
        assertEquals(
            listOf(Kind.BAR_OFF_RESOLUTION to "x . x . x"),
            problems(style("4/4", "kick: x . x . x . x .", "hat: x x x x | x . x . x", "snare: . x . x")),
        )
    }

    @Test
    fun `a meter none of the tracks divides into is marked once at its attribute`() {
        assertEquals(listOf(Kind.METER_NOT_FILLED to "time=\"3/4\""), problems(style("3/4", "kick: x . x . x . x .", "hat: x x x x x")))
    }

    @Test
    fun `a meter that names none and track lines that write no track or belong to no style are marked`() {
        val text = "{x_campfire_track: kick: x}\n" + style("waltz", "kick: x . x . x . x .", "nothing here")
        assertEquals(
            listOf(
                Kind.TRACK_WITHOUT_STYLE to "{x_campfire_track: kick: x}",
                Kind.UNREADABLE_METER to "time=\"waltz\"",
                Kind.UNREADABLE_TRACK to "nothing here",
            ),
            problems(text),
        )
    }

    @Test
    fun `a grid’s unreadable cells are marked and a no chord and a position are not`() {
        assertEquals(
            listOf(Kind.UNREADABLE_CELL to "C~Q", Kind.UNREADABLE_CELL to "-", Kind.UNREADABLE_CELL to "zz"),
            problems(grid("| G / C~Q N.C. | - . |", "|S d zz . . |")),
        )
    }

    @Test
    fun `a repeat left open and a closing sign with no opening one are marked`() {
        assertEquals(listOf(Kind.REPEAT_LEFT_OPEN to "|:"), problems(grid("| G |: C |", "| D | Em |")))
        assertEquals(listOf(Kind.REPEAT_WITHOUT_START to ":|"), problems(grid("| G | C :|")))
    }

    @Test
    fun `a repeat runs over the lines of its grid and ends with it`() {
        assertEquals(emptyList(), problems(grid("|: G | C |", "| D | Em :|")))
        assertEquals(
            listOf(Kind.REPEAT_LEFT_OPEN to "|:", Kind.REPEAT_WITHOUT_START to ":|"),
            problems(grid("|: G | C |") + "\n" + grid("| D | Em :|")),
        )
    }

    @Test
    fun `an inner repeat and voltas with several endings are no problem`() {
        assertEquals(emptyList(), problems(grid("|: G |: C :| D |1 Em :|2 Am :|3 F |")))
        assertEquals(emptyList(), problems(grid("|: G :|: C :|")))
    }

    @Test
    fun `a count among other words after the last bar is marked`() {
        assertEquals(listOf(Kind.COUNT_WITH_TEXT to "x2 fast"), problems(grid("| G | C | x2 fast")))
        assertEquals(listOf(Kind.COUNT_WITH_TEXT to "fast (x2)"), problems(grid("| G | C | fast (x2)")))
        assertEquals(emptyList(), problems(grid("| G | C | fast")))
    }

    @Test
    fun `problems are placed in the whole text and the lines outside a grid or a style are left alone`() {
        val text = "{title: x2 fast}\n| G | C | x2 fast\n{start_of_tab}\n|: e|---|\n{end_of_tab}\n" + grid("  | G :|")
        val problem = ChordProProblems.of(text).single()
        assertEquals(Kind.REPEAT_WITHOUT_START, problem.kind)
        assertEquals(text.lastIndexOf(":|"), problem.range.first)
    }

    @Test
    fun `a text is read in time proportional to its length`() {
        fun text(size: Int) = buildString {
            while (length < size) append(style("3/4", "kick: x q x", "hat: x x x x | x x")).append('\n').append(grid("|: G | zz | x2 fast", "| C :|")).append('\n')
        }
        assertTakesTimeInProportion(wholeSize = 400_000, inputOf = ::text) { ChordProProblems.of(it) }
        assertTrue(ChordProProblems.of(text(2_000)).isNotEmpty())
    }
}
