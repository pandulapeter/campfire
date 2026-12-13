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
        (listOf("{x_campfire_start_of_style: label=\"Rock\"" + (time?.let { " time=\"$it\"" } ?: "") + "}") + tracks.map { "{x_campfire_track: $it}" } + "{x_campfire_end_of_style}").joinToString("\n")

    @Test
    fun `a song whose grid and style read as written has no problem`() {
        val text = "{title: Song}\n" + style("4/4", "kick: x . x .", "rhythm guitar: x x x x | 3 - 5 ~", "bass: strum", "# kick: q") +
            "\n" + grid("Intro |: G . C~G . | Am N.C. % . :| x3", "|S d~u . . . |", "| G |1 C :|2 D |", "| Em | x2") + "\n[G]La"
        assertEquals(emptyList(), problems(text))
    }

    @Test
    fun `a directive or a section written for some players is no problem`() {
        val text = "{title: Song}\n{capo-guitar: 5}\n{comment-ukulele: uke}\n{comment-guitar!: not guitar}\n" +
            "{start_of_verse-guitar: Intro}\n[G]La\n{end_of_verse}\n" + grid("| G . . . |").replace("{start_of_grid}", "{start_of_grid-guitar}")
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
    fun `a fill of an instrument Campfire plays is no problem and one of another marks that instrument`() {
        val fills = "{x_campfire_fill: kick: x x x x}\n{x_campfire_fill: rhythm guitar: x u x m}\n"
        assertEquals(emptyList(), problems(style(null, "kick: x . x .").replace("{x_campfire_end_of_style}", fills + "{x_campfire_end_of_style}")))
        val theremin = style(null).replace("{x_campfire_end_of_style}", "{x_campfire_fill: theremin: x . x .}\n{x_campfire_end_of_style}")
        assertEquals(listOf(Kind.UNKNOWN_INSTRUMENT to "theremin"), problems(theremin))
    }

    @Test
    fun `a bar that does not divide into the style’s resolution is marked with its steps`() {
        assertEquals(
            listOf(Kind.BAR_OFF_RESOLUTION to "x . x . x"),
            problems(style("4/4", "kick: x . x . x . x .", "hat: x x x x | x . x . x", "snare: . x . x")),
        )
    }

    @Test
    fun `the resolution bars are checked against is decided by the tracks the step grid edits only`() {
        val unknown = Array(3) { "theremin: x . x . x . x ." }
        assertEquals(List(3) { Kind.UNKNOWN_INSTRUMENT to "theremin" }, problems(style("4/4", "kick: x . x .", "hat: x x x x x x", *unknown)))
    }

    @Test
    fun `a meter none of the tracks divides into is marked once at its attribute`() {
        assertEquals(listOf(Kind.METER_NOT_FILLED to "time=\"3/4\""), problems(style("3/4", "kick: x . x . x . x .", "hat: x x x x x")))
    }

    @Test
    fun `a meter that names none and track lines that write no track or belong to no style are marked`() {
        val text = "{x_campfire_track: kick: x}\n" + style("waltz", "kick: x . x . x . x .", "nothing here") + "\n{x_campfire_fill: hat: x}\n{x_campfire_end_of_style}"
        assertEquals(
            listOf(
                Kind.LINE_OUTSIDE_STYLE to "{x_campfire_track: kick: x}",
                Kind.UNREADABLE_METER to "time=\"waltz\"",
                Kind.UNREADABLE_TRACK to "nothing here",
                Kind.LINE_OUTSIDE_STYLE to "{x_campfire_fill: hat: x}",
            ),
            problems(text),
        )
    }

    @Test
    fun `a text naming sung-over grids and hidden ones is read in time proportional to its length`() {
        fun text(size: Int) = (0 until size).joinToString("\n") { i ->
            "{start_of_grid: G$i}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n{start_of_verse: ${if (i % 2 == 0) "G$i" else "V$i"}}\n" +
                "${if (i % 2 == 0) "" else "{x_campfire_over: G$i}\n"}[G]a [C]b\n{end_of_verse}\n"
        }
        assertTakesTimeInProportion(wholeSize = 4_096, inputOf = ::text) { ChordProProblems.of(it) }
        assertEquals(emptyList(), ChordProProblems.of(text(64)))
        val missing = text(3) + "{start_of_verse}\n{x_campfire_over: Missing}\n[G]a\n{end_of_verse}"
        assertEquals(listOf(Kind.UNKNOWN_GRID), ChordProProblems.of(missing).map { it.kind })
    }

    @Test
    fun `a style line naming none is no problem and a style labelled none is`() {
        assertEquals(emptyList(), problems("{x_campfire_style: none}\n\n{start_of_grid}\n| G |\n{end_of_grid}"))
        val labelled = "{x_campfire_start_of_style: label=\"None\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_end_of_style}"
        assertEquals(listOf(Kind.RESERVED_STYLE_LABEL to "None"), problems(labelled))
    }

    @Test
    fun `a track line of the next song is outside a style left open`() {
        val text = "{x_campfire_start_of_style: label=\"A\"}\n{x_campfire_track: kick: x . x .}\n{new_song}\n{x_campfire_track: snare: x . x .}"
        assertEquals(listOf(Kind.LINE_OUTSIDE_STYLE to "{x_campfire_track: snare: x . x .}"), problems(text))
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
    fun `what ChordPro refuses in a section’s start and Campfire keeps the label beside is marked`() {
        assertEquals(listOf(Kind.STRAY_ATTRIBUTE to "twice"), problems("{start_of_verse: label=\"Verse\" twice}\nla\n{eov}"))
        assertEquals(listOf(Kind.STRAY_ATTRIBUTE to "foo=\"x\""), problems("  {sov: label=\"Verse 1\" foo=\"x\" }"))
        assertEquals(listOf(Kind.STRAY_ATTRIBUTE to "shape=\"4\""), problems("{start_of_tab: shape=\"4\" label=\"Solo\"}"))
        assertEquals(emptyList(), problems("{sov: Verse 1 twice}\n{soc: cc=\"G C\" label=Chorus}\n{sov: 0}\n{start_of_abc: label=Tune width=80%}"))
        assertEquals(emptyList(), problems("{start_of_grid: shape=\"4\" label=\"Solo\" twice}"))
    }

    @Test
    fun `an unclosed quote of an environment’s start or a chorus recall is marked to the end of its value`() {
        assertEquals(listOf(Kind.UNCLOSED_QUOTE to "\"Verse"), problems("{sov: label=\"Verse}"))
        assertEquals(listOf(Kind.UNCLOSED_QUOTE to "'Again"), problems("{chorus: label='Again }"))
        assertEquals(listOf(Kind.UNCLOSED_QUOTE to "\"Tune"), problems("{start_of_abc: label=\"Tune}\nX:1\n{end_of_abc}"))
        assertEquals(listOf(Kind.UNCLOSED_QUOTE to "\"X"), problems("{start_of_grid: label=\"X}"))
        assertEquals(emptyList(), problems("{title: label=\"X}"))
    }

    @Test
    fun `a grid’s shape of no cells is marked where it is written`() {
        assertEquals(listOf(Kind.GRID_SHAPE_WITHOUT_CELLS to "0"), problems("{start_of_grid: 0 Chorus}\n| C . |\n{end_of_grid}"))
        assertEquals(listOf(Kind.GRID_SHAPE_WITHOUT_CELLS to "0"), problems("{start_of_grid 0}"))
        assertEquals(listOf(Kind.GRID_SHAPE_WITHOUT_CELLS to "shape=\"0\""), problems("{sog: shape=\"0\" label=\"X\"}"))
        assertEquals(listOf(Kind.GRID_SHAPE_WITHOUT_CELLS to "noshape"), problems("{sog: label=X noshape}"))
        assertEquals(emptyList(), problems("{start_of_grid: 00 Chorus}\n{start_of_grid: 2 Chorus}"))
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

    @Test
    fun `a bar of another count than its grid’s that does not divide its beats is marked`() {
        val slip = grid("| G . . . . . . C | . . G . C . G D |", "| G . . . . . C | C . G . |")
        assertEquals(listOf(Kind.UNEVEN_BAR to "G . . . . . C"), problems(slip))
        assertEquals(emptyList(), problems(grid("| G . . . | C G | D . . . . . . . | C . . . . . . . . . . . |")))
        assertEquals(listOf(Kind.UNEVEN_BAR to "D . . ."), problems("{time: 3/4}\n" + grid("| G . . | C . . | D . . . |")))
        assertEquals(emptyList(), problems("{time: 6/8}\n" + grid("| G . . . . . | C . |")))
    }

    @Test
    fun `a sung section whose chords are not the bars it plays is marked at its directive or its start`() {
        val hidden = "{start_of_grid: label=\"Chorus\"}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n"
        val text = hidden + "{start_of_verse}\n{x_campfire_over: Chorus}\n[G]One [D]two\n{end_of_verse}\n\n" +
            "{start_of_chorus}\n[G]Three [E]four\n{end_of_chorus}\n\n{start_of_chorus}\n[G]Five [C]six\n{end_of_chorus}\n\n" +
            "{start_of_chorus}\nNo chord at all\n{end_of_chorus}\n\n{chorus}"
        assertEquals(
            listOf(Kind.SUNG_CHORDS_UNMATCHED to "{x_campfire_over: Chorus}", Kind.SUNG_CHORDS_UNMATCHED to "{start_of_chorus}"),
            problems(text),
        )
        val explicit = hidden + "{x_campfire_over: label=\"Chorus\" times=\"2\"}\n[G]Three [C]four"
        assertEquals(listOf(Kind.SUNG_CHORDS_UNMATCHED to "{x_campfire_over: label=\"Chorus\" times=\"2\"}"), problems(explicit))
    }

    @Test
    fun `a grid labelled none is marked as reserved`() {
        assertEquals(listOf(Kind.RESERVED_GRID_LABEL to "None"), problems("{start_of_grid: None}\n| G |\n{end_of_grid}"))
        val attributes = "label=\"none\" cc=\"red\""
        assertEquals(listOf(Kind.RESERVED_GRID_LABEL to attributes), problems("{start_of_grid: $attributes}\n{x_campfire_hidden}\n| G |\n{end_of_grid}"))
        assertEquals(emptyList(), problems("{start_of_grid: Nonet}\n| G |\n{end_of_grid}"))
    }

    @Test
    fun `a section sung over a name no grid answers to is marked at the name`() {
        val intro = "{start_of_intro}\n" + grid("| G | C |") + "\n{end_of_intro}\n"
        fun verse(directive: String) = intro + "{start_of_verse}\n$directive\n[G]One [C]two\n{end_of_verse}"
        assertEquals(listOf(Kind.UNKNOWN_GRID to "Riff"), problems(verse("{x_campfire_over: Riff}")))
        assertEquals(listOf(Kind.UNKNOWN_GRID to "Riff"), problems(verse("{x_campfire_over: label=\"Riff\" times=\"2\"}")))
        assertEquals(emptyList(), problems(verse("{x_campfire_over: Intro}")))
        assertEquals(emptyList(), problems(verse("{x_campfire_over: none}")))
        assertEquals(emptyList(), problems(verse("{x_campfire_over}")))
    }

    @Test
    fun `a grid whose name an earlier one answers to is marked only where a section is sung over that name`() {
        val grids = "{start_of_grid: Verse}\n| G | C |\n{end_of_grid}\n{start_of_grid: Empty}\n{end_of_grid}\n{start_of_grid: verse}\n| D | E |\n{end_of_grid}\n"
        assertEquals(emptyList(), problems(grids))
        assertEquals(
            listOf(Kind.SHADOWED_GRID to "{start_of_grid: verse}"),
            problems(grids + "{start_of_chorus}\n{x_campfire_over: Verse}\n[G]One [C]two\n{end_of_chorus}"),
        )
    }

    @Test
    fun `a style named that is neither the text’s own nor a known one is marked at its name`() {
        val own = "{x_campfire_start_of_style: label=\"Riff\"}\n{x_campfire_track: kick: x . x .}\n"
        val song = "{x_campfire_style: Riff}\n{start_of_grid: label=\"Intro\"}\n{x_campfire_style: folk}\n| G | C |\n{end_of_grid}\n" +
            "{start_of_verse}\n{x_campfire_over: label=\"Intro\"}\n{x_campfire_style: Funky}\n[G]One [C]two\n{end_of_verse}\n"
        assertEquals(
            listOf(Kind.UNKNOWN_STYLE to "Riff", Kind.UNKNOWN_STYLE to "folk", Kind.UNKNOWN_STYLE to "Funky"),
            problems(song),
        )
        // A style is found wherever the text defines it, after the lines naming it too.
        assertEquals(
            listOf(Kind.UNKNOWN_STYLE to "Funky"),
            ChordProProblems.of(song + own, knownStyles = setOf("folk")).map { it.kind to (song + own).substring(it.range) },
        )
        assertEquals(emptyList(), problems("{meta: x_campfire_style Riff}\n{x_campfire_backing: Riff}"))
    }

    @Test
    fun `a style repeating an earlier one’s name is marked at its name`() {
        val styleText = "{x_campfire_start_of_style: label=\"Riff\"}\n{x_campfire_track: kick: x . x .}\n"
        assertEquals(listOf(Kind.SHADOWED_STYLE to "Riff"), problems(styleText + "{x_campfire_start_of_style: Riff}\n{x_campfire_track: kick: x x x x}"))
        assertEquals(emptyList(), problems(styleText + "{x_campfire_start_of_style: label=\"Riff 2\"}\n{x_campfire_track: kick: x x x x}"))
    }

    @Test
    fun `a section sung over none is never marked as unmatched`() {
        val text = "{start_of_grid: label=\"Chorus\"}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n" +
            "{start_of_chorus}\n{x_campfire_over: none}\n[D]One [E]two\n{end_of_chorus}"
        assertEquals(emptyList(), problems(text))
    }
}
