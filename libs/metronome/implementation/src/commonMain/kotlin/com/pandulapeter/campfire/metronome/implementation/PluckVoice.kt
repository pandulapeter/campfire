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
 * of numbers rather than a synthesizer of its own. Every voice built so far is in the companion, side by side.
 *
 * @param brightness How much of the pluck's top end the string is struck with, from 0 (a thumb) to 1 (a hard pick): the
 *   coefficient of the one-pole low-pass the excitation is passed through.
 * @param pickPosition Where along the string it is struck, as a fraction of its length from the bridge: the harmonics
 *   with a node there are missing, which is most of what tells a string near the bridge from one over the sound hole.
 * @param ringSeconds How long the fundamental takes to fall by 60 dB. The upper partials die sooner, as on a string, by
 *   the loop's own low-pass.
 * @param damping How much more the string loses its upper partials than the loop's average alone takes, from 0 (none,
 *   a steel string's long twang) towards 1: a one-pole low-pass in the loop, whose coefficient is `1 - damping`. A heavy,
 *   wound string loses everything over a kilohertz or so within a tenth of a second, which is most of what tells a bass
 *   from a guitar played low.
 * @param releaseSeconds How long a damped string takes to fall silent once its hit's duration is over.
 * @param attackSeconds The ramp a string starts with: a millisecond for a pick, a few for a finger's softer attack.
 * @param gain The peak of one string; a hit of several strings shares it out by the square root of their count, since
 *   strings struck together add up as noise does rather than in phase.
 * @param course How the second string of a course is struck, for a hit that names partners.
 * @param body The resonances of the instrument's body or head, rung by each pluck; none for a voice without one.
 * @param strumSeconds How long after a hit's string the next one is struck, in the hit's order: a pick or a thumb
 *   crossing the strings, which is what tells a strum from a chord struck on keys, and a downstroke from an upstroke.
 *   Zero for strings plucked together.
 * @param amp What the strings are heard through, for an instrument that is plugged in; null for an acoustic one.
 */
