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

import com.pandulapeter.campfire.chordpro.scales.Scales
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScaleTonesTest {

    @Test
    fun `a scale is played up from its root over middle C and ends on the octave`() {
        val major = Scales.fromId("major")!!
        assertEquals(listOf(62, 64, 66, 67, 69, 71, 73, 74), scaleToneNotes(major, root = 2))
    }

    @Test
    fun `a scale on B starts over middle C and climbs past the next C`() {
        val pentatonic = Scales.fromId("minor_pentatonic")!!
        assertEquals(listOf(71, 74, 76, 78, 81, 83), scaleToneNotes(pentatonic, root = 11))
    }

    @Test
    fun `a scale’s notes are plucked one at a time at a steady pace after the circle’s lead`() {
        val hits = scalePhraseOf(listOf(60, 62, 64), emptyList(), InstrumentVoice.GUITAR)
        assertEquals(listOf(listOf(60), listOf(62), listOf(64)), hits.map { it.hit.notes })
        assertEquals(SCALE_NOTE_LEAD_MILLIS, hits.first().atMillis)
        val steps = hits.zipWithNext { a, b -> b.atMillis - a.atMillis }
        assertEquals(1, steps.toSet().size)
    }

    @Test
    fun `each note but the last is damped as the next is struck and the last rings longer`() {
        val hits = scalePhraseOf(listOf(60, 62, 64), emptyList(), InstrumentVoice.GUITAR)
        hits.zipWithNext().forEach { (a, b) -> assertEquals(b.atMillis, a.atMillis + a.hit.durationMillis) }
        assertTrue(hits.last().hit.durationMillis > hits.first().hit.durationMillis)
    }

    @Test
    fun `each note is struck with its course’s second string in the voice asked for`() {
        val hits = scalePhraseOf(listOf(60, 62, 64), listOf(60, 62, 64), InstrumentVoice.MANDOLIN)
        assertEquals(listOf(listOf(60), listOf(62), listOf(64)), hits.map { it.hit.partners })
        assertTrue(hits.all { it.hit.voice == InstrumentVoice.MANDOLIN })
    }
}
