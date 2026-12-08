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
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A drawbar organ, which is additive by construction and so is what a sum of sines sounds like when it is right: every
 * note a sine at each of its [DRAWBARS]' pitches (the octave below, the fifth, the note, and the harmonics over it),
 * held for the hit's duration, with the two things that tell it from a held tone. One is its percussion, a harmonic
 * struck with the key and gone within a quarter of a second; the other its vibrato, every pipe a few cents sharp and flat
 * together several times a second, and a little louder and softer with it, as through a turning speaker. Nothing is
 * random, so the same notes always render the same samples. The drawbars are all harmonics of the octave below the
 * note, so together they are one wave, read from a table of its period: three table reads a frame per note, where a sine
 * a drawbar would be eight.
 */
internal object OrganSynthesizer {

    /**
     * Each drawbar's harmonic of the octave below the note (so 2 is the note itself) and its level: a full low end under
     * a soft top, for chords under a singer.
     */
    private val DRAWBARS = arrayOf(1 to 0.45, 3 to 0.3, 2 to 1.0, 4 to 0.55, 6 to 0.3, 8 to 0.2)
    private val HIGHEST_DRAWBAR = DRAWBARS.maxOf { it.first }
    private const val TABLE_SIZE = 4_096

    /** One period of the drawbars together, at a level of one in all, with its first sample again at the end. */
    private val wave = DRAWBARS.sumOf { it.second }.let { total ->
        DoubleArray(TABLE_SIZE + 1) { index -> DRAWBARS.sumOf { (harmonic, level) -> level * sin(2 * PI * harmonic * index / TABLE_SIZE) } / total }
    }
    private val drawbarShare = DRAWBARS.sumOf { it.second }.let { it / (it + PERCUSSION_LEVEL) }

    private const val PERCUSSION_RATIO = 2.0
    private const val PERCUSSION_LEVEL = 0.6
    private const val PERCUSSION_RING_SECONDS = 0.5
    private const val VIBRATO_HZ = 6.6
    private const val VIBRATO_CENTS = 5.0
    private const val TREMOLO_DEPTH = 0.06

    /** The peak of one note, shared by the square root of a hit's notes: held notes add up, so lower than a string's. */
    private const val GAIN = 0.34f

    private const val ATTACK_SECONDS = 0.004
    const val RELEASE_SECONDS = 0.03
    private const val A4 = 69

    /** The samples of [notes] (MIDI note numbers) held together at [referencePitch] (A4 in Hz) for [durationMillis]. */
    fun render(notes: List<Int>, referencePitch: Int, durationMillis: Int, sampleRate: Int): FloatArray {
        val holdFrames = (durationMillis.coerceAtLeast(0).toLong() * sampleRate / 1_000.0).roundToInt()
        val releaseFrames = (RELEASE_SECONDS * sampleRate).roundToInt().coerceAtLeast(1)
        val attackFrames = (ATTACK_SECONDS * sampleRate).coerceAtLeast(1.0)
        val output = FloatArray(holdFrames + releaseFrames)
        if (notes.isEmpty()) return output
        val gain = GAIN / sqrt(notes.size.toFloat())
        val vibratoStep = VIBRATO_HZ / sampleRate
        val percussionDecay = 10.0.pow(-3.0 / (PERCUSSION_RING_SECONDS * sampleRate))
        notes.forEach { note ->
            val frequency = referencePitch * 2.0.pow((note - A4) / 12.0)
            val step = frequency / sampleRate
            // A pipe above what the rate can carry would fold back as a note that is not in the chord; no key is that high.
            if (HIGHEST_DRAWBAR * step / 2 >= 0.5) return@forEach
            // A pitch moving by a ratio at the vibrato's rate is a phase moving by that ratio of the note's cycles in a
            // radian of the vibrato's.
            val vibratoCycles = frequency * (2.0.pow(VIBRATO_CENTS / 1_200) - 1) / (2 * PI * VIBRATO_HZ)
            var percussion = PERCUSSION_LEVEL / (DRAWBARS.sumOf { it.second } + PERCUSSION_LEVEL)
            for (frame in output.indices) {
                val vibrato = SineTable.of(frame * vibratoStep)
                val phase = frame * step + vibratoCycles * vibrato
                val value = drawbarShare * waveAt(phase / 2) + percussion * SineTable.of(PERCUSSION_RATIO * phase)
                val envelope = min(1.0, frame / attackFrames) * if (frame < holdFrames) 1.0 else 1.0 - (frame - holdFrames + 1).toDouble() / releaseFrames
                output[frame] += (gain * envelope * (1 + TREMOLO_DEPTH * vibrato) * value).toFloat()
                percussion *= percussionDecay
            }
        }
        return output
    }

    /** The drawbars' wave at [cycles] of the octave below the note, between the table's two nearest samples. */
    private fun waveAt(cycles: Double): Double {
        val position = (cycles - floor(cycles)) * TABLE_SIZE
        val index = position.toInt()
        return wave[index] + (position - index) * (wave[index + 1] - wave[index])
    }
}
