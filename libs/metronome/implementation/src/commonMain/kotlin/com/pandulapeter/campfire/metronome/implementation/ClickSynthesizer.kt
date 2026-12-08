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

import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The three clicks every sound has. */
internal enum class ClickVoice {
    ACCENT,
    NORMAL,
    SUBDIVISION;

    companion object {

        /** The voice a preview of [level] plays; a muted level previews the normal one, since silence chooses nothing. */
        fun of(level: BeatLevel) = if (level == BeatLevel.ACCENT) ACCENT else NORMAL
    }
}

/**
 * Renders the samples of every click, once per sample rate. Everything is computed - decaying sines, a pair of
 * partials, band-passed square waves, filtered noise from a seeded [Random], which is the same generator on every
 * platform - so the sounds are identical everywhere and cost nothing to ship. Each click starts with a short ramp and
 * ends with one, so neither end pops, and peaks below full scale, so that a click mixed over the tail of the previous one
 * does not clip.
 */
internal object ClickSynthesizer {

    fun render(sound: MetronomeSound, voice: ClickVoice, sampleRate: Int): FloatArray {
        val gain = when (voice) {
            ClickVoice.ACCENT -> 0.9f
            ClickVoice.NORMAL -> 0.65f
            ClickVoice.SUBDIVISION -> 0.4f
        }
        return when (sound) {
            MetronomeSound.CLICK -> tone(
                sampleRate = sampleRate,
                durationSeconds = 0.025,
                decaySeconds = 0.004,
                partials = listOf(voice.pick(2500.0, 1800.0, 1200.0) to 1.0),
                gain = gain,
            )
            MetronomeSound.WOODBLOCK -> tone(
                sampleRate = sampleRate,
                durationSeconds = 0.05,
                decaySeconds = 0.01,
                partials = voice.pick(1100.0, 900.0, 700.0).let { listOf(it to 1.0, it * 2.71 to 0.3) },
                gain = gain,
            )
            MetronomeSound.BEEP -> tone(
                sampleRate = sampleRate,
                durationSeconds = 0.06,
                decaySeconds = 0.06,
                partials = listOf(voice.pick(1760.0, 880.0, 660.0) to 1.0),
                gain = gain,
                attackSeconds = 0.002,
                releaseSeconds = 0.01,
            )
            MetronomeSound.HI_HAT -> noise(
                sampleRate = sampleRate,
                durationSeconds = 0.03,
                decaySeconds = 0.005,
                seed = voice.ordinal,
                gain = gain,
            )
            MetronomeSound.COWBELL -> cowbell(
                sampleRate = sampleRate,
                frequencies = voice.pick(587.0 to 845.0, 540.0 to 800.0, 540.0 to 800.0),
                gain = gain,
            )
        }
    }

    private fun <T> ClickVoice.pick(accent: T, normal: T, subdivision: T) = when (this) {
        ClickVoice.ACCENT -> accent
        ClickVoice.NORMAL -> normal
        ClickVoice.SUBDIVISION -> subdivision
    }

    private fun tone(
        sampleRate: Int,
        durationSeconds: Double,
        decaySeconds: Double,
        partials: List<Pair<Double, Double>>,
        gain: Float,
        attackSeconds: Double = DEFAULT_ATTACK_SECONDS,
        releaseSeconds: Double = DEFAULT_RELEASE_SECONDS,
    ): FloatArray {
        val amplitudeSum = partials.sumOf { it.second }
        return render(sampleRate, durationSeconds, decaySeconds, gain, attackSeconds, releaseSeconds) { time ->
            partials.sumOf { (frequency, amplitude) -> amplitude * sin(2 * PI * frequency * time) } / amplitudeSum
        }
    }

