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

import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.TuneNote
import kotlin.test.Test
import kotlin.test.assertEquals

class TuneNotesHeardTest {

    private fun heardAt(bar: Int, beat: Double, beatHeard: Int = beat.toInt()) =
        tuneNotesHeardAt(TUNE, bar, fraction = (beat / 3).toFloat(), beatEnd = (beatHeard + 1) / 3f, meterBeats = 3)

    @Test
    fun `a long note is heard through its beats`() {
        assertEquals(setOf(10), heardAt(bar = 1, beat = 0.0))
        assertEquals(setOf(10), heardAt(bar = 1, beat = 1.7))
    }

    @Test
    fun `each note of a beat is heard in its turn`() {
        assertEquals(setOf(12), heardAt(bar = 1, beat = 2.0))
        assertEquals(setOf(12), heardAt(bar = 1, beat = 2.4))
        assertEquals(setOf(14), heardAt(bar = 1, beat = 2.5))
    }

    @Test
    fun `the last note of a beat is heard until the next beat is`() {
        assertEquals(setOf(14), heardAt(bar = 1, beat = 3.0, beatHeard = 2))
        assertEquals(setOf(10), heardAt(bar = 1, beat = 2.0, beatHeard = 1))
    }

    @Test
    fun `a pickup is heard on the last beats of its bar`() {
        assertEquals(setOf(5), heardAt(bar = 0, beat = 2.0))
        assertEquals(emptySet(), heardAt(bar = 0, beat = 0.0))
        assertEquals(emptySet(), heardAt(bar = 0, beat = 2.0, beatHeard = 1))
    }

    @Test
    fun `nothing is heard in a rest until the note after it`() {
        assertEquals(emptySet(), heardAt(bar = 2, beat = 0.0))
        assertEquals(setOf(20), heardAt(bar = 2, beat = 0.5))
    }

    private companion object {
        fun bar(index: Int, beats: Int? = null, isPickup: Boolean = false) =
            GridPlayedBar(chords = listOf(GridPlayedChord("G", 3.0)), cells = 3, strokes = null, line = 0, bar = index, beats = beats, isPickup = isPickup)

        val TUNE = PlayableTune(
            environment = 0,
            time = "3/4",
            tempo = null,
            bars = listOf(bar(0, beats = 1, isPickup = true), bar(1), bar(2)),
            notes = listOf(
                TuneNote(bar = 0, beat = 0.0, beats = 1.0, midiNote = 62, offset = 5),
                TuneNote(bar = 1, beat = 0.0, beats = 2.0, midiNote = 67, offset = 10),
                TuneNote(bar = 1, beat = 2.0, beats = 0.5, midiNote = 71, offset = 12),
                TuneNote(bar = 1, beat = 2.5, beats = 0.5, midiNote = 67, offset = 14),
                TuneNote(bar = 2, beat = 0.5, beats = 2.5, midiNote = 64, offset = 20),
            ),
        )
    }
}
