/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.presentation.ui.chords.model.songChordsOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordCellsTest {

    private val chords = songChordsOf(ChordProParser.parse("[G]la [C]la"), ChordNotation.STANDARD, ChordTuning.GUITAR)

    @Test
    fun `chords collected for another tuning of the instrument give no cells`() {
        assertNull(chordCellsOf(chords, ChordTuning.GUITAR, ChordTuning.GUITAR_DROP_D, emptyMap()))
    }

    @Test
    fun `chords collected for the tuning drawn give its cells`() {
        assertEquals(
            chordCellsOf(chords, ChordTuning.GUITAR, emptyMap()),
            chordCellsOf(chords, ChordTuning.GUITAR, ChordTuning.GUITAR, emptyMap()),
        )
    }

    @Test
    fun `chords collected for another instrument give no cells`() {
        assertNull(chordCellsOf(chords, ChordTuning.GUITAR, ChordTuning.UKULELE, emptyMap()))
    }

    @Test
    fun `chords collected without a tuning give no cells in any tuning`() {
        assertNull(chordCellsOf(chords, null, ChordTuning.GUITAR, emptyMap()))
        assertNull(chordCellsOf(chords, null, ChordTuning.UKULELE, emptyMap()))
    }

    @Test
    fun `a diagram placed in the song is found by a name only the song’s definition gives`() {
        val song = ChordProParser.parse("{define: G* frets 3 x 0 0 3 3}\n[G*]la\n{chord: G*}\n{chord: G}")
        assertEquals(listOf(0, 1), placedChordsOf(song, songChordsOf(song, ChordNotation.STANDARD, ChordTuning.GUITAR)))
    }

    @Test
    fun `a chord drawn where it stands is left out of the Chords section`() {
        val cells = chordCellsOf(chords, ChordTuning.GUITAR, emptyMap())
        val placed = RenderSection.Chords(cells = cells.take(1), places = listOf(0))
        assertEquals(cells.drop(1), withoutPlacedCells(cells, listOf(placed)))
        assertEquals(cells, withoutPlacedCells(cells, listOf(RenderSection.Chords(cells = cells))))
    }

    @Test
    fun `a definition for another instrument stays beside a placed diagram of its name`() {
        val song = ChordProParser.parse("{define-ukulele: G frets 0 2 3 2}\n{define: G frets 3 2 0 0 3 3}\n{chord: G}")
        val definitions = definitionCellsOf(song, ChordNotation.STANDARD)
        val placed = RenderSection.Chords(cells = definitions.filter { it.tuning == ChordTuning.GUITAR }, places = listOf(0))
        assertEquals(definitions.filter { it.tuning != ChordTuning.GUITAR }, withoutPlacedCells(definitions, listOf(placed)))
    }
}
