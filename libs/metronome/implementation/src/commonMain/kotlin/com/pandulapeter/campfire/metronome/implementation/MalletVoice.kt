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
 * What a struck bar sounds like, the parameters of [MalletSynthesizer]: the note and two overtones, each a sine dying
 * exponentially at its own rate. A vibraphone's and a marimba's bars are both cut away underneath so that the overtones
 * sit at four and ten times the note, harmonics, where a plain bar's would be out of tune with it; the higher an
 * overtone, the sooner it is gone, so the strike is bright and the ring round.
 *
 * @param ringSeconds How long the note itself at middle C takes to fall by 60 dB; every partial of a lower bar rings
 *   longer and of a higher one shorter, by the square root of their frequencies.
 * @param overtoneRatio The first overtone's frequency over the note's.
 * @param overtoneLevel The first overtone's level beside the note's, dying by 60 dB over [overtoneRingSeconds].
 * @param highRatio The second overtone's frequency over the note's.
 * @param highLevel The second overtone's level beside the note's, dying by 60 dB over [highRingSeconds].
 * @param tremoloHz How many times a second the level wavers, from the hit's start; 0 for none.
 * @param tremoloDepth How far the level wavers either way, as a share of it.
 * @param gain The peak of one note; a hit of several shares it out by the square root of their count.
 */
internal data class MalletVoice(
    val ringSeconds: Double,
    val overtoneRatio: Double,
    val overtoneLevel: Double,
    val overtoneRingSeconds: Double,
    val highRatio: Double,
    val highLevel: Double,
    val highRingSeconds: Double,
    val tremoloHz: Double,
    val tremoloDepth: Double,
    val attackSeconds: Double,
    val releaseSeconds: Double,
    val gain: Float,
) {
    companion object {

        /**
         * A vibraphone with its pedal down and its motor on: a long ring the hit's duration damps, the overtones a little
         * stronger than a marimba's, the level wavering about five times a second.
         */
        val VIBRAPHONE = MalletVoice(
            ringSeconds = 6.0,
            overtoneRatio = 4.0,
            overtoneLevel = 0.3,
            overtoneRingSeconds = 1.2,
            highRatio = 10.0,
            highLevel = 0.1,
            highRingSeconds = 0.3,
            tremoloHz = 5.0,
            tremoloDepth = 0.15,
            attackSeconds = 0.001,
            releaseSeconds = 0.12,
            gain = 0.4f,
        )

        /** A marimba under soft yarn mallets: the note round and short, its overtones only in the knock of the strike. */
        val MARIMBA = MalletVoice(
            ringSeconds = 1.2,
            overtoneRatio = 4.0,
            overtoneLevel = 0.25,
            overtoneRingSeconds = 0.25,
            highRatio = 10.0,
            highLevel = 0.06,
            highRingSeconds = 0.08,
            tremoloHz = 0.0,
            tremoloDepth = 0.0,
            attackSeconds = 0.002,
            releaseSeconds = 0.05,
            gain = 0.5f,
        )
    }
}
