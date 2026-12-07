/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.scales

import com.pandulapeter.campfire.chordpro.scales.Scale
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.PhraseHit

/**
 * The notes the scale sheet plays [scale] in from [root] (a pitch class, 0 for C), as MIDI note numbers: once up from
 * the root in the octave over middle C and on to the root an octave higher, where every instrument's notes are heard
 * clearly through a phone's speaker; the player moves it an octave down for an instrument that needs it
 * (`scaleOctaveShift`).
 */
internal fun scaleToneNotes(scale: Scale, root: Int): List<Int> {
    val start = MIDDLE_C + root.mod(12)
    return scale.intervals.map { start + it } + (start + 12)
}

/**
 * The scale sheet's [notes] as a phrase on [voice], each with the second string of its course where the instrument has
 * pairs ([partners], `scalePartnersOf`): plucked one after the other every [SCALE_NOTE_MILLIS], each damped as the next
 * is struck (its release ringing briefly under it, as a string stopped by the next finger does), the last left to ring.
 * The first comes [SCALE_NOTE_LEAD_MILLIS] in, so that the circle cued that long before each note has the time to travel
 * to the first one too.
 */
internal fun scalePhraseOf(notes: List<Int>, partners: List<Int?>, voice: InstrumentVoice): List<PhraseHit> =
    notes.mapIndexed { index, note ->
        PhraseHit(
            atMillis = SCALE_NOTE_LEAD_MILLIS + index * SCALE_NOTE_MILLIS,
            hit = InstrumentHit(
                notes = listOf(note),
                durationMillis = if (index == notes.lastIndex) SCALE_LAST_NOTE_MILLIS else SCALE_NOTE_MILLIS,
                voice = voice,
                partners = listOfNotNull(partners.getOrNull(index)),
            ),
        )
    }

/**
 * How long the scale sheet's circle takes to reach a degree, and so how long before its note is heard each degree is
 * shown: the note sounds as the circle arrives, as if the circle struck it, never while it is still on its way.
 */
internal const val SCALE_NOTE_LEAD_MILLIS = 90

private const val SCALE_NOTE_MILLIS = 250
private const val SCALE_LAST_NOTE_MILLIS = 1_200

private const val MIDDLE_C = 60
