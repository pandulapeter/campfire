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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Plucked strings by the Karplus–Strong algorithm: a burst of seeded noise, one period long, sent round a delay line of
 * that period through a two-point average, which loses the high partials a little on every pass, as a string does.
 * The period is tuned to a fraction of a sample by a first-order all-pass in the loop, without which a high note would be
 * a whole sample (up to a sixth of a semitone at 48 kHz) off its pitch. The noise comes from a seeded [Random], the same
 * generator on every platform, so a string sounds the same everywhere and a golden test can checksum it.
 *
 * Every string starts with its voice's attack ramp and ends with its release, so neither end pops. A hit's strings are
 * struck one after the other where its voice strums; a course's second string is another string, a little later and a
 * few cents off; a body's modes are struck with the strings, once per hit; and a voice that is plugged in is heard
 * through its amp ([PluckAmp]). A six-string strum of 2.5 s is a few milliseconds of work on the desktop, a body
 * adding a filter's worth to it.
 */
internal object PluckSynthesizer {

    /**
     * The samples of [notes] (MIDI note numbers) struck together on [voice] at [referencePitch] (A4 in Hz), each with
     * its course's second string where [partners] names one, ringing for [durationMillis] and then damped over the
     * voice's release, after which the buffer ends.
     */
    fun render(
        notes: List<Int>,
        referencePitch: Int,
        durationMillis: Int,
        voice: PluckVoice,
        sampleRate: Int,
        partners: List<Int?> = emptyList(),
    ): FloatArray {
        val ringFrames = (durationMillis.coerceAtLeast(0).toLong() * sampleRate / 1_000.0).roundToInt()
        val releaseFrames = (voice.releaseSeconds * sampleRate).roundToInt().coerceAtLeast(1)
        val output = FloatArray(ringFrames + releaseFrames)
        if (notes.isEmpty()) return output
        val strings = notes.size + notes.indices.count { partners.getOrNull(it) != null }
        val gain = voice.gain / sqrt(strings.toFloat())
        // An amp is played into by ringing strings and damped after it, as a hand on the strings is heard through it: its
        // compressor would hold up a release it was given, and a hit damped as it is mixed would not sound as this one.
        val envelope = Envelope(voice, if (voice.amp == null) ringFrames else output.size, releaseFrames, sampleRate)
        val strumFrames = voice.strumSeconds * sampleRate
        notes.forEachIndexed { index, note ->
            val startFrame = (index * strumFrames).roundToInt()
            addString(output, frequencyOf(note, referencePitch), startFrame, envelope, voice, gain, sampleRate, seed = SEED + note * NOTES + index)
        }
        val courseDelay = (voice.course.delaySeconds * sampleRate).roundToInt()
        val detune = 2.0.pow(voice.course.detuneCents / 1_200)
        val partnerGain = gain * voice.course.level.toFloat()
        notes.indices.forEach { index ->
            val partner = partners.getOrNull(index) ?: return@forEach
            val seed = PARTNER_SEED + partner * NOTES + index
            val startFrame = (index * strumFrames).roundToInt() + courseDelay
            addString(output, frequencyOf(partner, referencePitch) * detune, startFrame, envelope, voice, partnerGain, sampleRate, seed)
        }
        voice.body.forEach { addBodyMode(output, it, voice.gain, envelope, sampleRate) }
        voice.amp?.let { amp ->
            amp.play(output, voice.gain, sampleRate)
            for (frame in ringFrames until output.size) output[frame] *= 1f - (frame - ringFrames + 1).toFloat() / releaseFrames
        }
        return output
    }

