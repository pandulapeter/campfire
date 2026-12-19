/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.TuneNote
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import kotlin.test.Test
import kotlin.test.assertEquals

class TuneBeatHeardTest {

    // A tune ending in a note tied over its last bar line (`C3-|C3|]`): the last bar has no note of its own.
    private val tune = PlayableTune(
        environment = 0,
        time = "3/4",
        tempo = null,
        bars = (0..2).map { GridPlayedBar(chords = listOf(GridPlayedChord("C", 3.0)), cells = 3, strokes = null, line = 0, bar = it, beats = null, isPickup = false) },
        notes = listOf(
            TuneNote(bar = 0, beat = 0.0, beats = 3.0, midiNote = 67, offset = 4),
            TuneNote(bar = 1, beat = 0.0, beats = 6.0, midiNote = 60, offset = 9),
        ),
    )
    private val beat = MetronomeBeat(beatIndex = 0, barIndex = 0, level = BeatLevel.ACCENT, isSubdivision = false, accompanimentBar = 0)

    private fun barNotes(bar: Int, pieceStart: Int = 0, length: Int = 20) = TuneBeatHeard(tune, bar, pieceStart, length, beat, isHeld = false).barNotes

    @Test
    fun `a bar is lit by its own notes`() {
        assertEquals(setOf(4), barNotes(0))
        assertEquals(setOf(9), barNotes(1))
    }

    @Test
    fun `a bar a tie is held through keeps the light on the bar the note was struck in`() {
        assertEquals(setOf(9), barNotes(2))
    }

    @Test
    fun `a bar holding a note of another piece lights nothing of this one`() {
        assertEquals(emptySet(), barNotes(2, pieceStart = 10, length = 10))
    }
}
