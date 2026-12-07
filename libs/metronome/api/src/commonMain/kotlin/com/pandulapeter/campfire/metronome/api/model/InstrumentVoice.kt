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

    /** A long, heavy string plucked with a finger: dark and slow to die, keeping the partials a small speaker plays. */
    BASS,

    /** A bowed instrument's string plucked with a finger: short and round. */
    PIZZICATO,

    /** A tine struck by a hammer, by frequency modulation: a bell-like attack settling into a soft, decaying tone. */
    ELECTRIC_PIANO,

    /** A steady tone, a fundamental with three falling harmonics, held for its hit's duration rather than struck. */
    TONE,
}
