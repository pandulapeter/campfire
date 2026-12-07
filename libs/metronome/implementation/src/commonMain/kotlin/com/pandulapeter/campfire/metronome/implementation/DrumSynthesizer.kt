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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * A drum machine in the manner of the analog ones, not a played kit: a kick of a sine falling in pitch, a snare of two
 * tones under noise, hi-hats of six detuned square waves (an inharmonic, metallic cluster) high-passed with noise, a rim
 * of two short tones, and a clap of band-passed noise in three quick bursts and a tail. The noise comes from a seeded
 * [Random], the same generator on every platform, so a drum sounds the same everywhere and a golden test can checksum it.
 *
 * Every drum is scaled to a peak of its own, so its loudness beside the others is a number here rather than a result of
 * its synthesis, and starts and ends with a short ramp so it never starts or stops on a step. A hit sounds its drums at their own lengths,
 * whatever its duration.
 */
internal object DrumSynthesizer {

    const val CLOSED_HI_HAT = 42
    const val PEDAL_HI_HAT = 44
    const val OPEN_HI_HAT = 46

    private enum class Drum(val seconds: Double, val peak: Float) {
        KICK(0.5, 0.8f),
        SNARE(0.3, 0.65f),
        CLOSED_HAT(0.12, 0.4f),
        OPEN_HAT(0.7, 0.4f),
        RIM(0.06, 0.5f),
        CLAP(0.4, 0.6f),
    }

    /** The samples of the General MIDI percussion [keys] struck together; empty where none is a drum it has. */
    fun render(keys: List<Int>, sampleRate: Int): FloatArray {
        val drums = keys.mapNotNull(::drumOf).distinct()
        if (drums.isEmpty()) return FloatArray(0)
        val output = FloatArray(drums.maxOf { (it.seconds * sampleRate).roundToInt() })
        val gain = 1f / sqrt(drums.size.toFloat())
        drums.forEach { drum ->
            val samples = synthesize(drum, sampleRate)
            val scale = gain * drum.peak / samples.maxOf { abs(it) }
            val attackFrames = (ATTACK_SECONDS * sampleRate).coerceAtLeast(1.0)
            val releaseFrames = (RELEASE_SECONDS * sampleRate).coerceAtLeast(1.0)
            samples.forEachIndexed { index, sample ->
                val envelope = min(1.0, index / attackFrames) * min(1.0, (samples.size - 1 - index) / releaseFrames)
                output[index] += (sample * scale * envelope).toFloat()
            }
        }
        return output
    }

    /** How many drums [keys] strike, which share a hit's peak by its square root. */
    fun drumCountOf(keys: List<Int>) = keys.mapNotNull(::drumOf).distinct().size

    private fun drumOf(key: Int) = when (key) {
        35, 36 -> Drum.KICK
        37 -> Drum.RIM
        38, 40 -> Drum.SNARE
        39 -> Drum.CLAP
        CLOSED_HI_HAT, PEDAL_HI_HAT -> Drum.CLOSED_HAT
        OPEN_HI_HAT -> Drum.OPEN_HAT
        else -> null
    }

    private fun synthesize(drum: Drum, sampleRate: Int): FloatArray {
        val length = (drum.seconds * sampleRate).roundToInt()
        val random = Random(SEED + drum.ordinal)
        return when (drum) {
            Drum.KICK -> kick(length, random, sampleRate)
            Drum.SNARE -> snare(length, random, sampleRate)
            Drum.CLOSED_HAT -> hat(length, random, sampleRate, decaySeconds = 0.02)
            Drum.OPEN_HAT -> hat(length, random, sampleRate, decaySeconds = 0.2)
            Drum.RIM -> rim(length, random, sampleRate)
            Drum.CLAP -> clap(length, random, sampleRate)
        }
    }

    /** A sine swept from 150 Hz down to 50 Hz in a few tens of milliseconds, with a click of noise for the beater. */
    private fun kick(length: Int, random: Random, sampleRate: Int): FloatArray {
        var phase = 0.0
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            phase += (50 + 100 * exp(-time / 0.03)) / sampleRate
            (SineTable.of(phase) * exp(-time / 0.15) + (random.nextDouble() * 2 - 1) * 0.3 * exp(-time / 0.002)).toFloat()
        }
    }

    /** The shell's two modes, quickly gone, under high-passed noise for the wires, which ring longer. */
    private fun snare(length: Int, random: Random, sampleRate: Int): FloatArray {
        var previous = 0.0
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            val tone = (0.5 * SineTable.of(185.0 * time) + 0.3 * SineTable.of(330.0 * time)) * exp(-time / 0.05)
            val noise = random.nextDouble() * 2 - 1
            val wires = (noise - previous) / 2 * exp(-time / 0.08)
            previous = noise
            (0.6 * tone + wires).toFloat()
        }
    }

    /**
     * Six square waves at the analog machines' inharmonic ratios, with noise, through two first differences, which leave
     * only the top of the spectrum: the closed and the open hat differ only in how long they ring.
     */
    private fun hat(length: Int, random: Random, sampleRate: Int, decaySeconds: Double): FloatArray {
        var previous = 0.0
        var previousDifference = 0.0
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            var metal = 0.0
            for (frequency in HAT_FREQUENCIES) metal += if ((frequency * time) % 1.0 < 0.5) 1.0 else -1.0
            val source = metal / HAT_FREQUENCIES.size + random.nextDouble() * 2 - 1
            val difference = source - previous
            val value = difference - previousDifference
            previous = source
            previousDifference = difference
            (value * exp(-time / decaySeconds)).toFloat()
        }
    }

    /** Two short tones, the stick on the rim, with a click of noise. */
    private fun rim(length: Int, random: Random, sampleRate: Int) = FloatArray(length) { frame ->
        val time = frame.toDouble() / sampleRate
        val tone = (0.6 * SineTable.of(1_700.0 * time) + 0.4 * SineTable.of(480.0 * time)) * exp(-time / 0.01)
        (tone + (random.nextDouble() * 2 - 1) * 0.3 * exp(-time / 0.002)).toFloat()
    }

    /** Noise through a band-pass around 1.2 kHz, struck three times 10 ms apart, the last ringing out as the room. */
    private fun clap(length: Int, random: Random, sampleRate: Int): FloatArray {
        val w0 = 2 * PI * 1_200 / sampleRate
        val alpha = sin(w0) / (2 * 2.0)
        val a0 = 1 + alpha
        val b0 = alpha / a0
        val a1 = -2 * cos(w0) / a0
        val a2 = (1 - alpha) / a0
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            val x = random.nextDouble() * 2 - 1
            val y = b0 * x - b0 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            val envelope = if (time < 0.03) exp(-(time % 0.01) / 0.004) else exp(-(time - 0.03) / 0.1)
            (y * envelope).toFloat()
        }
    }

    private val HAT_FREQUENCIES = doubleArrayOf(205.3, 304.4, 369.6, 522.7, 540.0, 800.0)
    private const val ATTACK_SECONDS = 0.0005
    private const val RELEASE_SECONDS = 0.002
    private const val SEED = 8_080
}
