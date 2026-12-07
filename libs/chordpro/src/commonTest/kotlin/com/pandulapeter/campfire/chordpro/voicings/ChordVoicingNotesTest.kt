/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.voicings

import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordVoicingNotesTest {

    @Test
    fun `an open C on the guitar sounds from the fifth string up and leaves the muted one out`() = assertEquals(
        listOf(48, 52, 55, 60, 64),
        ChordVoicing.Fretted(listOf(null, 3, 2, 0, 1, 0)).soundingNotes(ChordTuning.GUITAR),
    )

    @Test
    fun `a capo raises every string so that a D shape under capo two sounds an E`() = assertEquals(
        listOf(52, 59, 64, 68),
        ChordVoicing.Fretted(listOf(null, null, 0, 2, 3, 2)).soundingNotes(ChordTuning.GUITAR, capo = 2),
    )

    @Test
    fun `a tuning other than the standard one sounds its own strings`() = assertEquals(
        listOf(38, 45, 50, 54, 57, 62),
        ChordVoicing.Fretted(List(6) { 0 }).soundingNotes(ChordTuning.GUITAR_OPEN_D),
    )

    @Test
    fun `a ukulele strums its re-entrant high g first as its diagram draws it`() = assertEquals(
        listOf(67, 60, 64, 72),
        ChordVoicing.Fretted(listOf(0, 0, 0, 3)).soundingNotes(ChordTuning.UKULELE),
    )

    @Test
    fun `a keyboard plays its keys low to high from the bass whatever the capo`() = assertEquals(
        listOf(52, 60, 64, 67),
        ChordVoicing.Keys(notes = listOf(19, 12, 16), bass = 4).soundingNotes(ChordTuning.KEYBOARD, capo = 3),
    )
}
