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
import kotlin.math.abs
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

/** A backing as the ear gets it: its loop rendered, placed, and mixed into PCM by the stream. */
class AccompanimentMixTest {

    @Test
    fun `a closed hi-hat cuts only the open hat of a hit and not the drums struck with it`() {
        val closed = AccompanimentHit(240, drums(42))
        val struckTogether = mix(AccompanimentHit(0, drums(36, 46)), closed)
        // The kick of a hit of two drums has the hit's peak shared by the square root of two.
        val kickAlone = mix(AccompanimentHit(0, drums(36, level = 0.5f.pow(0.25f))), closed)
        val cutEnds = 12_000 + (ClickMixer.OPEN_HAT_CUT_SECONDS * SAMPLE_RATE).toInt()
        assertTrue((cutEnds until SAMPLE_RATE).all { abs(struckTogether[it] - kickAlone[it]) <= 1 })
        assertTrue((cutEnds until 20_000).any { struckTogether[it] != 0.toShort() })
    }

    private fun drums(vararg keys: Int, level: Float = 1f) = InstrumentHit(keys.toList(), 100, level, InstrumentVoice.DRUMS)

    /** One second of a one-bar loop of [hits] at 120 bpm, its clicks off. */
    private fun mix(vararg hits: AccompanimentHit): ShortArray {
        val accompaniment = Accompaniment(listOf(AccompanimentTrack(hits.toList())), bars = 1)
        val stream = ClickStream(SAMPLE_RATE, MetronomePattern(bpm = 120, accompaniment = accompaniment, isClickSounding = false))
        return ShortArray(SAMPLE_RATE).also { stream.renderPcm(it, it.size) }
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
