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

import kotlin.test.Test
import kotlin.test.assertEquals

class SimilarGridsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    /** A song of a hidden grid labelled Verse holding [bars], then a verse sung over nothing holding [verse]. */
    private fun song(bars: String, verse: String) = text(
        "{title: Song}",
        "",
        "{start_of_grid: Verse}",
        bars,
        "{x_campfire_hidden}",
        "{end_of_grid}",
        "",
        "{start_of_verse: label=\"Second\"}",
        "{x_campfire_over: none}",
        verse,
        "{end_of_verse}",
    )

    private fun similarOf(text: String) = ChordProSungSections.sectionsOf(text).single().similarGrids

    @Test
    fun `a grid one chord off a section of four is similar`() {
        val similar = similarOf(song(bars = "| G . | C . | D . | G . |", verse = "[G]One [C]two [D]three [Em]four"))
        assertEquals(listOf(1 to 1), similar.map { it.times to it.differences })
    }

    @Test
    fun `a matching grid is matching and not similar`() {
        val text = song(bars = "| G . | C . | D . | G . |", verse = "[G]One [C]two [D]three [G]four")
        val section = ChordProSungSections.sectionsOf(text).single()
        assertEquals(1, section.matchingGrids.size)
        assertEquals(emptyList(), section.similarGrids)
    }

    @Test
    fun `a section of fewer than four chords is similar to nothing`() {
        assertEquals(emptyList(), similarOf(song(bars = "| G . | C . | D . |", verse = "[G]One [C]two [E]three")))
    }

    @Test
    fun `a grid off by more than a quarter of the chords is not similar`() {
        assertEquals(emptyList(), similarOf(song(bars = "| G . | C . | D . | G . |", verse = "[G]One [A]two [B]three [E]four")))
    }

    @Test
    fun `a grid is compared over the passes coming closest`() {
        val verse = "[G]One [C]two [G]three [C]four [G]five [C]six [G]seven [D]eight"
        assertEquals(listOf(2 to 1), similarOf(song(bars = "| G . | C . | G . | C . |", verse = verse)).map { it.times to it.differences })
    }
}
