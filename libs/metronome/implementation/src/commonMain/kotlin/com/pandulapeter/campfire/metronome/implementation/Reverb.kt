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
    private const val TAIL_FADE_SECONDS = 0.25

    /**
     * [dry] with [send] of its reverb added and the tail it leaves after its end; [dry] itself where [send] is zero or it
     * is empty.
     */
    fun withTail(dry: FloatArray, send: Float, sampleRate: Int): FloatArray {
        if (send <= 0f || dry.isEmpty()) return dry
        val scale = sampleRate / TUNING_RATE
        val combs = COMB_TUNINGS.map { FloatArray((it * scale).roundToInt().coerceAtLeast(1)) }
        val combIndices = IntArray(combs.size)
        val combStores = FloatArray(combs.size)
        val allPasses = ALLPASS_TUNINGS.map { FloatArray((it * scale).roundToInt().coerceAtLeast(1)) }
        val allPassIndices = IntArray(allPasses.size)
        val tailFrames = (TAIL_SECONDS * sampleRate).roundToInt()
        val fadeFrames = (TAIL_FADE_SECONDS * sampleRate).roundToInt().coerceAtLeast(1)
        val output = dry.copyOf(dry.size + tailFrames)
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
            output[frame] += wet * wetGain * fade
        }
        return output
    }
}
