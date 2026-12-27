/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.abc

import kotlin.test.Test
import kotlin.test.assertEquals

class AbcChordGridTest {

    private fun shown(tune: String, vararg notes: Pair<String, Boolean>) = AbcChordGrid.linesOf(tune, notes.associate { (music, isShown) -> tune.indexOf(music) to isShown })

    @Test
    fun `a whole tune is the grid its import writes`() {
        assertEquals(listOf("| G | D |", "| C | % |"), AbcChordGrid.linesOf("$HEADER\"G\"GABc|\"D\"d4|\n\"C\"c4|e4|"))
        assertEquals(emptyList(), AbcChordGrid.linesOf("${HEADER}GABc|d4|"))
        assertEquals(emptyList(), AbcChordGrid.linesOf(""))
    }

    @Test
    fun `a part of a tune has the bars of its notes even where a line of music is cut`() {
        val tune = "$HEADER|:\"G\"GABc|\"D\"d4:|\"C\"c4|e4|]"
        assertEquals(listOf("|: G | D :|"), shown(tune, "GABc" to true, "d4" to true, "c4" to false, "e4" to false))
        assertEquals(listOf(":| C | % |."), shown(tune, "GABc" to false, "d4" to false, "c4" to true, "e4" to true))
    }

    @Test
    fun `a part that starts under a chord held from before names it`() {
        val tune = "$HEADER\"G\"GABc|d4|\n\"C\"c4|"
        assertEquals(listOf("| G |", "| C |"), shown(tune, "GABc" to false, "d4" to true, "c4" to true))
    }

    @Test
    fun `a bar of rests goes with the one before it and a note drawn from its accidental is found`() {
        val tune = "$HEADER\"G\"^GABc|z4|\"C\"c4|"
        assertEquals(listOf("| G | % |"), shown(tune, "^GABc" to true, "c4" to false))
    }

    @Test
    fun `notes of another voice than the chords leave the tune whole`() {
        val tune = "${HEADER}V:1\n\"G\"GABc|\"D\"d4|\nV:2\nG,4|D,4|"
        assertEquals(listOf("| G | D |"), shown(tune, "G,4" to true, "D,4" to false))
    }

    private companion object {
        const val HEADER = "X:1\nM:4/4\nK:G\n"
    }
}