    /** Noise passed through a first difference, which takes out the low end and leaves the sizzle of a closed hi-hat. */
    private fun noise(
        sampleRate: Int,
        durationSeconds: Double,
        decaySeconds: Double,
        seed: Int,
        gain: Float,
    ): FloatArray {
        val random = Random(NOISE_SEED + seed)
        var previous = 0.0
        return render(sampleRate, durationSeconds, decaySeconds, gain, DEFAULT_ATTACK_SECONDS, DEFAULT_RELEASE_SECONDS) {
            val sample = random.nextDouble() * 2 - 1
            ((sample - previous) / 2).also { previous = sample }
        }
    }

    /**
     * The analog drum machines' cowbell, made the way the backing's drums are (`DrumSynthesizer`): two square waves a
     * little under a fifth apart, not sines, whose odd harmonics clash into the metal, through a band-pass that thins
     * their fundamentals and keeps the clang, struck with a sharp attack over a shorter ring. The squares are summed from
     * their odd harmonics below [COWBELL_HARMONIC_LIMIT]: a square switched sample by sample folds its harmonics above the
     * Nyquist frequency back down as inharmonic whistles. The strike is loudest in the first millisecond, so the bell is
     * heard on the frame it is placed at like every other click, and the whole is scaled to [gain] at its peak.
     */
    private fun cowbell(sampleRate: Int, frequencies: Pair<Double, Double>, gain: Float): FloatArray {
        val harmonicLimit = min(COWBELL_HARMONIC_LIMIT, sampleRate / 2.0)
        val w0 = 2 * PI * COWBELL_BAND_HZ / sampleRate
        val alpha = sin(w0) / (2 * COWBELL_BAND_Q)
        val a0 = 1 + alpha
        val b0 = alpha / a0
        val a1 = -2 * cos(w0) / a0
        val a2 = (1 - alpha) / a0
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        val samples = render(
            sampleRate = sampleRate,
            durationSeconds = 0.09,
            decaySeconds = 0.045,
            gain = 1f,
            attackSeconds = DEFAULT_ATTACK_SECONDS,
            releaseSeconds = 0.015,
        ) { time ->
            val x = square(frequencies.first, time, harmonicLimit) + square(frequencies.second, time, harmonicLimit)
            val y = b0 * x - b0 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            y * (1 + COWBELL_STRIKE * exp(-time / 0.003))
        }
        val scale = gain / samples.maxOf { abs(it) }
        return FloatArray(samples.size) { samples[it] * scale }
    }

    private fun square(frequency: Double, time: Double, harmonicLimit: Double): Double {
        var sum = 0.0
        var harmonic = 1
        while (frequency * harmonic < harmonicLimit) {
            sum += sin(2 * PI * frequency * harmonic * time) / harmonic
            harmonic += 2
        }
        return sum
    }

    private inline fun render(
        sampleRate: Int,
        durationSeconds: Double,
        decaySeconds: Double,
        gain: Float,
        attackSeconds: Double,
        releaseSeconds: Double,
        waveform: (time: Double) -> Double,
    ): FloatArray {
        val length = (durationSeconds * sampleRate).toInt()
        val attackFrames = (attackSeconds * sampleRate).coerceAtLeast(1.0)
        val releaseFrames = (releaseSeconds * sampleRate).coerceAtLeast(1.0)
        return FloatArray(length) { index ->
            val time = index.toDouble() / sampleRate
            val envelope = min(1.0, index / attackFrames) * min(1.0, (length - 1 - index) / releaseFrames) * exp(-time / decaySeconds)
            (gain * envelope * waveform(time)).toFloat()
        }
    }

    private const val DEFAULT_ATTACK_SECONDS = 0.0005
    private const val DEFAULT_RELEASE_SECONDS = 0.002
    private const val NOISE_SEED = 1_337
    private const val COWBELL_HARMONIC_LIMIT = 12_000.0
    private const val COWBELL_BAND_HZ = 1_800.0
    private const val COWBELL_BAND_Q = 1.2
    private const val COWBELL_STRIKE = 3.0
}
