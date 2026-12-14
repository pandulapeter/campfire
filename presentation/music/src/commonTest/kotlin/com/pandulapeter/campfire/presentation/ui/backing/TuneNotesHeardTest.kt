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

    @Test
    fun `the note sounding as the beat starts is heard - a long one through its beats`() {
        assertEquals(setOf(10), tuneNotesHeardAt(TUNE, bar = 1, beatIndex = 0, meterBeats = 3))
        assertEquals(setOf(10), tuneNotesHeardAt(TUNE, bar = 1, beatIndex = 1, meterBeats = 3))
        assertEquals(setOf(12), tuneNotesHeardAt(TUNE, bar = 1, beatIndex = 2, meterBeats = 3))
    }

    @Test
    fun `a pickup is heard on the last beats of its bar`() {
        assertEquals(setOf(5), tuneNotesHeardAt(TUNE, bar = 0, beatIndex = 2, meterBeats = 3))
        assertEquals(emptySet(), tuneNotesHeardAt(TUNE, bar = 0, beatIndex = 0, meterBeats = 3))
    }

    @Test
    fun `a beat opening on a rest lights the note starting within it`() {
        assertEquals(setOf(20), tuneNotesHeardAt(TUNE, bar = 2, beatIndex = 0, meterBeats = 3))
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
