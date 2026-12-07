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

import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice

/** Renders a hit on the voice it names: the one place an [InstrumentVoice] becomes a synthesizer and its parameters. */
internal object InstrumentSynthesizer {

    fun render(hit: InstrumentHit, referencePitch: Int, sampleRate: Int): FloatArray = when (hit.voice) {
        InstrumentVoice.GUITAR -> PluckSynthesizer.render(hit.notes, referencePitch, hit.durationMillis, PluckVoice.GUITAR, sampleRate)
    }
}
