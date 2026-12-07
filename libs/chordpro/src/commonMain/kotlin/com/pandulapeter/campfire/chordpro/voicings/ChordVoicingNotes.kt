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

/**
 * The notes a shape sounds, as MIDI note numbers, in the order a strum reaches them: a fretted shape string by string
 * in [tuning]'s written order (the order its diagram draws them, so a re-entrant ukulele's high g comes first, as the
 * thumb meets it), its muted strings left out, every string raised by [capo], which the shape is fingered above; a
 * keyboard's keys from the lowest up, a slash chord's bass first, from the C an octave under middle C, where the diagram
 * starts. A keyboard takes no capo, so [capo] moves nothing there.
 */
public fun ChordVoicing.soundingNotes(tuning: ChordTuning, capo: Int = 0): List<Int> = when (this) {
    is ChordVoicing.Fretted -> frets.mapIndexedNotNull { string, fret ->
        fret?.let { tuning.strings.getOrNull(string)?.plus(capo)?.plus(it) }
    }
    is ChordVoicing.Keys -> (listOfNotNull(bass) + notes).sorted().map { KEYBOARD_START + it }
}

/** C3, the C an octave under middle C. */
private const val KEYBOARD_START = 48
