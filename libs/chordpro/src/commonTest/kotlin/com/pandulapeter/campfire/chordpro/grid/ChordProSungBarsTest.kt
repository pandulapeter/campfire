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
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ChordProSungBarsTest {

    /** The bars of the first grid of [text] matched to the lines of its first section sung over one. */
    private fun sungBars(text: String): SungBars? {
        val song = ChordProParser.parse(text)
        val section = song.blocks.filterIsInstance<ChordProBlock.Section>().first { it.sungOver != null }
        return ChordProSungBars.of(section.lines, ChordProGrids.gridsOf(song).first().bars)
    }

    private fun SungChord.named() = listOf(line, chord, from.bar, until.bar)

    @Test
    fun `the real song’s verse matches its intro chord by chord`() {
        val bars = assertNotNull(sungBars(OhioSong.text))
        assertEquals(
            listOf(
                listOf(0, 0, 0, 2), listOf(0, 1, 2, 4),
                listOf(1, 0, 4, 6), listOf(1, 1, 6, 8),
                listOf(2, 0, 8, 10), listOf(2, 1, 10, 11), listOf(2, 2, 11, 12),
                listOf(3, 0, 12, 13), listOf(3, 1, 13, 14), listOf(3, 2, 14, 16),
            ),
            bars.chords.map { it.named() },
        )
        assertEquals(2, bars.lineAt(bar = 11))
        assertEquals(1, bars.chordAt(bar = 13, fraction = 0.5)?.chord)
        assertNull(bars.chordAt(bar = 16))
    }

    @Test
    fun `a chord changing inside a bar is heard from its cell`() {
        val bars = assertNotNull(sungBars("{start_of_grid: A}\n| C . G . |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One [G]two"))
        assertEquals(SungBarPosition(0, 0.5), bars.chords[1].from)
        assertEquals(0, bars.chordAt(bar = 0, fraction = 0.25)?.chord)
        assertEquals(1, bars.chordAt(bar = 0, fraction = 0.75)?.chord)
    }

    @Test
    fun `a chord written as often as the grid writes it takes its own bars`() {
        val bars = assertNotNull(sungBars("{start_of_grid: A}\n| C | C | G |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One\n[C]Two [G]three"))
        assertEquals(listOf(listOf(0, 0, 0, 1), listOf(1, 0, 1, 2), listOf(1, 1, 2, 3)), bars.chords.map { it.named() })
    }

    @Test
    fun `annotations and marks are no chords`() {
        assertNotNull(sungBars("{start_of_grid: A}\n| C | G |\n{end_of_grid}\n\n{x_campfire_over: A}\n[*softly][C]One [G]two x2"))
    }

    @Test
    fun `chords that do not match one to one light nothing`() {
        assertNull(sungBars("{start_of_grid: A}\n| C | G |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One [F]two"))
        assertNull(sungBars("{start_of_grid: A}\n| C | G |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One [G]two [C]three"))
        assertNull(sungBars("{start_of_grid: A}\n| C | G |\n{end_of_grid}\n\n{x_campfire_over: A}\nNo chords"))
    }

    @Test
    fun `silence inside a grid is a change and silence around it is none`() {
        assertNotNull(sungBars("{start_of_grid: A}\n| N.C. | C | G | N.C. |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One [G]two"))
        assertNotNull(sungBars("{start_of_grid: A}\n| C | N.C. | G |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One [N.C.]two [G]three"))
        assertNull(sungBars("{start_of_grid: A}\n| C | N.C. | G |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One [G]three"))
    }

    /** Each sung section of [text] matched to the bars of its play. */
    private fun sungBarsOfPlays(text: String): List<SungBars?> {
        val song = ChordProParser.parse(text)
        val sections = song.blocks.filterIsInstance<ChordProBlock.Section>().filter { it.sungOver != null }
        return ChordProPlays.playsOf(song, player = null).filter { it.sung != null }.map { play ->
            ChordProSungBars.of(sections.first { it.sungOver?.ordinal == play.sung }.lines, play.bars)
        }
    }

    @Test
    fun `the real song’s verse lines are each one pass of its intro - restated chords and all`() {
        val (verse, chorus) = sungBarsOfPlays(BadMoonSong.text).map { assertNotNull(it) }
        (0 until 16).forEach { bar -> assertEquals(bar / 4, verse.lineAt(bar), "bar $bar") }
        (0 until 16).forEach { bar -> assertEquals(bar / 4, verse.lineAt(bar, fraction = 0.9), "end of bar $bar") }
        assertEquals(1, verse.chordAt(bar = 5, fraction = 0.25)?.chord)
        assertEquals(2, verse.chordAt(bar = 5, fraction = 0.75)?.chord)
        assertEquals(listOf(0, 3, 2, 4), verse.chords.first { it.line == 0 && it.chord == 3 }.named())
        assertEquals(
            listOf(listOf(0, 0, 0, 2), listOf(1, 0, 2, 4), listOf(2, 0, 4, 5), listOf(2, 1, 5, 6), listOf(2, 2, 6, 8)),
            chorus.chords.map { it.named() },
        )
    }

    @Test
    fun `a restated chord opening a line takes the row it can open`() {
        val grid = "{start_of_grid: A}\n| C | C |\n| C | G |\n{end_of_grid}\n\n{x_campfire_over: A}\n"
        val bars = assertNotNull(sungBars(grid + "[C]One\n[C]Two [G]three"))
        assertEquals(listOf(listOf(0, 0, 0, 2), listOf(1, 0, 2, 3), listOf(1, 1, 3, 4)), bars.chords.map { it.named() })
        val unsplit = assertNotNull(sungBars(grid + "[C]One [C]two [G]three"))
        assertEquals(listOf(listOf(0, 0, 0, 3), listOf(0, 1, 0, 3), listOf(0, 2, 3, 4)), unsplit.chords.map { it.named() })
    }

    /** The heard bars each line of [lyrics] is lit over, sung over a grid of [rows]. */
    private fun barsOfLines(rows: String, lyrics: String): List<List<Int>> {
        val bars = assertNotNull(sungBars("{start_of_grid: A}\n$rows\n{end_of_grid}\n\n{x_campfire_over: A}\n$lyrics"))
        val barCount = bars.chords.maxOf { it.until.bar }
        return (0 until barCount).groupBy { bars.lineAt(it) }.values.toList()
    }

    @Test
    fun `lines on one chord share its bars evenly where the grid has fewer or more rows than lines`() {
        val fourLines = "[D]One\n[D]Two\n[D]Three\n[D]Four"
        val pairs = listOf(listOf(0, 1), listOf(2, 3), listOf(4, 5), listOf(6, 7))
        assertEquals(pairs, barsOfLines("| D | D | D | D |\n| D | D | D | D |", fourLines))
        assertEquals(pairs, barsOfLines("| D | D | D | D | D | D | D | D |", fourLines))
        assertEquals(listOf(listOf(0, 1, 2, 3), listOf(4, 5, 6, 7)), barsOfLines("| D | D |\n| D | D |\n| D | D |\n| D | D |", "[D]One\n[D]Two"))
    }

    @Test
    fun `a last line going on to other chords counts them in its share`() {
        assertEquals(
            listOf(listOf(0, 1), listOf(2, 3), listOf(4, 5), listOf(6)),
            barsOfLines("| D | D | D | D |\n| D | D | D | G |", "[D]One\n[D]Two\n[D]Three\n[D]Four [G]five").map { bars -> bars.filter { it < 7 } },
        )
    }

    @Test
    fun `lines on one chord each take their own row where there are as many rows`() {
        assertEquals(listOf(listOf(0, 1, 2, 3), listOf(4, 5)), barsOfLines("| D | D | D | D |\n| D | D |", "[D]One\n[D]Two"))
        val threeRows = "| D | D | D | D |\n| D | D | D | D |\n| D | D | D | D |"
        assertEquals(listOf(listOf(0, 1, 2, 3), listOf(4, 5, 6, 7), listOf(8, 9, 10, 11)), barsOfLines(threeRows, "[D]One\n[D]Two\n[D]Three"))
    }

    @Test
    fun `lines on one chord whose bars do not divide between them are all heard over the whole run`() {
        val bars = assertNotNull(sungBars("{start_of_grid: A}\n| D | D | D | D |\n| D | D | D | D |\n{end_of_grid}\n\n{x_campfire_over: A}\n[D]One\n[D]Two\n[D]Three"))
        assertEquals(listOf(listOf(0, 0, 0, 8), listOf(1, 0, 0, 8), listOf(2, 0, 0, 8)), bars.chords.map { it.named() })
    }

    @Test
    fun `a turnaround ending the grid may be left unwritten and lights nothing`() {
        val bars = assertNotNull(sungBars("{start_of_grid: A}\n| C | G . . D |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One [G]two"))
        assertEquals(SungBarPosition(1, 0.75), bars.chords[1].until)
        assertNull(bars.chordAt(bar = 1, fraction = 0.8))
        assertNotNull(sungBars("{start_of_grid: A}\n| C | G . . D |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One [G]two [D]three"))
    }

    @Test
    fun `a whole last bar or a change before the end is no turnaround`() {
        assertNull(sungBars("{start_of_grid: A}\n| C | G |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One"))
        assertNull(sungBars("{start_of_grid: A}\n| C | G . . D | C |\n{end_of_grid}\n\n{x_campfire_over: A}\n[C]One [G]two [C]three"))
    }

    @Test
    fun `chords before the first of the name the play opens with are pickups where the section matches only without them`() {
        val bars = sungBars("{start_of_grid: A}\n| G | C | G . D . |\n{end_of_grid}\n\n{x_campfire_over: A}\nShe [D]was a [G]fast [C]machine [G]now")
        assertEquals(listOf(SungPickup(line = 0, chord = 0, name = "D")), bars?.pickups)
        assertEquals(listOf(listOf(0, 1, 0, 1), listOf(0, 2, 1, 2), listOf(0, 3, 2, 2)), bars?.chords?.map { it.named() })
        assertEquals(emptyList(), sungBars("{start_of_grid: A}\n| D | G |\n{end_of_grid}\n\n{x_campfire_over: A}\n[D]One [G]two")?.pickups)
        assertNull(sungBars("{start_of_grid: A}\n| G | C |\n{end_of_grid}\n\n{x_campfire_over: A}\n[D]One [E]two [G]three [C]four [D]five"))
        assertNull(sungBars("{start_of_grid: A}\n| G | C |\n{end_of_grid}\n\n{x_campfire_over: A}\n[D]One [C]two"))
        assertNull(sungBars("{start_of_grid: A}\n| G | C |\n{end_of_grid}\n\n{x_campfire_over: A}\n[D]One\n[G]two [C]three"))
    }

    @Test
    fun `pickups are heard over the last changes of the play before where they lie in its last bar`() {
        val pickups = listOf(SungPickup(line = 0, chord = 0, name = "D"))
        val before = ChordProGrids.gridsOf(ChordProParser.parse("{start_of_grid}\n| G | . . D . G . D . |\n{end_of_grid}")).single().bars
        val heard = ChordProSungBars.pickupsHeard(pickups, before)
        assertEquals(listOf(SungChord(line = 0, chord = 0, from = SungBarPosition(1, 0.75), until = SungBarPosition(2, 0.0))), heard)
        val twoPickups = listOf(SungPickup(0, 0, "G"), SungPickup(0, 1, "D"))
        assertEquals(listOf(SungBarPosition(1, 0.5), SungBarPosition(1, 0.75)), ChordProSungBars.pickupsHeard(twoPickups, before)?.map { it.from })
        val earlier = ChordProGrids.gridsOf(ChordProParser.parse("{start_of_grid}\n| D | G |\n{end_of_grid}")).single().bars
        assertNull(ChordProSungBars.pickupsHeard(pickups, earlier))
        val held = ChordProGrids.gridsOf(ChordProParser.parse("{start_of_grid}\n| D | D |\n{end_of_grid}")).single().bars
        assertNull(ChordProSungBars.pickupsHeard(pickups, held))
    }
}
