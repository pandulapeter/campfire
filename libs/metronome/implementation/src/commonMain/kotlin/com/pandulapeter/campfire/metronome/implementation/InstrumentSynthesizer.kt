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

    fun render(hit: InstrumentHit, referencePitch: Int, sampleRate: Int): FloatArray = when (val voice = hit.voice) {
        InstrumentVoice.GUITAR, InstrumentVoice.UKULELE, InstrumentVoice.MANDOLIN, InstrumentVoice.BANJO, InstrumentVoice.BASS, InstrumentVoice.PIZZICATO ->
            PluckSynthesizer.render(hit.notes, referencePitch, hit.durationMillis, pluckVoiceOf(voice), sampleRate, hit.partners)
        InstrumentVoice.ELECTRIC_PIANO -> FmSynthesizer.render(hit.allNotes(), referencePitch, hit.durationMillis, FmVoice.ELECTRIC_PIANO, sampleRate)
        InstrumentVoice.TONE -> ToneSynthesizer.render(hit.allNotes(), referencePitch, hit.durationMillis, sampleRate)
        InstrumentVoice.PAD -> PadSynthesizer.render(hit.allNotes(), referencePitch, hit.durationMillis, sampleRate)
        InstrumentVoice.ORGAN -> OrganSynthesizer.render(hit.allNotes(), referencePitch, hit.durationMillis, sampleRate)
        InstrumentVoice.VIBRAPHONE, InstrumentVoice.MARIMBA ->
            MalletSynthesizer.render(hit.allNotes(), referencePitch, hit.durationMillis, malletVoiceOf(voice), sampleRate)
        InstrumentVoice.DRUMS -> DrumSynthesizer.render(hit.allNotes(), sampleRate)
    }

    /**
     * How long a hit on [voice] takes to fall silent once its duration is over: the release its synthesizer renders, which
     * the mixer applies instead where it damps a hit rendered longer than it plays. Zero for the drums, never damped.
     */
    fun releaseSecondsOf(voice: InstrumentVoice) = when (voice) {
        InstrumentVoice.GUITAR, InstrumentVoice.UKULELE, InstrumentVoice.MANDOLIN, InstrumentVoice.BANJO, InstrumentVoice.BASS, InstrumentVoice.PIZZICATO ->
            pluckVoiceOf(voice).releaseSeconds
        InstrumentVoice.ELECTRIC_PIANO -> FmVoice.ELECTRIC_PIANO.releaseSeconds
        InstrumentVoice.TONE -> ToneSynthesizer.RELEASE_SECONDS
        InstrumentVoice.PAD -> PadSynthesizer.RELEASE_SECONDS
        InstrumentVoice.ORGAN -> OrganSynthesizer.RELEASE_SECONDS
        InstrumentVoice.VIBRAPHONE, InstrumentVoice.MARIMBA -> malletVoiceOf(voice).releaseSeconds
        InstrumentVoice.DRUMS -> 0.0
    }

    /**
     * The longest a hit on [voice] is worth rendering before its release: a struck voice's ring (a string's, or the
     * electric piano's or a bar's at its lowest), after which it has died away by itself, and [LONGEST_HELD_MILLIS] for a held one,
     * past which it is released where it was rendered. Zero for the drums, which ring their own lengths.
     */
    fun longestRingMillisOf(voice: InstrumentVoice) = when (voice) {
        InstrumentVoice.GUITAR, InstrumentVoice.UKULELE, InstrumentVoice.MANDOLIN, InstrumentVoice.BANJO, InstrumentVoice.BASS, InstrumentVoice.PIZZICATO ->
            (pluckVoiceOf(voice).ringSeconds * 1_000).toInt()
        InstrumentVoice.ELECTRIC_PIANO -> (FmVoice.ELECTRIC_PIANO.ringSeconds * FmSynthesizer.MAX_RING_SCALE * 1_000).toInt()
        InstrumentVoice.VIBRAPHONE, InstrumentVoice.MARIMBA -> (malletVoiceOf(voice).ringSeconds * MalletSynthesizer.MAX_RING_SCALE * 1_000).toInt()
        InstrumentVoice.TONE, InstrumentVoice.PAD, InstrumentVoice.ORGAN -> LONGEST_HELD_MILLIS
        InstrumentVoice.DRUMS -> 0
    }

    /**
     * How fast a note on [voice] dies away by itself, in decibels a second: a string's ring as it is heard (the electric
     * piano's and a bar's at middle C), and nothing for a held voice. The drums are never damped.
     */
    fun ringDecayDbPerSecondOf(voice: InstrumentVoice) = when (voice) {
        InstrumentVoice.GUITAR, InstrumentVoice.UKULELE, InstrumentVoice.MANDOLIN, InstrumentVoice.BANJO, InstrumentVoice.BASS, InstrumentVoice.PIZZICATO ->
            pluckVoiceOf(voice).decayDbPerSecond
        InstrumentVoice.ELECTRIC_PIANO -> 60 / FmVoice.ELECTRIC_PIANO.ringSeconds
        InstrumentVoice.VIBRAPHONE, InstrumentVoice.MARIMBA -> 60 / malletVoiceOf(voice).ringSeconds
        InstrumentVoice.TONE, InstrumentVoice.PAD, InstrumentVoice.ORGAN, InstrumentVoice.DRUMS -> 0.0
    }

    /** Four bars of 4/4 at 60 bpm: longer than any chord a backing holds at a tempo anyone plays it. */
    private const val LONGEST_HELD_MILLIS = 16_000

    /** The strings of a plucked [voice]; called only for one. */
    private fun pluckVoiceOf(voice: InstrumentVoice) = when (voice) {
        InstrumentVoice.UKULELE -> PluckVoice.UKULELE
        InstrumentVoice.MANDOLIN -> PluckVoice.MANDOLIN
        InstrumentVoice.BANJO -> PluckVoice.BANJO
        InstrumentVoice.BASS -> PluckVoice.BASS
        InstrumentVoice.PIZZICATO -> PluckVoice.PIZZICATO
        else -> PluckVoice.GUITAR
    }

    /** The bars of a struck [voice]; called only for one. */
    private fun malletVoiceOf(voice: InstrumentVoice) = if (voice == InstrumentVoice.VIBRAPHONE) MalletVoice.VIBRAPHONE else MalletVoice.MARIMBA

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
        InstrumentVoice.ORGAN -> 0.3f
        InstrumentVoice.VIBRAPHONE, InstrumentVoice.MARIMBA -> 0.3f
        InstrumentVoice.DRUMS -> 0.15f
    }
}
