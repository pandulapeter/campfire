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
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Struck notes by frequency modulation, the sound of an [FmVoice]: every note two carriers at its pitch, each phase-
 * modulated by a sine whose index decays, so the spectrum is wide at the strike and narrows as the note dies, which is
 * what a struck tine does and what an additive or filtered tone cannot do as cheaply. Nothing is random, so the same
 * notes always render the same samples. Four table sines a frame per note: a six-note chord of 2.5 s is a few
 * milliseconds of work on the desktop.
 */
internal object FmSynthesizer {

    /**
     * The samples of [notes] (MIDI note numbers) struck together on [voice] at [referencePitch] (A4 in Hz), sounding for
     * [durationMillis] and then released over the voice's release, after which the buffer ends.
     */
    fun render(notes: List<Int>, referencePitch: Int, durationMillis: Int, voice: FmVoice, sampleRate: Int): FloatArray {
        val ringFrames = (durationMillis.coerceAtLeast(0).toLong() * sampleRate / 1_000.0).roundToInt()
        val releaseFrames = (voice.releaseSeconds * sampleRate).roundToInt().coerceAtLeast(1)
        val output = FloatArray(ringFrames + releaseFrames)
        if (notes.isEmpty()) return output
        val gain = voice.gain / sqrt(notes.size.toFloat())
        notes.forEach { note -> addNote(output, referencePitch * 2.0.pow((note - A4) / 12.0), ringFrames, releaseFrames, voice, gain, sampleRate) }
        return output
    }

    private fun addNote(output: FloatArray, frequency: Double, ringFrames: Int, releaseFrames: Int, voice: FmVoice, gain: Float, sampleRate: Int) {
        val step = frequency / sampleRate
        // At or above half the rate the note would fold back as another one.
        if (step >= 0.5) return
        val ringSeconds = voice.ringSeconds * sqrt(MIDDLE_C_HZ / frequency).coerceIn(MIN_RING_SCALE, MAX_RING_SCALE)
        val decay = decayPerFrame(ringSeconds, sampleRate)
        val tineDecay = decayPerFrame(voice.tineRingSeconds, sampleRate)
        val bodyIndexDecay = exp(-1 / (voice.bodyIndexSeconds * sampleRate))
        val tineIndexDecay = exp(-1 / (voice.tineIndexSeconds * sampleRate))
        // A tine's sidebands reach the index's few multiples of its ratio above the note; past what the rate can carry
        // they would fold back as noise, so a note too high for them plays its body alone.
        val tineIndex = if (frequency * voice.tineRatio * TINE_SIDEBANDS < sampleRate / 2) voice.tineIndex else 0.0
        val attackFrames = (voice.attackSeconds * sampleRate).coerceAtLeast(1.0)
        val toCycles = 1 / (2 * PI)
        var amplitude = 1.0
        var tineAmplitude = voice.tineLevel
        var bodyIndex = voice.bodyIndex
        var currentTineIndex = tineIndex
        for (frame in output.indices) {
            val phase = frame * step
            val body = SineTable.of(phase + (bodyIndex + voice.bodySustainIndex) * SineTable.of(phase) * toCycles)
            val tine = SineTable.of(phase + currentTineIndex * SineTable.of(phase * voice.tineRatio) * toCycles)
            val envelope = min(1.0, frame / attackFrames) * if (frame < ringFrames) 1.0 else 1.0 - (frame - ringFrames + 1).toDouble() / releaseFrames
            output[frame] += (gain * envelope * (amplitude * body + tineAmplitude * tine) / (1 + voice.tineLevel)).toFloat()
            amplitude *= decay
            tineAmplitude *= tineDecay
            bodyIndex *= bodyIndexDecay
            currentTineIndex *= tineIndexDecay
        }
    }

    private fun decayPerFrame(ringSeconds: Double, sampleRate: Int) = 10.0.pow(-3.0 / (ringSeconds * sampleRate))

    private const val A4 = 69
    private const val MIDDLE_C_HZ = 261.63
    private const val MIN_RING_SCALE = 0.4
    const val MAX_RING_SCALE = 2.0
    private const val TINE_SIDEBANDS = 4
}
