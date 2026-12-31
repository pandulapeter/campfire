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

import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Held tones, steady rather than struck: a fundamental with three falling harmonics, faded in over [FADE_IN_SECONDS] so
 * it starts without a click, held for its hit's duration, and released over [RELEASE_SECONDS] rather than cut. Nothing
 * is random, so the same notes always render the same samples; four table sines a frame per note.
 */
internal object ToneSynthesizer {

    /**
     * The harmonics' weights, the same as the tuner's reference tone on purpose: a voice for an instrument the app knows
     * no sound of sounds as its tuner does.
     */
    private val HARMONICS = doubleArrayOf(1.0, 0.5, 0.3, 0.2)

    /**
     * The peak of one tone, shared by the square root of a hit's notes. Tones held together do not die away as plucked
     * strings do, so it is lower than a string's: six held at once still stay under full scale where their peaks meet.
     */
    private const val GAIN = 0.38f

    private const val FADE_IN_SECONDS = 0.01
    const val RELEASE_SECONDS = 0.03
    private const val A4 = 69

    /** The samples of [notes] (MIDI note numbers) held together at [referencePitch] (A4 in Hz) for [durationMillis]. */
    fun render(notes: List<Int>, referencePitch: Int, durationMillis: Int, sampleRate: Int): FloatArray {
        val holdFrames = (durationMillis.coerceAtLeast(0).toLong() * sampleRate / 1_000.0).roundToInt()
        val releaseFrames = (RELEASE_SECONDS * sampleRate).roundToInt().coerceAtLeast(1)
        val fadeInFrames = (FADE_IN_SECONDS * sampleRate).coerceAtLeast(1.0)
        val output = FloatArray(holdFrames + releaseFrames)
        if (notes.isEmpty()) return output
        val gain = GAIN / sqrt(notes.size.toFloat())
        notes.forEach { note ->
            val step = referencePitch * 2.0.pow((note - A4) / 12.0) / sampleRate
            val audible = HARMONICS.indices.filter { (it + 1) * step < 0.5 }
            if (audible.isEmpty()) return@forEach
            val total = audible.sumOf { HARMONICS[it] }
            for (frame in output.indices) {
                var value = 0.0
                for (harmonic in audible) value += HARMONICS[harmonic] * SineTable.of((harmonic + 1) * step * frame)
                val envelope = min(1.0, frame / fadeInFrames) * if (frame < holdFrames) 1.0 else 1.0 - (frame - holdFrames + 1).toDouble() / releaseFrames
                output[frame] += (gain * envelope * value / total).toFloat()
            }
        }
        return output
    }
}
