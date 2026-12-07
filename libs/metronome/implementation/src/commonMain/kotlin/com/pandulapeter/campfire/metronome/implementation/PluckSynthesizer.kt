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
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Plucked strings by the Karplus–Strong algorithm: a burst of seeded noise, one period long, sent round a delay line of
 * that period through a two-point average, which loses the high partials a little on every pass, as a string does.
 * The period is tuned to a fraction of a sample by a first-order all-pass in the loop, without which a high note would be
 * a whole sample (up to a sixth of a semitone at 48 kHz) off its pitch. The noise comes from a seeded [Random], the same
 * generator on every platform, so a string sounds the same everywhere and a golden test can checksum it.
 *
 * Every string starts with a ramp of a millisecond and ends with its release, so neither end pops.
 */
internal object PluckSynthesizer {

    /**
     * The samples of [notes] (MIDI note numbers) struck together on [voice] at [referencePitch] (A4 in Hz), ringing
     * for [durationMillis] and then damped over the voice's release, after which the buffer ends.
     */
    fun render(notes: List<Int>, referencePitch: Int, durationMillis: Int, voice: PluckVoice, sampleRate: Int): FloatArray {
        val ringFrames = (durationMillis.coerceAtLeast(0) * sampleRate / 1_000.0).roundToInt()
        val releaseFrames = (voice.releaseSeconds * sampleRate).roundToInt().coerceAtLeast(1)
        val output = FloatArray(ringFrames + releaseFrames)
        if (notes.isEmpty()) return output
        val gain = voice.gain / sqrt(notes.size.toFloat())
        notes.forEachIndexed { index, note ->
            addString(output, frequencyOf(note, referencePitch), ringFrames, releaseFrames, voice, gain, sampleRate, seed = SEED + note * NOTES + index)
        }
        return output
    }

    private fun addString(
        output: FloatArray,
        frequency: Double,
        ringFrames: Int,
        releaseFrames: Int,
        voice: PluckVoice,
        gain: Float,
        sampleRate: Int,
        seed: Int,
    ) {
        // The loop's delay is the line, half a sample of the average, and the all-pass's fraction, which is kept between
        // 0.1 and 1.1 samples, where its delay is flat enough over the partials that matter.
        val period = sampleRate / frequency
        val length = floor(period - 0.5 - MIN_FRACTION).toInt().coerceAtLeast(2)
        val fraction = period - 0.5 - length
        val allPass = (1 - fraction) / (1 + fraction)
        val loss = 10.0.pow(-3.0 / (frequency * voice.ringSeconds))
        val line = excitation(length, voice, seed)
        val attackFrames = (ATTACK_SECONDS * sampleRate).coerceAtLeast(1.0)
        var position = 0
        var previous = 0.0
        var allPassInput = 0.0
        var allPassOutput = 0.0
        for (frame in output.indices) {
            val sample = line[position]
            val averaged = loss * 0.5 * (sample + previous)
            previous = sample
            allPassOutput = allPass * (averaged - allPassOutput) + allPassInput
            allPassInput = averaged
            line[position] = allPassOutput
            position = if (position + 1 == length) 0 else position + 1
            val envelope = min(1.0, frame / attackFrames) * if (frame < ringFrames) 1.0 else 1.0 - (frame - ringFrames + 1).toDouble() / releaseFrames
            output[frame] += (gain * envelope * sample).toFloat()
        }
    }

    /**
     * The pluck: noise, darkened by [PluckVoice.brightness], with the partials a strike at [PluckVoice.pickPosition]
     * cancels taken out (the noise less itself delayed by that fraction of the period), its offset removed so the string
     * does not ring round a constant, and scaled to a peak of one.
     */
    private fun excitation(length: Int, voice: PluckVoice, seed: Int): DoubleArray {
        val random = Random(seed)
        var filtered = 0.0
        val noise = DoubleArray(length) {
            filtered += voice.brightness * (random.nextDouble() * 2 - 1 - filtered)
            filtered
        }
        val pickDelay = (voice.pickPosition * length).roundToInt().coerceIn(1, length - 1)
        val plucked = DoubleArray(length) { noise[it] - noise[(it - pickDelay).mod(length)] }
        val mean = plucked.average()
        for (index in plucked.indices) plucked[index] -= mean
        val peak = plucked.maxOf { abs(it) }.takeIf { it > 0 } ?: 1.0
        for (index in plucked.indices) plucked[index] /= peak
        return plucked
    }

    private fun frequencyOf(note: Int, referencePitch: Int) = referencePitch * 2.0.pow((note - A4) / 12.0)

    private const val A4 = 69
    private const val NOTES = 128
    private const val SEED = 7_919
    private const val MIN_FRACTION = 0.1
    private const val ATTACK_SECONDS = 0.001
}
