/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.GridToken
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProTabChordsTest {

    private fun rows(vararg lines: String, notation: ChordNotation = ChordNotation.STANDARD, shownLines: Set<Int>? = null) = ChordProTabChords.rowsOf(lines.toList(), notation, shownLines).map { row ->
        row.joinToString(" ") { token ->
            when (token) {
                is GridToken.Bar -> token.text
                is GridToken.Chord -> token.name
                GridToken.Beat -> "."
                is GridToken.Repeat -> token.text
                is GridToken.Strum -> token.text
                is GridToken.Text -> token.text
            }
        }
    }

    @Test
    fun `each name is in the bar it is written over`() {
        assertEquals(listOf("| Am | C D | % |"), rows("  Am    C  D", "e|-0---|-0---|-0---|", "B|-1---|-1---|-1---|"))
        assertEquals(listOf("| . | Am |"), rows("        Am", "e|-0---|-0---|", "B|-1---|-1---|"))
    }

    @Test
    fun `repeats and a count are kept`() = assertEquals(listOf("|: Am | C :| x3"), rows("   Am     C", "e|:-0---|-0---:|  x3", "B|:-1---|-1---:|"))

    @Test
    fun `a staff without bar lines and names without a staff are listed in order`() {
        assertEquals(listOf("Am C"), rows("  Am    C", "e|-0-----0---", "B|-1-----1---"))
        assertEquals(listOf("Am C"), rows("Am      C", "Some words here"))
    }

    @Test
    fun `systems written one under the other are a row each and one without names has none`() = assertEquals(
        listOf("| Am |", "| G | % |"),
        rows("  Am", "e|-0---|", "B|-1---|", "  G", "e|-3---|-3---|", "B|-0---|-0---|", "e|-3---|", "B|-0---|"),
    )

    @Test
    fun `the systems with a line shown are a row each and say nothing of the chord before them`() {
        val lines = arrayOf("  Am    G", "e|-0---|-3---|", "        C", "e|-0---|-1---|", "  N.C.", "e|-x---|")
        assertEquals(listOf("| Am | G |", "| % | C |"), rows(*lines))
        assertEquals(listOf("| Am | G |"), rows(*lines, shownLines = setOf(1)))
        assertEquals(listOf("| . | C |"), rows(*lines, shownLines = setOf(3, 4, 5)))
        assertEquals(emptyList(), rows(*lines, shownLines = setOf(4, 5)))
    }

    @Test
    fun `words and hammer-ons over a staff are no chords`() {
        assertEquals(emptyList(), rows("  let ring", "e|-0---|", "B|-1---|"))
        assertEquals(emptyList(), rows("  B  B", "e|-0---|", "B|-1---|"))
        assertEquals(emptyList(), rows("e|-0---|", "B|-1---|"))
    }

    @Test
    fun `names are read in the notation the page shows`() = assertEquals(listOf("| Lam | Sol |"), rows("  Lam   Sol", "e|-0---|-3---|", "B|-1---|-0---|", notation = ChordNotation.LATIN))
}
