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
 * What a plucked string sounds like, the parameters of [PluckSynthesizer], so that a guitar, a bass, or a banjo is a set
 * of numbers rather than a synthesizer of its own.
 *
 * @param brightness How much of the pluck's top end the string is struck with, from 0 (a thumb) to 1 (a hard pick): the
 *   coefficient of the one-pole low-pass the excitation is passed through.
 * @param pickPosition Where along the string it is struck, as a fraction of its length from the bridge: the harmonics
 *   with a node there are missing, which is most of what tells a string near the bridge from one over the sound hole.
 * @param ringSeconds How long the fundamental takes to fall by 60 dB. The upper partials die sooner, as on a string, by
 *   the loop's own low-pass.
 * @param releaseSeconds How long a damped string takes to fall silent once its hit's duration is over.
 * @param gain The peak of one string; a hit of several notes shares it out by the square root of their count, since
 *   strings struck together add up as noise does rather than in phase.
 */
internal data class PluckVoice(
    val brightness: Double,
    val pickPosition: Double,
    val ringSeconds: Double,
    val releaseSeconds: Double,
    val gain: Float,
) {
    companion object {

        /**
         * A steel-string guitar's pluck. Struck fairly bright, since a phone's speaker plays nothing of a low string's
         * fundamental and the ear finds its pitch from the partials the pluck puts there.
         */
        val GUITAR = PluckVoice(
            brightness = 0.6,
            pickPosition = 0.13,
            ringSeconds = 3.0,
            releaseSeconds = 0.08,
            gain = 0.5f,
        )
    }
}
