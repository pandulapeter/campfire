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

/**
 * Renders a hit on the voice it names: the one place an [InstrumentVoice] becomes a synthesizer and its parameters. A
 * voice without strings sounds a course's partners as notes of their own (the drums as keys of their own). An
 * accompaniment's hits are then given the reverb's [reverbSendOf] their voice ([AccompanimentRenderer]); a phrase's play
 * dry.
 */
internal object InstrumentSynthesizer {

    fun render(hit: InstrumentHit, referencePitch: Int, sampleRate: Int): FloatArray = when (hit.voice) {
        InstrumentVoice.GUITAR -> pluck(hit, referencePitch, PluckVoice.GUITAR, sampleRate)
        InstrumentVoice.UKULELE -> pluck(hit, referencePitch, PluckVoice.UKULELE, sampleRate)
        InstrumentVoice.MANDOLIN -> pluck(hit, referencePitch, PluckVoice.MANDOLIN, sampleRate)
        InstrumentVoice.BANJO -> pluck(hit, referencePitch, PluckVoice.BANJO, sampleRate)
        InstrumentVoice.BASS -> pluck(hit, referencePitch, PluckVoice.BASS, sampleRate)
        InstrumentVoice.PIZZICATO -> pluck(hit, referencePitch, PluckVoice.PIZZICATO, sampleRate)
        InstrumentVoice.ELECTRIC_PIANO -> FmSynthesizer.render(hit.allNotes(), referencePitch, hit.durationMillis, FmVoice.ELECTRIC_PIANO, sampleRate)
        InstrumentVoice.TONE -> ToneSynthesizer.render(hit.allNotes(), referencePitch, hit.durationMillis, sampleRate)
        InstrumentVoice.PAD -> PadSynthesizer.render(hit.allNotes(), referencePitch, hit.durationMillis, sampleRate)
        InstrumentVoice.DRUMS -> DrumSynthesizer.render(hit.allNotes(), sampleRate)
    }

    private fun pluck(hit: InstrumentHit, referencePitch: Int, voice: PluckVoice, sampleRate: Int) =
        PluckSynthesizer.render(hit.notes, referencePitch, hit.durationMillis, voice, sampleRate, hit.partners)

    private fun InstrumentHit.allNotes() = notes + partners.filterNotNull()

    /**
     * How much of a voice reaches the accompaniment's reverb: most of a pad, which sounds thin without its room, little of
     * the bass and the drums, whose low end a room only muddies.
     */
    fun reverbSendOf(voice: InstrumentVoice) = when (voice) {
        InstrumentVoice.GUITAR, InstrumentVoice.UKULELE, InstrumentVoice.MANDOLIN, InstrumentVoice.PIZZICATO -> 0.25f
        InstrumentVoice.BANJO -> 0.2f
        InstrumentVoice.BASS -> 0.05f
        InstrumentVoice.ELECTRIC_PIANO -> 0.3f
        InstrumentVoice.TONE -> 0.2f
        InstrumentVoice.PAD -> 0.45f
        InstrumentVoice.DRUMS -> 0.15f
    }
}
