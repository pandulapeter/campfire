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

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/**
 * What a plugged-in string is heard through, as a recorded one is: a compressor, which holds a note up while the string
 * under it dies away, and an amp driven a little, whose bent peaks are harmonics of whatever is still ringing. The second
 * matters on a small speaker, which plays nothing of a low note but those harmonics, and the string loses its own first.
 * Run once over a rendered hit, so it costs a note's rendering a few operations a frame and its playing nothing.
 *
 * @param ratio How many decibels the strings fall for the note to fall by one, while they are over [threshold].
 * @param threshold The level, of a string's peak of one, under which a note is left to die away as its strings do.
 * @param releaseSeconds How fast the compressor follows a level that falls. Longer than the lowest note's period, or it
 *   would follow the waveform rather than the note.
 * @param drive How hard the amp is driven: the gain into its curve, which bends from nothing and is flat from one.
 * @param bias An offset into the curve, which makes it bend one half of the wave more than the other: the even
 *   harmonics, the octave above all, that a curve bending both alike has none of.
 */
internal data class PluckAmp(
    val ratio: Double,
    val threshold: Double,
    val releaseSeconds: Double,
    val drive: Double,
    val bias: Double,
) {

    /**
     * Plays [samples], strings summed to a peak of about [gain], through the amp, in place, to a peak under [gain]. The
     * compressor starts as if the pluck's peak had already reached it, so no strike gets past it louder than the rest.
     */
    fun play(samples: FloatArray, gain: Float, sampleRate: Int) {
        val release = exp(-1 / (releaseSeconds * sampleRate))
        val smoothing = 1 - exp(-1 / (GAIN_SMOOTHING_SECONDS * sampleRate))
        val blocking = 1 - exp(-1 / (OFFSET_SECONDS * sampleRate))
        val exponent = 1 / ratio - 1
        val rest = curve(bias)
        val scale = gain / (CURVE_PEAK + abs(rest))
        var level = 1.0
        var wanted = 1.0
        var reduction = 1.0
        var offset = 0.0
        for (frame in samples.indices) {
            val sample = samples[frame] / gain
            val magnitude = abs(sample).toDouble()
            level = if (magnitude > level) magnitude else level * release
            // The gain a level asks for is a power, the one costly step here, and a level moves slowly: asked for every few
            // frames, and smoothed, so the gain follows the note and not the ripple the follower keeps of its waveform.
            if (frame % GAIN_FRAMES == 0) wanted = (if (level > threshold) level else threshold).pow(exponent)
            reduction += smoothing * (wanted - reduction)
            val shaped = curve(sample * reduction * drive + bias) - rest
            // The bent halves no longer cancel, which leaves an offset that moves with the note's level: taken out, or a
            // damped note would end in a step.
            offset += blocking * (shaped - offset)
            samples[frame] = ((shaped - offset) * scale).toFloat()
        }
    }

    /** A soft clip: x - x³/3 up to one, where its slope reaches zero, and flat from there. */
    private fun curve(input: Double) = when {
        input >= 1 -> CURVE_PEAK
        input <= -1 -> -CURVE_PEAK
        else -> input - input * input * input / 3
    }

    private companion object {
        const val CURVE_PEAK = 2.0 / 3
        const val GAIN_SMOOTHING_SECONDS = 0.01
        const val GAIN_FRAMES = 32

        /** A high-pass at about 10 Hz, under any note. */
        const val OFFSET_SECONDS = 0.016
    }
}
