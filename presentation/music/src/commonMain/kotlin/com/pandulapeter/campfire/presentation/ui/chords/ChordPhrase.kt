/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chords

import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.PhraseHit

/**
 * A chord sheet's shape as a phrase on [voice], from [notes] in strum order (`soundingNotes`) and the second string of
 * each one's course where the instrument has pairs ([partners], `soundingPartners`): an arpeggio string by string, each
 * note ringing on under the ones after it, then, after a breath, every note struck together and left to ring out. A
 * string struck again is damped by the new strike, so each arpeggio note rings until the chord.
 *
 * A held tone ([InstrumentVoice.TONE]) is not struck again: a tone sounded twice at once would beat against itself, so
 * each arpeggio note is held on through where the chord would be struck, all of them ending together.
 */
internal fun chordPhraseOf(notes: List<Int>, partners: List<Int?>, voice: InstrumentVoice): List<PhraseHit> {
    if (notes.isEmpty()) return emptyList()
    val strikeMillis = notes.lastIndex * ARPEGGIO_STEP_MILLIS + CHORD_PAUSE_MILLIS
    val isHeld = voice == InstrumentVoice.TONE
    val endMillis = if (isHeld) strikeMillis + CHORD_RING_MILLIS else strikeMillis
    val coursePartners = partners.takeIf { list -> list.any { it != null } }.orEmpty()
    val arpeggio = notes.mapIndexed { index, note ->
        PhraseHit(
            atMillis = index * ARPEGGIO_STEP_MILLIS,
            hit = InstrumentHit(
                notes = listOf(note),
                durationMillis = endMillis - index * ARPEGGIO_STEP_MILLIS,
                level = ARPEGGIO_LEVEL,
                voice = voice,
                partners = listOfNotNull(coursePartners.getOrNull(index)),
            ),
        )
    }
    if (isHeld) return arpeggio
    return arpeggio + PhraseHit(
        atMillis = strikeMillis,
        hit = InstrumentHit(notes = notes, durationMillis = CHORD_RING_MILLIS, voice = voice, partners = coursePartners),
    )
}

/** Slow enough to hear every string by itself, quick enough that six of them still sound like one chord being spread. */
private const val ARPEGGIO_STEP_MILLIS = 180

/** From the last string of the arpeggio to the chord: the last string heard alone for a moment, as a breath. */
private const val CHORD_PAUSE_MILLIS = 450

private const val CHORD_RING_MILLIS = 2_500

/** A little under the chord's, so the strike lands as the arpeggio's goal rather than one more note. */
private const val ARPEGGIO_LEVEL = 0.85f
