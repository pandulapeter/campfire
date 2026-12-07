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

/**
 * What an electric piano sounds like, the parameters of [FmSynthesizer]: two pairs of a carrier at the note's pitch and a
 * modulator, as the classic FM tine pianos are built. The body's modulator, at the note's own pitch, starts strong (the
 * hammer's bark) and settles to a soft sustain; the tine's, many times higher, rings sidebands far above the note for a
 * moment only, the bell-like strike.
 *
 * @param bodyIndex The body modulator's index at the strike, over [bodySustainIndex], falling by 1/e every
 *   [bodyIndexSeconds].
 * @param tineRatio The tine modulator's frequency over the note's.
 * @param tineIndex The tine modulator's index at the strike, falling by 1/e every [tineIndexSeconds].
 * @param tineLevel The tine carrier's level beside the body's, dying by 60 dB over [tineRingSeconds].
 * @param ringSeconds How long a note at middle C takes to fall by 60 dB; a lower one rings longer and a higher one
 *   shorter, by the square root of their frequencies, as tines do.
 * @param gain The peak of one note; a hit of several shares it out by the square root of their count.
 */
internal data class FmVoice(
    val bodyIndex: Double,
    val bodySustainIndex: Double,
    val bodyIndexSeconds: Double,
    val tineRatio: Double,
    val tineIndex: Double,
    val tineIndexSeconds: Double,
    val tineLevel: Double,
    val tineRingSeconds: Double,
    val ringSeconds: Double,
    val attackSeconds: Double,
    val releaseSeconds: Double,
    val gain: Float,
) {
    companion object {

        /** A tine electric piano: warm under a soft hammer, bright and bell-like only in its first few hundredths. */
        val ELECTRIC_PIANO = FmVoice(
            bodyIndex = 1.8,
            bodySustainIndex = 0.35,
            bodyIndexSeconds = 0.3,
            tineRatio = 14.0,
            tineIndex = 2.5,
            tineIndexSeconds = 0.025,
            tineLevel = 0.35,
            tineRingSeconds = 0.6,
            ringSeconds = 3.0,
            attackSeconds = 0.001,
            releaseSeconds = 0.15,
            gain = 0.4f,
        )
    }
}
