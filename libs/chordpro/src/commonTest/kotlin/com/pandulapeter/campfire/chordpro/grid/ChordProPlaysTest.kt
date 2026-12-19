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
import com.pandulapeter.campfire.chordpro.grid.ChordProGridPlayback.MAX_BARS
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordProPlaysTest {

    private fun plays(vararg lines: String) = ChordProPlays.playsOf(ChordProParser.parse(lines.joinToString("\n")), player = null)

    /** Each play as its grid's environment, and its directive's ordinal where it is sung. */
    private fun List<SongPlay>.named() = map { it.source.environment to it.sung }

    @Test
    fun `a song of grids alone plays them in order`() {
        assertEquals(listOf(0 to null, 1 to null), plays("{start_of_grid: A}", "| C |", "{end_of_grid}", "{start_of_grid: B}", "| D |", "{end_of_grid}").named())
    }

    @Test
    fun `a sung section plays its grid again at its place`() {
        val plays = plays(
            "{start_of_grid: Intro}", "| C | G |", "{end_of_grid}",
            "", "{x_campfire_over: intro }", "[C]One",
            "", "{start_of_grid: Outro}", "| F |", "{end_of_grid}",
            "", "{start_of_verse}", "{x_campfire_over: label=\"INTRO\"}", "{x_campfire_style: folk}", "[C]Two", "{end_of_verse}",
        )
        assertEquals(listOf(0 to null, 0 to 0, 1 to null, 0 to 1), plays.named())
        assertEquals(listOf(null, null, null, "folk"), plays.map { it.styleName })
    }

    @Test
    fun `an unlabelled grid is named by the section it stands in`() {
        val plays = ChordProPlays.playsOf(ChordProParser.parse(OhioSong.text), player = null)
        assertEquals(listOf(0 to null, 0 to 0, 0 to 1), plays.named())
        assertEquals(16, plays.last().grid!!.bars.size)
    }

    @Test
    fun `a grid’s label wins over its section’s name and the first match is played`() {
        val plays = plays(
            "{start_of_intro}", "{start_of_grid: Riff}", "| C |", "{end_of_grid}", "{end_of_intro}",
            "{start_of_grid: Intro}", "| D |", "{end_of_grid}",
            "{start_of_grid: Intro}", "| E |", "{end_of_grid}",
            "", "{x_campfire_over: Intro}", "[D]Words",
        )
        assertEquals(listOf(0 to null, 1 to null, 2 to null, 1 to 0), plays.named())
    }

    @Test
    fun `a name matching no grid plays nothing`() {
        assertEquals(listOf(0 to null), plays("{start_of_grid: Intro}", "| C |", "{end_of_grid}", "", "{x_campfire_over: Bridge}", "[C]Words").named())
    }

    @Test
    fun `a hidden grid plays only where it is sung over`() {
        val plays = plays(
            "{start_of_grid: label=\"Verse\"}", "{x_campfire_hidden}", "| C | G |", "{end_of_grid}",
            "", "{x_campfire_over: Verse}", "[C]One", "", "{x_campfire_over: Verse}", "[C]Two",
        )
        assertEquals(listOf(0 to 0, 0 to 1), plays.named())
        assertTrue(plays.all { it.grid!!.isHidden })
        assertTrue(plays("{start_of_grid}", "{x_campfire_hidden}", "| C |", "{end_of_grid}").isEmpty())
    }

    @Test
    fun `a recalled chorus sung over a grid plays it again and a recalled grid does not`() {
        val plays = plays(
            "{start_of_grid: Intro}", "| C |", "{end_of_grid}",
            "{start_of_chorus}", "{x_campfire_over: Intro}", "[C]Sung", "{end_of_chorus}",
            "{start_of_chorus: Solo}", "{start_of_grid}", "| D |", "{end_of_grid}", "{end_of_chorus}",
            "{chorus}",
        )
        assertEquals(listOf(0 to null, 0 to 0, 1 to null), plays.named())
        val sungAgain = plays("{start_of_grid: Intro}", "| C |", "{end_of_grid}", "{start_of_chorus}", "{x_campfire_over: Intro}", "[C]Sung", "{end_of_chorus}", "{chorus}")
        assertEquals(listOf(0 to null, 0 to 0, 0 to 0), sungAgain.named())
    }

    @Test
    fun `a section holding a grid of its own ignores its directive`() {
        val plays = plays("{start_of_grid: Intro}", "| C |", "{end_of_grid}", "{start_of_verse}", "{x_campfire_over: Intro}", "[C]Words", "{start_of_grid}", "| D |", "{end_of_grid}", "{end_of_verse}")
        assertEquals(listOf(0 to null, 1 to null), plays.named())
    }

    @Test
    fun `a section sung over a grid some times holds its bars that many times and a hidden grid adds no play of its own`() {
        val plays = ChordProPlays.playsOf(ChordProParser.parse(BadMoonSong.text), player = null)
        assertEquals(listOf(0 to null, 0 to 0, 1 to 1), plays.named())
        assertEquals(listOf(4, 16, 8), plays.map { it.bars.size })
        assertEquals(List(4) { plays.first().bars }.flatten(), plays[1].bars)
    }

    @Test
    fun `a play holds at most the bars a grid is heard for`() {
        val bars = "| C ".repeat(1_000) + "|"
        val plays = plays("{start_of_grid: A}", bars, "{end_of_grid}", "", "{x_campfire_over: label=\"A\" times=\"16\"}", "[C]One")
        assertEquals(MAX_BARS, plays.last().bars.size)
    }

    @Test
    fun `a grid plays every pass at its place and one pass per time where a section is sung over it`() {
        val plays = plays(
            "{start_of_grid: Riff}", "|: G . . C | . . G D |", "| D . . G | . . D . :|", "{end_of_grid}",
            "", "{x_campfire_over: Riff}", "[G]One",
            "", "{x_campfire_over: label=\"Riff\" times=\"2\"}", "[G]Two",
        )
        assertEquals(listOf(8, 4, 8), plays.map { it.bars.size })
        assertEquals(plays.first().bars.take(4), plays[1].bars)
        assertEquals(plays.first().bars, plays[2].bars)
    }

    @Test
    fun `a count after a grid makes as many passes and a grid with repeats of its own is one pass`() {
        val counted = plays("{start_of_grid: A}", "|: C | G :| x3", "{end_of_grid}", "", "{x_campfire_over: A}", "[C]One")
        assertEquals(listOf(6, 2), counted.map { it.bars.size })
        val inner = plays("{start_of_grid: A}", "| C |: G :| F |", "{end_of_grid}", "", "{x_campfire_over: A}", "[C]One")
        assertEquals(listOf(4, 4), inner.map { it.bars.size })
    }

    @Test
    fun `a section bound by its label plays its hidden grid and never a shown grid of that label`() {
        val plays = plays(
            "{start_of_grid: Chorus}", "| D |", "{end_of_grid}",
            "{start_of_grid: label=\"chorus\"}", "{x_campfire_hidden}", "| G | C |", "{end_of_grid}",
            "", "{start_of_chorus}", "[G]One [C]two", "{end_of_chorus}",
        )
        assertEquals(listOf(0 to null, 1 to 0), plays.named())
    }

    @Test
    fun `a song of parts written once plays each where it is sung and lights its verses from their pickups`() {
        val song = ChordProParser.parse(ShookSong.text)
        val plays = ChordProPlays.playsOf(song, player = null)
        val sections = song.blocks.filterIsInstance<ChordProBlock.Section>().filter { it.sungOver != null }
        assertEquals(listOf(0 to null, 1 to null, 1 to 0, 1 to 1, 1 to 2, 2 to 3, 3 to 4), plays.named())
        assertEquals(listOf(8, 8, 4, 4, 4, 4, 8), plays.map { it.bars.size })
        assertEquals(listOf(1, 1, 1, 1, 2), plays.drop(2).map { it.times })
        assertEquals(listOf(false, false, false, true, true), sections.map { it.sungOver?.isImplicit })
        assertEquals(listOf("Pre-chorus", "Chorus"), sections.drop(3).map { it.sungOver?.name })
        val matched = sections.map { section -> ChordProSungBars.of(section.lines, plays.first { it.sung == section.sungOver?.ordinal }.bars) }
        assertEquals(listOf(listOf("D"), listOf("D"), listOf("D"), listOf("D"), emptyList()), matched.map { bars -> bars?.pickups?.map { it.name } })
        val tail = ChordProSungBars.pickupsHeard(matched.first()!!.pickups, plays[1].bars)
        assertEquals(listOf(SungBarPosition(7, 0.75)), tail?.map { it.from })
    }

    @Test
    fun `a grid sung over plays in the time signature in force at its section`() {
        val beforeChorus = WALTZ_CHORUS.replace("{start_of_chorus}", "{time: 3/4}\n{start_of_chorus}")
        val sung = ChordProPlays.playsOf(ChordProParser.parse(beforeChorus), player = null).single { it.sung != null }
        assertEquals("3/4", sung.time)
        assertEquals("96", sung.tempo)
        val beforeGrid = WALTZ_CHORUS.replace("{start_of_grid: label=\"Chorus\"}", "{time: 3/4}\n{start_of_grid: label=\"Chorus\"}")
        assertEquals("3/4", ChordProPlays.playsOf(ChordProParser.parse(beforeGrid), player = null).single { it.sung != null }.time)
    }

    @Test
    fun `two parts sung over one grid play in their own time signatures`() {
        val text = WALTZ_CHORUS + "\n{time: 3/4}\n{start_of_chorus}\n{x_campfire_over: Chorus}\n[F]Round [C]again\n{end_of_chorus}\n"
        assertEquals(listOf("4/4", "3/4"), ChordProPlays.playsOf(ChordProParser.parse(text), player = null).filter { it.sung != null }.map { it.time })
    }

    @Test
    fun `a grid at its place plays in the time signature at its own line`() {
        val text = "{time: 3/4}\n{start_of_grid}\n| C | G |\n{end_of_grid}\n{time: 4/4}\n[C]Words"
        assertEquals(listOf("3/4"), ChordProPlays.playsOf(ChordProParser.parse(text), player = null).map { it.time })
    }

    companion object {
        /** A song whose chorus is sung over a hidden grid, as Add backing writes one above it. */
        const val WALTZ_CHORUS = "{title: Waltz chorus}\n{tempo: 96}\n{time: 4/4}\n{start_of_verse}\n[C]One two [G]three four\n{end_of_verse}\n\n" +
            "{start_of_grid: label=\"Chorus\"}\n{x_campfire_hidden}\n| F | C |\n{end_of_grid}\n\n" +
            "{start_of_chorus}\n{x_campfire_over: Chorus}\n[F]Round and [C]round\n{end_of_chorus}\n"
    }
}
