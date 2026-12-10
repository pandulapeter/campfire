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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PastedLyricsTest {

    private val newSong = "{title: Song}\n\n{start_of_verse}\n\n{end_of_verse}\n"

    @Test
    fun `three stanzas pasted into a new song’s verse become three verses`() {
        val pasted = withLyricsPasted(newSong, block = 0, at = 0, pasted = "One\nTwo\n\nThree\nFour\n\n\nFive\n")!!
        assertFalse(pasted.isConverted)
        assertEquals(
            "{title: Song}\n\n{start_of_verse}\nOne\nTwo\n{end_of_verse}\n\n{start_of_verse}\nThree\nFour\n{end_of_verse}\n\n" +
                "{start_of_verse}\nFive\n{end_of_verse}\n",
            pasted.text,
        )
    }

    @Test
    fun `the first stanza goes after the line pasted at and the rest after its part`() {
        val song = "{title: Song}\n\n{start_of_verse}\nA\nB\n{end_of_verse}\n\n{start_of_chorus}\nC\n{end_of_chorus}\n"
        val pasted = withLyricsPasted(song, block = 0, at = 1, pasted = "x [y]\n\nz")!!
        assertEquals(
            "{title: Song}\n\n{start_of_verse}\nA\nx y\nB\n{end_of_verse}\n\n{start_of_verse}\nz\n{end_of_verse}\n\n" +
                "{start_of_chorus}\nC\n{end_of_chorus}\n",
            pasted.text,
        )
    }

    @Test
    fun `a chord sheet pasted has its chords set into the words`() {
        val pasted = withLyricsPasted(newSong, block = 0, at = 0, pasted = "G        C\nPaper boat on the river\nD\nDrifting\n")!!
        assertTrue(pasted.isConverted)
        assertEquals("{title: Song}\n\n{start_of_verse}\n[G]Paper boa[C]t on the river\n[D]Drifting\n{end_of_verse}\n", pasted.text)
    }

    @Test
    fun `a chord sheet with headings brings its sections and leaves no empty verse`() {
        val pasted = withLyricsPasted(newSong, block = 0, at = 0, pasted = "[Verse 1]\nG       C\nPaper boat on the river\n\n[Chorus]\nC       G\nSing it loud and clear\n")!!
        assertTrue(pasted.isConverted)
        assertEquals(
            "{title: Song}\n\n{start_of_verse: Verse 1}\n[G]Paper bo[C]at on the river\n{end_of_verse}\n\n" +
                "{start_of_chorus: Chorus}\n[C]Sing it [G]loud and clear\n{end_of_chorus}\n",
            pasted.text,
        )
    }

    @Test
    fun `nothing but blank lines pastes nothing`() {
        assertEquals(null, withLyricsPasted(newSong, block = 0, at = 0, pasted = "\n \n"))
    }
}