internal data class PluckVoice(
    val brightness: Double,
    val pickPosition: Double,
    val ringSeconds: Double,
    val damping: Double,
    val releaseSeconds: Double,
    val attackSeconds: Double,
    val gain: Float,
    val course: Course,
    val body: List<BodyMode>,
    val strumSeconds: Double,
    val amp: PluckAmp?,
) {

    /**
     * How fast a string dies away by itself, in decibels a second, which is what a damped hit's room is brought down
     * against: the string's own ring, an amp's or not, since that fits the room of a hit rendered for its duration
     * (`AccompanimentMixTest`), a dark note's room outlasting a bright one's.
     */
    val decayDbPerSecond get() = 60 / ringSeconds

    /**
     * A course's second string: tuned [detuneCents] above its note's own pitch (so a unison pair beats slowly, the
     * shimmer of a twelve-string or a mandolin), struck [delaySeconds] after it as a pick crosses both, at [level] of a
     * string's peak.
     */
    data class Course(
        val detuneCents: Double,
        val delaySeconds: Double,
        val level: Double,
    )

    /**
     * A resonance of the body or head, struck with every hit: a sine at [frequency] Hz dying by 60 dB over
     * [ringSeconds], starting at [level] of one string's peak.
     */
    data class BodyMode(
        val frequency: Double,
        val ringSeconds: Double,
        val level: Double,
    )

    companion object {

        private val NO_BODY = emptyList<BodyMode>()

        /**
         * A steel-string guitar's pluck. Struck fairly bright, since a phone's speaker plays nothing of a low string's
         * fundamental and the ear finds its pitch from the partials the pluck puts there. Its course is a twelve-string's,
         * its body the air in it (about 100 Hz) and its top (about 200 Hz), the thump under a strum, and a strum crosses
         * its six strings in 25 ms.
         */
        val GUITAR = PluckVoice(
            brightness = 0.6,
            pickPosition = 0.13,
            ringSeconds = 4.5,
            damping = 0.0,
            releaseSeconds = 0.08,
            attackSeconds = 0.001,
            gain = 0.5f,
            course = Course(detuneCents = 6.0, delaySeconds = 0.007, level = 0.9),
            body = listOf(
                BodyMode(frequency = 102.0, ringSeconds = 0.15, level = 0.15),
                BodyMode(frequency = 204.0, ringSeconds = 0.1, level = 0.1),
            ),
            strumSeconds = 0.005,
            amp = null,
        )

        /**
         * Nylon over the sound hole with a finger: dark, a softer attack, a ring of half the guitar's, over a small body
         * whose air rings more than an octave above a guitar's.
         */
        val UKULELE = PluckVoice(
            brightness = 0.3,
            pickPosition = 0.22,
            ringSeconds = 1.5,
            damping = 0.0,
            releaseSeconds = 0.06,
            attackSeconds = 0.004,
            gain = 0.55f,
            course = GUITAR.course,
            body = listOf(BodyMode(frequency = 270.0, ringSeconds = 0.08, level = 0.15)),
            strumSeconds = 0.005,
            amp = null,
        )

        /** Short, bright, picked near the bridge; every course a unison pair a few cents apart. */
        val MANDOLIN = PluckVoice(
            brightness = 0.85,
            pickPosition = 0.09,
            ringSeconds = 1.1,
            damping = 0.0,
            releaseSeconds = 0.05,
            attackSeconds = 0.001,
            gain = 0.5f,
            course = Course(detuneCents = 4.0, delaySeconds = 0.004, level = 0.9),
            body = listOf(BodyMode(frequency = 285.0, ringSeconds = 0.06, level = 0.12)),
            strumSeconds = 0.004,
            amp = null,
        )

        /**
         * Picked hard right by the bridge, dying quickly, over a drumhead whose two lowest modes (a membrane's are about
         * 1 : 1.59) ring briefly with every pluck: the banjo's plunk.
         */
        val BANJO = PluckVoice(
            brightness = 0.95,
            pickPosition = 0.05,
            ringSeconds = 1.2,
            damping = 0.0,
            releaseSeconds = 0.05,
            attackSeconds = 0.0005,
            gain = 0.45f,
            course = GUITAR.course,
            body = listOf(
                BodyMode(frequency = 330.0, ringSeconds = 0.12, level = 0.3),
                BodyMode(frequency = 525.0, ringSeconds = 0.08, level = 0.15),
            ),
            strumSeconds = 0.005,
            amp = null,
        )

        /**
         * A finger on a long, heavy, wound string, plugged in: a soft, round pluck, slow to start, whose top end the string
         * loses within a tenth of a second, leaving the low partials ringing long, at a peak under the guitar's, since it
         * holds its level where a guitar's dies. The damping stops short of a bare fundamental: it spares the few hundred
         * hertz over 300 Hz that a phone's speaker turns into the note (`InstrumentSynthesizerTest`). Its amp is what lets
         * a note held for a bar still be there at the bar's end, as a recorded bass is, and what keeps the pluck from
         * being heard as a click: the string alone would have lost half its level by the second beat.
         */
        val BASS = PluckVoice(
            brightness = 0.12,
            pickPosition = 0.2,
            ringSeconds = 8.0,
            damping = 0.6,
            releaseSeconds = 0.12,
            attackSeconds = 0.012,
            gain = 0.45f,
            course = GUITAR.course,
            body = NO_BODY,
            strumSeconds = 0.0,
            amp = PluckAmp(ratio = 4.0, threshold = 0.03, releaseSeconds = 0.2, drive = 1.0, speakerHz = 1_200.0),
        )

        /**
         * A violin's string plucked over the fingerboard: round (a soft finger, the third harmonic taken out by a pluck a
         * third of the way along), short, with the wooden body's knock.
         */
        val PIZZICATO = PluckVoice(
            brightness = 0.3,
            pickPosition = 0.3,
            ringSeconds = 0.6,
            damping = 0.0,
            releaseSeconds = 0.04,
            attackSeconds = 0.002,
            gain = 0.55f,
            course = GUITAR.course,
            body = listOf(BodyMode(frequency = 450.0, ringSeconds = 0.06, level = 0.3)),
            strumSeconds = 0.0,
            amp = null,
        )
    }
}
