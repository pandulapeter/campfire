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

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * A pad, the analog way: every note three sawtooth oscillators a few cents apart, whose beating is the slow movement a
 * pad is made of, through one low-pass filter that takes away the saws' buzz, swelling in over [ATTACK_SECONDS], held
 * for the hit's duration, and released over [RELEASE_SECONDS]. The saws are band-limited by PolyBLEP, which keeps their
 * top partials from folding back as inharmonic whistles at a cost of a few operations a frame. Their starting phases
 * come from a seeded [Random], so the oscillators of a note do not start in step (which would sound as a click and a
 * sweep) and still render the same samples everywhere.
 */
internal object PadSynthesizer {

    private val DETUNE_CENTS = doubleArrayOf(-8.0, 0.0, 8.0)
    private const val ATTACK_SECONDS = 0.3
    const val RELEASE_SECONDS = 0.8
    private const val CUTOFF_HZ = 1_800.0
    private const val RESONANCE = 0.707

    /** The peak of one note, shared by the square root of a hit's notes, as the other voices share theirs. */
    private const val GAIN = 0.5f
    private const val A4 = 69
    private const val SEED = 2_600

    /** The samples of [notes] (MIDI note numbers) held together at [referencePitch] (A4 in Hz) for [durationMillis]. */
    fun render(notes: List<Int>, referencePitch: Int, durationMillis: Int, sampleRate: Int): FloatArray {
        val holdFrames = (durationMillis.coerceAtLeast(0).toLong() * sampleRate / 1_000.0).roundToInt()
        val releaseFrames = (RELEASE_SECONDS * sampleRate).roundToInt().coerceAtLeast(1)
        val output = FloatArray(holdFrames + releaseFrames)
        if (notes.isEmpty()) return output
        val gain = GAIN / sqrt(notes.size.toFloat()) / DETUNE_CENTS.size
        notes.forEachIndexed { index, note ->
            val random = Random(SEED + note * 16 + index)
            val frequency = referencePitch * 2.0.pow((note - A4) / 12.0)
            DETUNE_CENTS.forEach { cents -> addSaw(output, frequency * 2.0.pow(cents / 1_200), random.nextDouble(), gain, sampleRate) }
        }
        lowPass(output, sampleRate)
        val attackFrames = (ATTACK_SECONDS * sampleRate).coerceAtLeast(1.0)
        // A hit shorter than the attack is released from the level it reached, not from full.
        val heldLevel = min(1.0, holdFrames / attackFrames)
        for (frame in output.indices) {
            val envelope = if (frame < holdFrames) min(1.0, frame / attackFrames) else heldLevel * (1.0 - (frame - holdFrames + 1).toDouble() / releaseFrames)
            output[frame] = (output[frame] * envelope).toFloat()
        }
        return output
    }

    private fun addSaw(output: FloatArray, frequency: Double, startPhase: Double, gain: Float, sampleRate: Int) {
        val step = frequency / sampleRate
        if (step >= 0.5) return
        var phase = startPhase
        for (frame in output.indices) {
            output[frame] += (gain * (2 * phase - 1 - polyBlep(phase, step))).toFloat()
            phase += step
            if (phase >= 1.0) phase -= 1.0
        }
    }

    /** The correction that rounds the saw's drop off over the samples either side of it. */
    private fun polyBlep(phase: Double, step: Double) = when {
        phase < step -> (phase / step).let { it + it - it * it - 1 }
        phase > 1 - step -> ((phase - 1) / step).let { it * it + it + it + 1 }
        else -> 0.0
    }

    /** A two-pole low-pass (the cookbook biquad), in place. */
    private fun lowPass(samples: FloatArray, sampleRate: Int) {
        val w0 = 2 * PI * CUTOFF_HZ / sampleRate
        val alpha = sin(w0) / (2 * RESONANCE)
        val cosine = cos(w0)
        val a0 = 1 + alpha
        val b0 = (1 - cosine) / 2 / a0
        val b1 = (1 - cosine) / a0
        val a1 = -2 * cosine / a0
        val a2 = (1 - alpha) / a0
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        for (index in samples.indices) {
            val x = samples[index].toDouble()
            val y = b0 * x + b1 * x1 + b0 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            samples[index] = y.toFloat()
        }
    }
}
