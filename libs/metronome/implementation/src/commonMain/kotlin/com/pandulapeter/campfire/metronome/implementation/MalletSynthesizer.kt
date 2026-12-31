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
 * Struck bars by modal synthesis, the sound of a [MalletVoice]: every note a few sines, the bar's modes, each starting
 * at its level and dying exponentially at its own rate, which is all a struck bar is once the mallet has left it.
 * Nothing is random, so the same notes always render the same samples. Three table sines a frame per note, a fourth for
 * a tremolo.
 */
internal object MalletSynthesizer {

    /**
     * The samples of [notes] (MIDI note numbers) struck together on [voice] at [referencePitch] (A4 in Hz), sounding for
     * [durationMillis] and then released over the voice's release, after which the buffer ends.
     */
    fun render(notes: List<Int>, referencePitch: Int, durationMillis: Int, voice: MalletVoice, sampleRate: Int): FloatArray {
        val ringFrames = (durationMillis.coerceAtLeast(0).toLong() * sampleRate / 1_000.0).roundToInt()
        val releaseFrames = (voice.releaseSeconds * sampleRate).roundToInt().coerceAtLeast(1)
        val output = FloatArray(ringFrames + releaseFrames)
        if (notes.isEmpty()) return output
        val gain = voice.gain / sqrt(notes.size.toFloat())
        notes.forEach { note -> addNote(output, referencePitch * 2.0.pow((note - A4) / 12.0), ringFrames, releaseFrames, voice, gain, sampleRate) }
        return output
    }

    private fun addNote(output: FloatArray, frequency: Double, ringFrames: Int, releaseFrames: Int, voice: MalletVoice, gain: Float, sampleRate: Int) {
        val step = frequency / sampleRate
        // At or above half the rate the note would fold back as another one.
        if (step >= 0.5) return
        val ringScale = sqrt(MIDDLE_C_HZ / frequency).coerceIn(MIN_RING_SCALE, MAX_RING_SCALE)
        // A mode at or above half the rate would fold back as a pitch that is not the note's, so a high bar loses it.
        val overtoneLevel = if (frequency * voice.overtoneRatio < sampleRate / 2.0) voice.overtoneLevel else 0.0
        val highLevel = if (frequency * voice.highRatio < sampleRate / 2.0) voice.highLevel else 0.0
        val decay = decayPerFrame(voice.ringSeconds * ringScale, sampleRate)
        val overtoneDecay = decayPerFrame(voice.overtoneRingSeconds * ringScale, sampleRate)
        val highDecay = decayPerFrame(voice.highRingSeconds * ringScale, sampleRate)
        val attackFrames = (voice.attackSeconds * sampleRate).coerceAtLeast(1.0)
        val tremoloStep = voice.tremoloHz / sampleRate
        val total = 1 + voice.overtoneLevel + voice.highLevel
        var amplitude = 1.0
        var overtoneAmplitude = overtoneLevel
        var highAmplitude = highLevel
        for (frame in output.indices) {
            val phase = frame * step
            val value = amplitude * SineTable.of(phase) +
                overtoneAmplitude * SineTable.of(phase * voice.overtoneRatio) +
                highAmplitude * SineTable.of(phase * voice.highRatio)
            // The motor's discs turn from where they stand at the strike, so every hit's tremolo starts on its level.
            val tremolo = if (voice.tremoloDepth > 0) 1 + voice.tremoloDepth * SineTable.of(frame * tremoloStep) else 1.0
            val envelope = min(1.0, frame / attackFrames) * if (frame < ringFrames) 1.0 else 1.0 - (frame - ringFrames + 1).toDouble() / releaseFrames
            output[frame] += (gain * envelope * tremolo * value / total).toFloat()
            amplitude *= decay
            overtoneAmplitude *= overtoneDecay
            highAmplitude *= highDecay
        }
    }

    private fun decayPerFrame(ringSeconds: Double, sampleRate: Int) = 10.0.pow(-3.0 / (ringSeconds * sampleRate))

    private const val A4 = 69
    private const val MIDDLE_C_HZ = 261.63
    private const val MIN_RING_SCALE = 0.4
    const val MAX_RING_SCALE = 2.0
}
