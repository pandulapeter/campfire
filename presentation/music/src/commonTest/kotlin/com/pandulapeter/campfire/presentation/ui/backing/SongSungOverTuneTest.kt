/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongSungOverTuneTest {

    private val plays = songBackingPlaysOf(ChordProParser.parse(SONG), SONG, tabs = null, tunes = mapOf(0 to TUNE)) ?: error("Nothing played")
    private val grids = songGridBackingOf(plays, builtIns = null)

    @Test
    fun `a block of two tunes is found by its whole text and by each piece with the second at its offset`() {
        val text = "{start_of_abc}\nX:1\nK:C\nC4|\n\nX:2\nK:G\nG4|\n{end_of_abc}"
        val plays = songBackingPlaysOf(ChordProParser.parse(text), text, tabs = null, tunes = mapOf(0 to TUNE)) ?: error("Nothing played")
        assertEquals(SongBackingPlays.TuneText(environment = 0, at = 0), plays.tuneTexts["X:1\nK:C\nC4|\n\nX:2\nK:G\nG4|"])
        assertEquals(SongBackingPlays.TuneText(environment = 0, at = 0), plays.tuneTexts["X:1\nK:C\nC4|"])
        assertEquals(SongBackingPlays.TuneText(environment = 0, at = "X:1\nK:C\nC4|\n\n".length), plays.tuneTexts["X:2\nK:G\nG4|"])
    }

    @Test
    fun `a tune after one left out for this player is the first tune of the text its backing is handed`() {
        val text = ChordProConditionals.resolved(
            "{start_of_abc-piano}\nX:1\nK:C\nC4|\n{end_of_abc}\n{start_of_abc}\nX:2\nK:G\nG4|\n{end_of_abc}",
            listOf("guitar"),
        )
        val plays = songBackingPlaysOf(ChordProParser.parse(text), text, tabs = null, tunes = mapOf(0 to TUNE)) ?: error("Nothing played")
        assertEquals(mapOf("X:2\nK:G\nG4|" to SongBackingPlays.TuneText(environment = 0, at = 0)), plays.tuneTexts)
        assertEquals(setOf(0), plays.heard.filter { it.isTune }.map { it.environment }.toSet())
    }

    @Test
    fun `a verse sung over a tune lights its chords as the tune’s bars are heard`() {
        val sungBars = plays.heard.filter { it.sung == 0 }
        assertEquals(2, sungBars.size)
        assertEquals(1, plays.sungLines.heardAt(sungBars[1], fraction = 0.0)?.chord)
    }

    @Test
    fun `the verse plays in the tune’s meter and is not the tune’s own play`() {
        assertEquals(TimeSignature(3, 4), grids.timeSignatureOfSung(0))
        assertEquals(0, grids.firstBarOfTune(TEXT))
        assertNull(grids.styleOfSung(0)?.name)
    }

    @Test
    fun `a tune’s own style is named on it and played under a verse sung over it`() {
        val styled = SONG.replace("{start_of_abc}\n", "{x_campfire_start_of_style: label=\"Waltz\" time=\"3/4\"}\n{x_campfire_track: kick: x x x}\n{x_campfire_end_of_style}\n{start_of_abc}\n{x_campfire_style: Waltz}\n")
        val grids = songGridBackingOf(songBackingPlaysOf(ChordProParser.parse(styled), styled, tabs = null, tunes = mapOf(0 to TUNE)) ?: error("Nothing played"), builtIns = null)
        assertEquals(SongGridStyle(name = "Waltz", isOwn = true, style = grids.styleOfTune(TEXT)?.style, origin = null), grids.styleOfTune(TEXT))
        assertEquals("Waltz", grids.styleOfSung(0)?.name)
        assertEquals(false, grids.styleOfSung(0)?.isOwn)
    }

    @Test
    fun `a hidden grid is first heard under the verse sung over it and not at the tune numbered as it is`() {
        val song = "{title: Hidden}\n{start_of_abc}\n$TEXT\n{end_of_abc}\n\n{start_of_grid: label=\"Verse\"}\n{x_campfire_hidden}\n| G . . . |\n{end_of_grid}\n\n" +
            "{start_of_verse}\n{x_campfire_over: Verse}\n[G]Sing it now\n{end_of_verse}"
        val grids = songGridBackingOf(songBackingPlaysOf(ChordProParser.parse(song), song, tabs = null, tunes = mapOf(0 to TUNE)) ?: error("Nothing played"), builtIns = null)
        assertNull(grids.firstBarOf(listOf(0)))
        assertEquals(2, grids.firstBarHeardOf(listOf(0)))
    }

    private companion object {
        const val TEXT = "X:1\nT:Theme\nK:G\nG3|D3|]"
        const val SONG = "{title: Sung}\n{start_of_abc}\n$TEXT\n{end_of_abc}\n\n{start_of_verse}\n{x_campfire_over: Theme}\n[G]Sing it [D]now\n{end_of_verse}"
        val TUNE = PlayableTune(
            environment = 0,
            time = "3/4",
            tempo = null,
            bars = listOf("G", "D").mapIndexed { index, chord ->
                GridPlayedBar(chords = listOf(GridPlayedChord(chord, 3.0)), cells = 3, strokes = null, line = 0, bar = index)
            },
            notes = emptyList(),
        )
    }
}
