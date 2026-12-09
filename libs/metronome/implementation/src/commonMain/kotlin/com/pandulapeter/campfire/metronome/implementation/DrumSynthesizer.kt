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
 * of two short tones, and a clap of band-passed noise in three quick bursts and a tail; toms of a sine falling a little in
 * pitch, a crash and a ride of the hats' metal rung long, a shaker and a tambourine of band-passed noise, and a cowbell
 * of two band-passed square waves. The noise comes from a seeded [Random], the same generator on every platform, so a
 * drum sounds the same everywhere and a golden test can checksum it.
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
        LOW_TOM(0.9, 0.7f),
        MID_TOM(0.75, 0.7f),
        HIGH_TOM(0.6, 0.7f),
        CRASH(2.2, 0.45f),
        RIDE(1.8, 0.35f),
        SHAKER(0.15, 0.3f),
        TAMBOURINE(0.4, 0.4f),
        COWBELL(0.4, 0.45f),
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
        41, 43, 45 -> Drum.LOW_TOM
        47, 48 -> Drum.MID_TOM
        50 -> Drum.HIGH_TOM
        49, 57 -> Drum.CRASH
        51, 59 -> Drum.RIDE
        70, 82 -> Drum.SHAKER
        54 -> Drum.TAMBOURINE
        56 -> Drum.COWBELL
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
            Drum.LOW_TOM -> tom(length, random, sampleRate, hertz = 95.0, decaySeconds = 0.25)
            Drum.MID_TOM -> tom(length, random, sampleRate, hertz = 135.0, decaySeconds = 0.2)
            Drum.HIGH_TOM -> tom(length, random, sampleRate, hertz = 190.0, decaySeconds = 0.16)
            Drum.CRASH -> crash(length, random, sampleRate)
            Drum.RIDE -> ride(length, random, sampleRate)
            Drum.SHAKER -> shaker(length, random, sampleRate)
            Drum.TAMBOURINE -> tambourine(length, random, sampleRate)
            Drum.COWBELL -> cowbell(length, sampleRate)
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
            val source = metalOf(time) + random.nextDouble() * 2 - 1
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
        val filter = BandPass(1_200.0, q = 2.0, sampleRate)
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            val y = filter.of(random.nextDouble() * 2 - 1)
            val envelope = if (time < 0.03) exp(-(time % 0.01) / 0.004) else exp(-(time - 0.03) / 0.1)
            (y * envelope).toFloat()
        }
    }

    /**
     * A sine that starts a major third above [hertz] and settles onto it within a few tens of milliseconds, as an analog
     * machine's tom does, over a click of noise for the stick.
     */
    private fun tom(length: Int, random: Random, sampleRate: Int, hertz: Double, decaySeconds: Double): FloatArray {
        var phase = 0.0
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            phase += hertz * (1 + 0.25 * exp(-time / 0.025)) / sampleRate
            (SineTable.of(phase) * exp(-time / decaySeconds) + (random.nextDouble() * 2 - 1) * 0.2 * exp(-time / 0.002)).toFloat()
        }
    }

    /**
     * The hats' metal under more noise, through one difference rather than two, so it keeps the body a cymbal has under its
     * hiss, rung for over a second: how long it rings and how low it reaches are what tell a crash from an open hat.
     */
    private fun crash(length: Int, random: Random, sampleRate: Int): FloatArray {
        var previous = 0.0
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            val source = metalOf(time) + 1.5 * (random.nextDouble() * 2 - 1)
            val value = source - previous
            previous = source
            (value * exp(-time / 0.55)).toFloat()
        }
    }

    /**
     * The hats' metal with less noise, a short ping falling onto a long, quieter wash, and two of a bell's partials: a
     * cymbal played for its time, not for an accent as the crash is.
     */
    private fun ride(length: Int, random: Random, sampleRate: Int): FloatArray {
        var previous = 0.0
        var previousDifference = 0.0
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            val source = metalOf(time) + 0.4 * (random.nextDouble() * 2 - 1)
            val difference = source - previous
            val wash = (difference - previousDifference) * (0.5 * exp(-time / 0.04) + 0.5 * exp(-time / 0.6))
            previous = source
            previousDifference = difference
            val bell = (0.5 * SineTable.of(2_960.0 * time) + 0.35 * SineTable.of(4_370.0 * time)) * exp(-time / 0.4)
            (wash + bell).toFloat()
        }
    }

    /** Noise band-passed high, swelling over 8 ms and soon gone: the beads thrown against the shell, then settling. */
    private fun shaker(length: Int, random: Random, sampleRate: Int): FloatArray {
        val filter = BandPass(5_500.0, q = 1.0, sampleRate)
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            val envelope = if (time < 0.008) time / 0.008 else exp(-(time - 0.008) / 0.03)
            (filter.of(random.nextDouble() * 2 - 1) * envelope).toFloat()
        }
    }

    /**
     * Noise band-passed higher still for the jingles, rattling every 20 ms over the first three rattles as they strike
     * each other, under the hit's own decay.
     */
    private fun tambourine(length: Int, random: Random, sampleRate: Int): FloatArray {
        val filter = BandPass(7_500.0, q = 1.5, sampleRate)
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            val rattle = if (time < 0.06) 0.6 + 0.4 * exp(-(time % 0.02) / 0.005) else 0.6
            (filter.of(random.nextDouble() * 2 - 1) * rattle * exp(-time / 0.1)).toFloat()
        }
    }

    /**
     * The analog machines' cowbell, as the click's (`ClickSynthesizer`) but at their own 540 and 800 Hz and rung longer:
     * two square waves summed from their odd harmonics below [COWBELL_HARMONIC_LIMIT] (a square switched sample by sample
     * folds those above the Nyquist frequency back down as whistles), through a band-pass that keeps the clang, struck
     * sharply over its ring.
     */
    private fun cowbell(length: Int, sampleRate: Int): FloatArray {
        val harmonicLimit = min(COWBELL_HARMONIC_LIMIT, sampleRate / 2.0)
        val filter = BandPass(1_800.0, q = 1.2, sampleRate)
        return FloatArray(length) { frame ->
            val time = frame.toDouble() / sampleRate
            val squares = squareOf(540.0, time, harmonicLimit) + squareOf(800.0, time, harmonicLimit)
            (filter.of(squares) * (1 + 3 * exp(-time / 0.003)) * exp(-time / 0.09)).toFloat()
        }
    }

    /** The hats' six square waves at [time], summed and scaled to at most one. */
    private fun metalOf(time: Double): Double {
        var metal = 0.0
        for (frequency in HAT_FREQUENCIES) metal += if ((frequency * time) % 1.0 < 0.5) 1.0 else -1.0
        return metal / HAT_FREQUENCIES.size
    }

    private fun squareOf(frequency: Double, time: Double, harmonicLimit: Double): Double {
        var sum = 0.0
        var harmonic = 1
        while (frequency * harmonic < harmonicLimit) {
            sum += SineTable.of(frequency * harmonic * time) / harmonic
            harmonic += 2
        }
        return sum
    }

    /**
     * The cookbook's band-pass of a constant 0 dB peak gain, one sample at a time. Its centre is kept below the Nyquist
     * frequency of a low output rate, above which its poles leave the unit circle and the noise it filters grows without
     * bound.
     */
    private class BandPass(frequency: Double, q: Double, sampleRate: Int) {
        private val b0: Double
        private val a1: Double
        private val a2: Double
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        init {
            val w0 = 2 * PI * min(frequency, 0.45 * sampleRate) / sampleRate
            val alpha = sin(w0) / (2 * q)
            val a0 = 1 + alpha
            b0 = alpha / a0
            a1 = -2 * cos(w0) / a0
            a2 = (1 - alpha) / a0
        }

        fun of(x: Double): Double {
            val y = b0 * x - b0 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            return y
        }
    }

    private val HAT_FREQUENCIES = doubleArrayOf(205.3, 304.4, 369.6, 522.7, 540.0, 800.0)
    private const val COWBELL_HARMONIC_LIMIT = 12_000.0
    private const val ATTACK_SECONDS = 0.0005
    private const val RELEASE_SECONDS = 0.002
    private const val SEED = 8_080
}
