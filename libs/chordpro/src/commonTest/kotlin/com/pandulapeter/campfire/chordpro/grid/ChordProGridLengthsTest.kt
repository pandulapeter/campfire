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

import com.pandulapeter.campfire.chordpro.grid.ChordProGridLengths.Refusal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProGridLengthsTest {

    private fun grid(vararg lines: String) = "{title: Song}\n{start_of_grid: Verse}\n${lines.joinToString("\n")}\n{end_of_grid}\n"

    private fun shorter(vararg lines: String) = ChordProGridLengths.withChordsShorter(grid(*lines), environment = 0)

    private fun longer(vararg lines: String) = ChordProGridLengths.withChordsLonger(grid(*lines), environment = 0)

    @Test
    fun `half as long merges each two bars into one counted as before`() {
        assertEquals(grid("| C . D . |"), shorter("| C . . . | D . . . |"))
    }

    @Test
    fun `twice as long writes each bar as two and gives each half a cell`() {
        assertEquals(grid("| C . . . | D . . . |"), longer("| C . D . |"))
        assertEquals(grid("| C G | D . |"), longer("| C~G D |"))
    }

    @Test
    fun `a chord on every cell becomes halves and then finer cells`() {
        assertEquals(grid("| C~D E~F G~A B~C |"), shorter("| C D E F | G A B C |"))
        assertEquals(grid("| C~D E~F G~A B~C D~E F~G A~B C~D |"), shorter("| C~D E~F G~A B~C | D~E F~G A~B C~D |"))
    }

    @Test
    fun `either way and back gives the text as written`() {
        val lines = arrayOf("|: C . . G | Am . F . | Dm . | G . |", "| C . | % | F . | G . :|")
        assertEquals(grid(*lines), ChordProGridLengths.withChordsShorter(longer(*lines), environment = 0))
        val pairs = arrayOf("| C . . . | D . . . | Em . . . | Em . . . |")
        assertEquals(grid(*pairs), ChordProGridLengths.withChordsLonger(shorter(*pairs), environment = 0))
    }

    @Test
    fun `repeat signs voltas counts and margins stay where they stand`() {
        assertEquals(grid("|: C . . . | D . . . :| x3"), longer("|: C . D . :| x3"))
        assertEquals(grid("| C . G . |1 D . A . :|2 E . E . |"), shorter("| C . . . | G . . . |1 D . . . | A . . . :|2 E . . . | E . . . |"))
    }

    @Test
    fun `signs keep their meaning`() {
        assertEquals(grid("| C . | . . | %% | |"), longer("| C . | % |"))
        assertEquals(grid("| C D | % | |"), shorter("| C . | D . | %% | | | |"))
    }

    @Test
    fun `a two bar repeat twice as long is written out`() {
        assertEquals(grid("| C . | . . | D . | . . |", "| C . | . . | D . | . . |"), longer("| C . | D . | %% | |"))
    }

    @Test
    fun `bars of different counts are merged in as many cells as both need`() {
        assertEquals(grid("| C G D . |"), shorter("| C G | D . . . |"))
    }

    @Test
    fun `half as long is refused for an odd number of bars or a sign inside a pair`() {
        assertEquals(Refusal.UNPAIRED_BARS, ChordProGridLengths.shorterRefusalOf(grid("| C | D | E |"), environment = 0))
        assertEquals(Refusal.UNPAIRED_BARS, ChordProGridLengths.shorterRefusalOf(grid("| C :| D |"), environment = 0))
        assertEquals(grid("| C | D | E |"), shorter("| C | D | E |"))
        assertNull(ChordProGridLengths.shorterRefusalOf(grid("| C | D |", "| E | F |"), environment = 0))
    }

    @Test
    fun `a strum row and a cell of three chords are refused`() {
        val strummed = grid("| C . D . |", "|S d u d u |")
        assertEquals(Refusal.STRUM_ROW, ChordProGridLengths.longerRefusalOf(strummed, environment = 0))
        assertEquals(strummed, ChordProGridLengths.withChordsLonger(strummed, environment = 0))
        assertEquals(Refusal.SPLIT_CELL, ChordProGridLengths.longerRefusalOf(grid("| C~G~D . |"), environment = 0))
    }

    @Test
    fun `only the grid named is rewritten`() {
        val text = grid("| C . . . | D . . . |") + "{start_of_grid}\n| E . . . | F . . . |\n{end_of_grid}\n"
        assertEquals(grid("| C . . . | D . . . |") + "{start_of_grid}\n| E . F . |\n{end_of_grid}\n", ChordProGridLengths.withChordsShorter(text, environment = 1))
    }
}
