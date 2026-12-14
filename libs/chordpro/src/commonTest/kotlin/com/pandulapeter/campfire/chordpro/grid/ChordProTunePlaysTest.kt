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

class ChordProTunePlaysTest {

    private val song = ChordProParser.parse(
        """
        {title: Tunes}
        {tempo: 100}
        {start_of_grid}
        | C . . . |
        {end_of_grid}
        {start_of_abc}
        X:1
        K:G
        G4|
        {end_of_abc}
        {transpose: 2}
        {start_of_abc}
        X:1
        K:D
        D4|
        {end_of_abc}
        """.trimIndent(),
    )

    @Test
    fun `the song’s tunes are numbered in order with the key change each stands after`() {
        assertEquals(listOf(WrittenTune("X:1\nK:G\nG4|", 0), WrittenTune("X:1\nK:D\nD4|", 2)), ChordProTunes.tunesOf(song))
    }

    @Test
    fun `a tune plays at its place where the caller heard it`() {
        val plays = ChordProPlays.playsOf(song, player = null, tunes = mapOf(1 to tune(1)))
        assertEquals(listOf(PlayedGrid::class, PlayedTune::class), plays.map { it.source::class })
        assertEquals(1, plays.last().source.environment)
        assertEquals("100", plays.last().tempo)
        assertEquals(2, plays.last().bars.size)
    }

    @Test
    fun `a tune plays at its own tempo where no tempo is in force`() {
        val song = ChordProParser.parse("{title: Tune}\n{start_of_abc}\nX:1\nK:C\nC4|\n{end_of_abc}")
        assertEquals("90", ChordProPlays.playsOf(song, player = null, tunes = mapOf(0 to tune(0))).single().tempo)
    }

    @Test
    fun `without tunes the plays are the grids’ alone`() {
        assertEquals(1, ChordProPlays.playsOf(song, player = null).size)
    }

    @Test
    fun `a verse holding a tune is sung over its grid and plays its own grids and tune in line order`() {
        val sungOver = ChordProParser.parse(
            """
            {start_of_grid: Solo}
            {x_campfire_hidden}
            | C . . . |
            {end_of_grid}
            {start_of_verse}
            {x_campfire_over: Solo}
            [C]Sung line
            {start_of_abc}
            X:1
            K:G
            G4|
            {end_of_abc}
            {end_of_verse}
            """.trimIndent(),
        )
        val sungPlays = ChordProPlays.playsOf(sungOver, player = null, tunes = mapOf(0 to tune(0)))
        assertEquals(listOf(PlayedGrid::class, PlayedTune::class), sungPlays.map { it.source::class })
        assertEquals(listOf(true, false), sungPlays.map { it.sung != null })
        val withGrid = ChordProParser.parse("{start_of_verse}\n[C]la\n{start_of_abc}\nX:1\nK:G\nG4|\n{end_of_abc}\n{start_of_grid}\n| G . . . |\n{end_of_grid}\n{end_of_verse}")
        val plays = ChordProPlays.playsOf(withGrid, player = null, tunes = mapOf(0 to tune(0)))
        assertEquals(listOf(PlayedTune::class, PlayedGrid::class), plays.map { it.source::class })
    }

    @Test
    fun `a section that is wholly a tune plays only its tune`() {
        val song = ChordProParser.parse(
            "{start_of_grid: Solo}\n| C . . . |\n{end_of_grid}\n{start_of_abc}\n{x_campfire_over: Solo}\nX:1\nK:G\nG4|\n{end_of_abc}",
        )
        val plays = ChordProPlays.playsOf(song, player = null, tunes = mapOf(0 to tune(0)))
        assertEquals(listOf(PlayedGrid::class, PlayedTune::class), plays.map { it.source::class })
        assertEquals(listOf(null, null), plays.map { it.sung })
    }

    @Test
    fun `a tune cut by a comment plays once`() {
        val song = ChordProParser.parse(
            "{start_of_abc}\nX:1\n{comment: Twice}\nK:G\nG4|\n{end_of_abc}\n{start_of_abc}\nX:2\nK:D\nD4|\n{end_of_abc}",
        )
        val plays = ChordProPlays.playsOf(song, player = null, tunes = mapOf(0 to tune(0), 1 to tune(1)))
        assertEquals(listOf(0, 1), plays.map { it.source.environment })
    }

    private fun tune(environment: Int) = PlayableTune(
        environment = environment,
        time = "4/4",
        tempo = "90",
        bars = List(2) { GridPlayedBar(chords = listOf(GridPlayedChord("D", 4.0)), cells = 4, strokes = null, line = 0, bar = it) },
        notes = emptyList(),
    )
}
