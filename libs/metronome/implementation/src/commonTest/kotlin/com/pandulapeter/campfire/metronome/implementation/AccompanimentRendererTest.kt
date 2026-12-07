/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import kotlin.test.Test
import kotlin.test.assertEquals

class AccompanimentRendererTest {

    private val renderer = AccompanimentRenderer(SAMPLE_RATE)

    private fun loopOf(vararg tracks: AccompanimentTrack) =
        renderer.loopOf(MetronomePattern(bpm = 120, accompaniment = Accompaniment(tracks.toList(), bars = 1)))!!

    private fun drums(vararg keys: Int) =
        AccompanimentTrack(listOf(AccompanimentHit(0, InstrumentHit(keys.toList(), 100, voice = InstrumentVoice.DRUMS))))

    @Test
    fun `a drum hit of no key the drums have is no hit of the loop`() {
        val loop = loopOf(drums(60), drums(36))
        assertEquals(1, loop.hitsOfBeat(0, 0).size)
        assertEquals(1, loop.sounds.size)
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
