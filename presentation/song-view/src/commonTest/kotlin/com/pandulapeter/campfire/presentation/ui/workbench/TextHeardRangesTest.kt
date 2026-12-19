/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.edit.ChordProProblem
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas.Area
import com.pandulapeter.campfire.presentation.ui.chordProField.FieldProblem
import com.pandulapeter.campfire.presentation.ui.chordProField.FieldProblems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TextHeardRangesTest {

    private val text = listOf(
        "{x_campfire_style: Rock}",
        "{x_campfire_start_of_style: label=\"Rock\" time=\"4/4\"}",
        "{x_campfire_track: kick: x . x . x . x . | X . . . X . . .}",
        "{x_campfire_track: bass: R 5 R 5}",
        "{x_campfire_end_of_style}",
        "{start_of_grid: label=\"Verse\"}",
        "|: G | C :|",
        "{end_of_grid}",
        "{start_of_grid: label=\"Chorus\"}",
        "| D | Em |",
        "{end_of_grid}",
    ).joinToString("\n")

    private fun rangesOf(text: String) = TextHeardRanges.of(text, ChordProParser.parse(text), ChordProBacking.stylesByNameIn(text), tabs = null)

    private val ranges = rangesOf(text)

    private fun lit(loopBar: Int, barIntoSection: Int, step: Int, heardStyle: String? = "Rock") =
        heardHighlightsOf(ranges, HeardStep(loopBar = loopBar, barIntoSection = barIntoSection, step = step), heardStyle).let { highlights ->
            highlights.bar?.let(text::substring) to highlights.steps.map { text.substring(it) }
        }

    @Test
    fun `the bar heard is lit where it is written on every pass of a repeat`() {
        assertEquals(" G ", lit(loopBar = 0, barIntoSection = 0, step = 0).first)
        assertEquals(" G ", lit(loopBar = 2, barIntoSection = 2, step = 0).first)
        assertEquals(" Em ", lit(loopBar = 5, barIntoSection = 1, step = 0).first)
        assertEquals(" G ", lit(loopBar = 6, barIntoSection = 0, step = 0).first)
    }

    @Test
    fun `each track lights its own step of the pattern bar the loop plays`() {
        // The kick's second bar has an accent at its first step; the bass, a bar of quarters, a step every two eighths.
        assertEquals(listOf("X", "R"), lit(loopBar = 1, barIntoSection = 1, step = 0).second)
        assertEquals(listOf("x", "5"), lit(loopBar = 2, barIntoSection = 2, step = 2).second)
        assertEquals(listOf(".", "5"), lit(loopBar = 0, barIntoSection = 0, step = 7).second)
    }

    @Test
    fun `no step is lit while the loop plays a style the text does not write`() {
        assertEquals(emptyList(), lit(loopBar = 0, barIntoSection = 0, step = 0, heardStyle = null).second)
        assertEquals(emptyList(), lit(loopBar = 0, barIntoSection = 0, step = 0, heardStyle = "Jazz").second)
    }

    @Test
    fun `every track of a section’s own style is lit on each of its steps while it plays`() {
        // A song whose chorus plays a style of its own, finer than the song's: its hat in sixteenths, its kick and snare
        // in eighths, its bass in quarters, and its keys held over two bars, beside a song style of eighths.
        val song = listOf(
            "{x_campfire_style: Main style}",
            "{x_campfire_start_of_style: label=\"Main style\"}",
            "{x_campfire_track: kick: x . . . x . . .}",
            "{x_campfire_track: bass: R . 5 .}",
            "{x_campfire_end_of_style}",
            "{x_campfire_start_of_style: label=\"Chorus style\"}",
            "{x_campfire_track: hat: x X x X x X x X x X x X x X x X}",
            "{x_campfire_track: kick: x . . . x . . .}",
            "{x_campfire_track: snare: . . x . . . x .}",
            "{x_campfire_track: bass: R 5 8 5}",
            "{x_campfire_track: keys: ~ - - - | 3 - - -}",
            "{x_campfire_end_of_style}",
            "{start_of_grid: label=\"Verse\"}",
            "| G | C |",
            "{end_of_grid}",
            "{start_of_grid: label=\"Chorus\"}",
            "{x_campfire_style: Chorus style}",
            "| D | Em |",
            "{end_of_grid}",
        ).joinToString("\n")
        val songRanges = rangesOf(song)
        val barSteps = songRanges.stepsPerBeat * 4
        fun steps(step: Int) = heardHighlightsOf(
            songRanges,
            HeardStep(loopBar = 3, barIntoSection = 1, step = step),
            heardStyle = "Chorus style",
        ).steps.map { song.substring(it) }
        assertEquals(16, barSteps)
        assertEquals(listOf("x", "x", ".", "R", "3"), steps(0))
        assertEquals(listOf("X", "x", ".", "R", "3"), steps(1))
        assertEquals(listOf("x", ".", "x", "5", "-"), steps(barSteps / 4))
        assertEquals(listOf("X", ".", ".", "5", "-"), steps(barSteps - 1))
    }

    @Test
    fun `a text with no grid lights no bar`() {
        val style = text.lines().take(4).joinToString("\n")
        assertNull(heardHighlightsOf(rangesOf(style), HeardStep(0, 0, 0), heardStyle = "Rock").bar)
    }

    @Test
    fun `each area lights what it holds at its place in its own text`() {
        val highlights = heardHighlightsOf(ranges, HeardStep(loopBar = 0, barIntoSection = 0, step = 0), heardStyle = "Rock")
        val chart = heardHighlightsIn(ranges.areas, Area.CHART, highlights)
        assertEquals(" G ", chart.bar?.let(ranges.areas.chart::substring))
        assertEquals(emptyList(), chart.steps)
        val styleHighlights = heardHighlightsIn(ranges.areas, Area.STYLE, highlights)
        assertNull(styleHighlights.bar)
        assertEquals(listOf("x", "R"), styleHighlights.steps.map { ranges.areas.style.substring(it) })
    }

    @Test
    fun `a problem is drawn in the area holding it`() {
        val start = text.indexOf("| D")
        val problem = FieldProblem(range = start..start + 2, reason = FieldProblem.Reason.ChordPro(ChordProProblem.Kind.entries.first()))
        val problems = FieldProblems(text = text, problems = listOf(problem))
        val chart = areaProblemsOf(problems, Area.CHART)
        assertEquals(ranges.areas.chart, chart.text)
        assertEquals(listOf("| D"), chart.problems.map { chart.text.substring(it.range) })
        assertEquals(emptyList(), areaProblemsOf(problems, Area.STYLE).problems)
    }

    @Test
    fun `a fill’s step is lit in a bar playing the fills and its track’s there is not`() {
        val filled = listOf(
            "{x_campfire_style: Fills}",
            "{x_campfire_start_of_style: label=\"Fills\" time=\"4/4\"}",
            "{x_campfire_track: kick: x . . . x . . .}",
            "{x_campfire_track: hat: x x x x x x x x}",
            "{x_campfire_fill: kick: X X X X X X X X}",
            "{x_campfire_end_of_style}",
            "{start_of_grid}",
            "| G | C |",
            "{end_of_grid}",
        ).joinToString("\n")
        val fillRanges = rangesOf(filled)
        fun steps(isFillBar: Boolean) =
            heardHighlightsOf(fillRanges, HeardStep(loopBar = 1, barIntoSection = 1, step = 0, isFillBar = isFillBar), heardStyle = "Fills").steps.map { filled.substring(it) }
        assertEquals(listOf("x", "X"), steps(isFillBar = true))
        assertEquals(listOf("x", "x"), steps(isFillBar = false))
    }
}
