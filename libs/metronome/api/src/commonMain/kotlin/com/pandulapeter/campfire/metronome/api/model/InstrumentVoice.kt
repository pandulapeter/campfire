/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api.model

/**
 * An instrument the engine synthesizes, beside the click: what an [InstrumentHit] is played on. Nothing is sampled or
 * downloaded; each voice is computed, the same on every platform.
 */
public enum class InstrumentVoice {

    /** A steel string plucked with a pick: struck hard, ringing out, and damped where its hit ends. */
    GUITAR,

    /** A nylon string plucked with a finger: darker, softer in its attack, and shorter in its ring. */
    UKULELE,

    /** A short, bright steel string, its courses' two strings a few cents apart. */
    MANDOLIN,

    /** A string picked near the bridge over a drumhead: very bright, quickly gone, with the head's ring on every pluck. */
    BANJO,

    /**
     * A long, heavy string plucked with a finger and heard through an amp: dark, held up for as long as a bar, and
     * keeping the partials a small speaker plays.
     */
    BASS,

    /** A bowed instrument's string plucked with a finger: short and round. */
    PIZZICATO,

    /** A tine struck by a hammer, by frequency modulation: a bell-like attack settling into a soft, decaying tone. */
    ELECTRIC_PIANO,

    /** A steady tone, a fundamental with three falling harmonics, held for its hit's duration rather than struck. */
    TONE,

    /**
     * Detuned oscillators through a low-pass filter, swelling in slowly and released slowly: a held chord under the rest,
     * for its hit's duration.
     */
    PAD,

    /**
     * A drawbar organ: pipes at the note's harmonics, held for its hit's duration, with a harmonic struck at the key and a
     * turning speaker's vibrato.
     */
    ORGAN,

    /**
     * A vibraphone: a metal bar struck by a soft mallet, ringing long with the pedal down until its hit's duration damps
     * it, and wavering in level as the motor's discs turn over its resonators.
     */
    VIBRAPHONE,

    /** A marimba: a wooden bar struck by a soft mallet, round and woody, gone within a second or so. */
    MARIMBA,

    /**
     * A drum machine, not a played kit: each note a General MIDI percussion key rather than a pitch - 35 and 36 the kick,
     * 37 the rim, 38 and 40 the snare, 39 the clap, 42 and 44 the closed hi-hat, 46 the open one ([DRUM_KEYS]); any other
     * key is silent. Each drum rings its own length whatever the hit's duration, and a hit with the closed hi-hat cuts
     * short the open hi-hat struck before it, as a hi-hat closing does, and nothing struck with that open hat.
     */
    DRUMS,
    ;

    public companion object {

        /** The General MIDI percussion keys [DRUMS] sounds; a hit of none of them is never heard. */
        public val DRUM_KEYS: Set<Int> = setOf(35, 36, 37, 38, 39, 40, 42, 44, 46)
    }
}
