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
import kotlin.test.assertTrue

class ChordProSungOverTuneTest {

    @Test
    fun `a verse naming a tune by its title is sung over it as many times as its chords take`() {
        val plays = ChordProPlays.playsOf(ChordProParser.parse(TUNE_SONG), player = null, tunes = mapOf(0 to TUNE))
        assertEquals(listOf(null, 0), plays.map { it.sung })
        val sung = plays.last()
        assertEquals(TUNE, (sung.source as PlayedTune).tune)
        assertEquals(2, sung.times)
        assertEquals(listOf("G", "D", "G", "D"), sung.bars.map { bar -> bar.chords.single().name })
        assertEquals(null, sung.styleName)
        assertEquals("80", sung.tempo)
    }

    @Test
    fun `a tune is found by its section’s label before its title`() {
        val text = TUNE_SONG.replace("{start_of_abc}", "{start_of_abc: label=\"Theme\"}").replace("{x_campfire_over: Amazing Grace}", "{x_campfire_over: theme}")
        assertTrue(ChordProPlays.playsOf(ChordProParser.parse(text), player = null, tunes = mapOf(0 to TUNE)).last().source is PlayedTune)
    }

    @Test
    fun `a grid of the name wins over the tune`() {
        val text = "{start_of_grid: Amazing Grace}\n| G | D |\n{end_of_grid}\n\n$TUNE_SONG"
        val sung = ChordProPlays.playsOf(ChordProParser.parse(text), player = null, tunes = mapOf(0 to TUNE)).single { it.sung != null }
        assertTrue(sung.source is PlayedGrid)
    }

    @Test
    fun `a tune the caller has not heard - or one titled none - is sung over by nothing`() {
        assertTrue(ChordProPlays.playsOf(ChordProParser.parse(TUNE_SONG), player = null).isEmpty())
        val reserved = TUNE_SONG.replace("T:Amazing Grace", "T:None").replace("{x_campfire_over: Amazing Grace}", "{x_campfire_over: none}")
        assertTrue(ChordProPlays.playsOf(ChordProParser.parse(reserved), player = null, tunes = mapOf(0 to TUNE)).none { it.sung != null })
    }

    @Test
    fun `a name that finds a tune is no problem`() {
        assertTrue(ChordProSungSections.problemsOf(TUNE_SONG).findsGrid("amazing grace"))
    }

    @Test
    fun `a tune is offered by the name a directive finds it by unless a grid of that name shadows it`() {
        assertEquals(mapOf(0 to "Amazing Grace"), ChordProSungSections.tuneNamesOf(TUNE_SONG))
        val labelled = TUNE_SONG.replace("{start_of_abc}", "{start_of_abc: label=\"Theme\"}")
        assertEquals(mapOf(0 to "Theme"), ChordProSungSections.tuneNamesOf(labelled))
        assertEquals(emptyMap(), ChordProSungSections.tuneNamesOf("{start_of_grid: Amazing Grace}\n| G | D |\n{end_of_grid}\n\n$TUNE_SONG"))
    }

    private companion object {
        val TUNE = PlayableTune(
            environment = 0,
            time = "3/4",
            tempo = "80",
            bars = listOf("G", "D").mapIndexed { index, chord ->
                GridPlayedBar(chords = listOf(GridPlayedChord(chord, 3.0)), cells = 3, strokes = null, line = 0, bar = index)
            },
            notes = emptyList(),
        )

        val TUNE_SONG = """
            {title: Sung over a tune}

            {start_of_abc}
            X:1
            T:Amazing Grace
            M:3/4
            L:1/4
            K:G
            "G"G3|"D"D3|]
            {end_of_abc}

            {start_of_verse}
            {x_campfire_over: Amazing Grace}
            [G]Amazing [D]grace, [G]how sweet the [D]sound
            {end_of_verse}
        """.trimIndent()
    }
}