    private fun addString(
        output: FloatArray,
        frequency: Double,
        startFrame: Int,
        envelope: Envelope,
        voice: PluckVoice,
        gain: Float,
        sampleRate: Int,
        seed: Int,
    ) {
        // The loop's delay is the line, half a sample of the average, the damping low-pass's delay at the fundamental, and
        // the all-pass's fraction, which is kept between 0.1 and 1.1 samples, where its delay is flat enough over the
        // partials that matter. The low-pass's loss at the fundamental is given back, so the voice's ring stays its own,
        // though never past a loop gain of one, at which the line's offset would grow on a high string.
        val omega = 2 * PI * frequency / sampleRate
        val lowPass = 1 - voice.damping
        val lowPassDelay = atan2(voice.damping * sin(omega), 1 - voice.damping * cos(omega)) / omega
        val lowPassGain = lowPass / hypot(1 - voice.damping * cos(omega), voice.damping * sin(omega))
        val period = sampleRate / frequency - lowPassDelay
        val length = floor(period - 0.5 - MIN_FRACTION).toInt()
        // A string too high for a loop of two samples would have a fraction at which the all-pass grows without end, and one
        // whose loop lasts over a second is no pitch anyone hears: neither sounds, whatever else is struck with it.
        if (length !in 2..sampleRate) return
        val fraction = period - 0.5 - length
        val allPass = (1 - fraction) / (1 + fraction)
        val loss = (10.0.pow(-3.0 / (frequency * voice.ringSeconds)) / lowPassGain).coerceAtMost(1.0)
        val line = excitation(length, voice, seed)
        var position = 0
        var previous = 0.0
        var damped = 0.0
        var allPassInput = 0.0
        var allPassOutput = 0.0
        for (frame in startFrame until output.size) {
            val sample = line[position]
            val averaged = loss * 0.5 * (sample + previous)
            if (lowPass < 1) damped += lowPass * (averaged - damped) else damped = averaged
            previous = sample
            allPassOutput = allPass * (damped - allPassOutput) + allPassInput
            allPassInput = damped
            line[position] = allPassOutput
            position = if (position + 1 == length) 0 else position + 1
            output[frame] += (gain * envelope.at(frame, startFrame) * sample).toFloat()
        }
    }

    /**
     * Strikes a body mode as the strings are struck: a two-pole resonator's answer to one impulse, which is a sine at its
     * frequency dying by 60 dB over its ring, starting at [PluckVoice.BodyMode.level] of [gain] under the strings' attack
     * and damped with them. A whole drumhead or body rings once for the hit, however many strings it has.
     */
    private fun addBodyMode(output: FloatArray, mode: PluckVoice.BodyMode, gain: Float, envelope: Envelope, sampleRate: Int) {
        val omega = 2 * PI * mode.frequency / sampleRate
        val radius = 10.0.pow(-3.0 / (mode.ringSeconds * sampleRate))
        val feedback = 2 * radius * cos(omega)
        val frames = minOf(output.size, (mode.ringSeconds * sampleRate).roundToInt())
        // An impulse of sin(ω) makes the resonator ring as sin((n + 1)ω) times its decay, of a peak of one.
        var previous = mode.level * gain * sin(omega)
        var beforePrevious = 0.0
        for (frame in 0 until frames) {
            output[frame] += (envelope.at(frame, startFrame = 0) * previous).toFloat()
            val ringing = feedback * previous - radius * radius * beforePrevious
            beforePrevious = previous
            previous = ringing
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

    /** A string's attack from where it is struck, and the hand damping every string of the hit at once. */
    private class Envelope(
        voice: PluckVoice,
        private val ringFrames: Int,
        private val releaseFrames: Int,
        sampleRate: Int,
    ) {
        private val attackFrames = (voice.attackSeconds * sampleRate).coerceAtLeast(1.0)

        fun at(frame: Int, startFrame: Int) =
            min(1.0, (frame - startFrame) / attackFrames) * if (frame < ringFrames) 1.0 else 1.0 - (frame - ringFrames + 1).toDouble() / releaseFrames
    }

    private fun frequencyOf(note: Int, referencePitch: Int) = referencePitch * 2.0.pow((note - A4) / 12.0)

    private const val A4 = 69
    private const val NOTES = 128
    private const val SEED = 7_919
    private const val PARTNER_SEED = 104_729
    private const val MIN_FRACTION = 0.1
}
