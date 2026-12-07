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

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The accompaniment's room: Freeverb's mono half, eight low-passed feedback combs in parallel into four all-passes in
 * series, with its delays scaled from 44.1 kHz to the output's rate.
 *
 * It is one shared reverb on the accompaniment's mix, applied to each hit instead of to the mix: the reverb is linear
 * and does not change with time, so the reverb of a sum of hits is the sum of their reverbs, and a hit rendered with its
 * own tail ([withTail]) sounds exactly as it would through a reverb on the mix. That makes it cost nothing per frame
 * played (a hit is rendered once and replayed every time round the loop), keeps the stream the same however it is
 * chunked, and lets the web, which schedules every hit as a buffer of its own and mixes nothing, play the same room.
 * Its tail is cut after [TAIL_SECONDS], faded over the last [TAIL_FADE_SECONDS], where it is about 50 dB down.
 */
internal object Reverb {

    private val COMB_TUNINGS = intArrayOf(1_116, 1_188, 1_277, 1_356, 1_422, 1_491, 1_557, 1_617)
    private val ALLPASS_TUNINGS = intArrayOf(556, 441, 341, 225)
    private const val TUNING_RATE = 44_100.0

    /** Freeverb's room size 0.6 (its feedback is 0.28 of it plus 0.7): a small hall, rather than a cathedral. */
    private const val FEEDBACK = 0.868f

    /** Freeverb's damping 0.5 (scaled by its 0.4): the highs die a little faster than the lows, as in a room. */
    private const val DAMPING = 0.2f
    private const val ALLPASS_FEEDBACK = 0.5f
    private const val INPUT_GAIN = 0.015f
    private const val WET_GAIN = 3f
    const val TAIL_SECONDS = 1.5

    /**
     * [dry] with [send] of its reverb added and the tail it leaves after its end; [dry] itself where [send] is zero or it
     * is empty.
     */
    fun withTail(dry: FloatArray, send: Float, sampleRate: Int): FloatArray {
        if (send <= 0f || dry.isEmpty()) return dry
        val output = reverbOf(dry, send, sampleRate)
        for (frame in dry.indices) output[frame] = dry[frame] + output[frame]
        return output
    }

    /**
     * [send] of [dry]'s reverb alone, through the tail it leaves after [dry]'s end, for a sound whose dry part is damped
     * where it is played while its room rings on ([dampingCurve]); null where [send] is zero or [dry] is empty.
     */
    fun tailOf(dry: FloatArray, send: Float, sampleRate: Int) = if (send <= 0f || dry.isEmpty()) null else reverbOf(dry, send, sampleRate)

    /**
     * How the tail of a sound left ringing is made to die away as the room of that sound damped would, from the moment
     * its release is over: by [decayDbPerSecond] ([decayDbPerSecondOf]), then cut after [TAIL_SECONDS], faded over the last
     * [TAIL_FADE_SECONDS] as a tail is. It is close to the damped sound's own room in envelope (tested), which would have
     * to be rendered per duration, and playing every hit's duration at mixing time is what avoids that.
     */
    fun dampingCurve(sampleRate: Int, decayDbPerSecond: Double): FloatArray {
        val frames = (TAIL_SECONDS * sampleRate).roundToInt()
        val fadeFrames = (TAIL_FADE_SECONDS * sampleRate).roundToInt().coerceAtLeast(1)
        return FloatArray(frames) { frame ->
            10.0.pow(-decayDbPerSecond / 20 * frame / sampleRate).toFloat() * ((frames - frame).toFloat() / fadeFrames).coerceAtMost(1f)
        }
    }

    /**
     * How fast the tail of a sound that keeps dying away by [ringDecayDbPerSecond] of its own (a string's ring; zero for a
     * held one) is to be brought down once the sound is damped, for it to fall as the room alone does, [ROOM_DECAY_DB]
     * over [TAIL_SECONDS]: what the room loses that the sound feeding it does not already. A sound that dies faster than
     * the room is left to its own decay.
     */
    fun decayDbPerSecondOf(ringDecayDbPerSecond: Double) = (ROOM_DECAY_DB / TAIL_SECONDS - ringDecayDbPerSecond).coerceAtLeast(0.0)

    /** The time constant of a [dampingCurve]'s decay, for an output that ramps it on a clock of its own (the web's). */
    fun timeConstantSecondsOf(decayDbPerSecond: Double) = if (decayDbPerSecond <= 0) Double.POSITIVE_INFINITY else 20 / (decayDbPerSecond * ln(10.0))

    const val TAIL_FADE_SECONDS = 0.25

    /** How far the room has died away by the end of its tail, as the tail's cut is placed. */
    private const val ROOM_DECAY_DB = 50.0

    private fun reverbOf(dry: FloatArray, send: Float, sampleRate: Int): FloatArray {
        val scale = sampleRate / TUNING_RATE
        val combs = COMB_TUNINGS.map { FloatArray((it * scale).roundToInt().coerceAtLeast(1)) }
        val combIndices = IntArray(combs.size)
        val combStores = FloatArray(combs.size)
        val allPasses = ALLPASS_TUNINGS.map { FloatArray((it * scale).roundToInt().coerceAtLeast(1)) }
        val allPassIndices = IntArray(allPasses.size)
        val tailFrames = (TAIL_SECONDS * sampleRate).roundToInt()
        val fadeFrames = (TAIL_FADE_SECONDS * sampleRate).roundToInt().coerceAtLeast(1)
        val output = FloatArray(dry.size + tailFrames)
        val wetGain = send * WET_GAIN
        for (frame in output.indices) {
            val input = (if (frame < dry.size) dry[frame] else 0f) * INPUT_GAIN
            var wet = 0f
            for (comb in combs.indices) {
                val buffer = combs[comb]
                val index = combIndices[comb]
                val delayed = buffer[index]
                combStores[comb] = delayed * (1 - DAMPING) + combStores[comb] * DAMPING
                buffer[index] = input + combStores[comb] * FEEDBACK
                combIndices[comb] = if (index + 1 == buffer.size) 0 else index + 1
                wet += delayed
            }
            for (allPass in allPasses.indices) {
                val buffer = allPasses[allPass]
                val index = allPassIndices[allPass]
                val delayed = buffer[index]
                buffer[index] = wet + delayed * ALLPASS_FEEDBACK
                wet = delayed - wet
                allPassIndices[allPass] = if (index + 1 == buffer.size) 0 else index + 1
            }
            val fade = ((output.size - frame).toFloat() / fadeFrames).coerceAtMost(1f)
            output[frame] = wet * wetGain * fade
        }
        return output
    }
}
