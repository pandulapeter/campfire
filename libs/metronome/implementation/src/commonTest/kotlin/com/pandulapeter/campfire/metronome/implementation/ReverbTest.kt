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

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ReverbTest {

    private val strum = PluckSynthesizer.render(listOf(40, 47, 52, 56, 59, 64), referencePitch = 440, durationMillis = 500, voice = PluckVoice.GUITAR, sampleRate = SAMPLE_RATE)

    @Test
    fun `a hit keeps its own sound and gains a tail that ends in silence`() {
        val wet = Reverb.withTail(strum, send = 0.5f, sampleRate = SAMPLE_RATE)
        assertEquals(strum.size + (Reverb.TAIL_SECONDS * SAMPLE_RATE).toInt(), wet.size)
        assertTrue((strum.size until strum.size + SAMPLE_RATE / 10).any { abs(wet[it]) > 0.001f }, "the room rings on after the hit")
        assertTrue(abs(wet.last()) < 0.0005f)
        assertTrue(wet.maxOf { abs(it) } < 0.95f)
    }

    @Test
    fun `no send leaves a hit dry`() = assertSame(strum, Reverb.withTail(strum, send = 0f, sampleRate = SAMPLE_RATE))

    /**
     * What makes a reverb per hit the same as one on the mix: the reverb of two hits mixed is the two hits' reverbs added,
     * to within what a 16-bit sample carries.
     */
    @Test
    fun `the reverb of a mix is the mix of the reverbs`() {
        val later = FloatArray(strum.size + SAMPLE_RATE / 4).also { strum.copyInto(it, destinationOffset = SAMPLE_RATE / 4) }
        val mixed = FloatArray(later.size) { (strum.getOrElse(it) { 0f } + later[it]) / 2 }
        val ofMix = Reverb.withTail(mixed, send = 1f, sampleRate = SAMPLE_RATE)
        val first = Reverb.withTail(strum, send = 1f, sampleRate = SAMPLE_RATE)
        val second = Reverb.withTail(later, send = 1f, sampleRate = SAMPLE_RATE)
        // The tails are cut at different moments, so the comparison stops where the earlier one's fade begins.
        val compared = first.size - SAMPLE_RATE / 4
        (0 until compared).forEach { assertEquals(ofMix[it], (first[it] + second[it]) / 2, 1f / Short.MAX_VALUE, "frame $it") }
    }

    /** As every voice's, the 16-bit samples are compared with what they were when last listened to. */
    @Test
    fun `the room is what it was`() =
        assertEquals(-4170213051607445344, Reverb.withTail(strum, send = 0.5f, sampleRate = SAMPLE_RATE).fold(17L) { hash, sample -> hash * 31 + (sample * Short.MAX_VALUE).toInt() })

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
