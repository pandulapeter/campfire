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
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PluckSynthesizerTest {

    @Test
    fun `a string starts without a click and ends in silence`() {
        val samples = render(listOf(52), durationMillis = 500)
        assertTrue(abs(samples.first()) < 0.01f, "starts at ${samples.first()}")
        assertTrue(abs(samples.last()) < 0.01f, "ends at ${samples.last()}")
        assertEquals((0.5 + PluckVoice.GUITAR.releaseSeconds) * SAMPLE_RATE, samples.size.toDouble(), 1.0)
    }

    @Test
    fun `six strings struck together stay below full scale`() {
        val peak = render(listOf(40, 45, 52, 57, 61, 64), durationMillis = 1_000).maxOf { abs(it) }
        assertTrue(peak in 0.1f..0.9f, "peaks at $peak")
    }

    @Test
    fun `a string rings out rather than holding`() {
        val samples = render(listOf(57), durationMillis = 3_000)
        val start = rms(samples, from = 0, frames = SAMPLE_RATE / 10)
        val end = rms(samples, from = SAMPLE_RATE * 2, frames = SAMPLE_RATE / 10)
        assertTrue(end < start / 4, "rings at $end after $start")
        assertTrue(end > 0f, "has died away by itself")
    }

    @Test
    fun `a strum strikes its strings one after the other in the order it names them`() {
        val down = render(listOf(40, 64), durationMillis = 200)
        val up = render(listOf(64, 40), durationMillis = 200)
        val low = render(listOf(40), durationMillis = 200)
        val high = render(listOf(64), durationMillis = 200)
        // Until its second string is struck a strum is its first alone, at the share of the two, over the body they share:
        // what either stroke has beside its first string is the same.
        val alone = (PluckVoice.GUITAR.strumSeconds * SAMPLE_RATE).toInt() - 1
        assertTrue(alone > 100)
        for (frame in 0 until alone) assertEquals(down[frame] - low[frame] / sqrt(2f), up[frame] - high[frame] / sqrt(2f), 0.001f)
        assertTrue((alone * 2 until down.size).any { abs(down[it] - low[it] / sqrt(2f) - up[it] + high[it] / sqrt(2f)) > 0.01f })
    }

    @Test
    fun `a string sounds at its pitch`() {
        // A4 at 440 Hz repeats every 109.09 samples at 48 kHz: the lag that matches the string best is that period.
        val samples = render(listOf(69), durationMillis = 500)
        val window = samples.copyOfRange(SAMPLE_RATE / 10, SAMPLE_RATE / 5)
        val lag = (80..140).maxBy { lag -> (0 until window.size - lag).sumOf { (window[it] * window[it + lag]).toDouble() } }
        assertEquals(109, lag)
    }

    @Test
    fun `a low string keeps upper partials a phone speaker can play`() {
        // A phone's speaker plays nothing under about 300 Hz, so a low E (82 Hz) is heard by its partials over that.
        val samples = render(listOf(40), durationMillis = 1_000)
        val highPassed = FloatArray(samples.size - 1) { samples[it + 1] - samples[it] }
        assertTrue(rms(highPassed, from = SAMPLE_RATE / 2, frames = SAMPLE_RATE / 10) > rms(samples, from = SAMPLE_RATE / 2, frames = SAMPLE_RATE / 10) / 10)
    }

    /**
     * The strings are deterministic, so their 16-bit samples are compared with what they were when they were last
     * listened to, never the floats, which may differ by a bit between platforms and the JVM's interpreter and JIT.
     */
    @Test
    fun `the strings are what they were`() {
        val checksums = listOf(listOf(40), listOf(64), listOf(40, 47, 52, 56, 59, 64)).map { notes ->
            render(notes, durationMillis = 1_000).fold(17L) { hash, sample -> hash * 31 + (sample * Short.MAX_VALUE).toInt() }
        }
        assertEquals(GOLDEN_CHECKSUMS, checksums)
    }

    private fun render(notes: List<Int>, durationMillis: Int) =
        PluckSynthesizer.render(notes, referencePitch = 440, durationMillis = durationMillis, voice = PluckVoice.GUITAR, sampleRate = SAMPLE_RATE)

    private fun rms(samples: FloatArray, from: Int, frames: Int) =
        sqrt((from until from + frames).sumOf { (samples[it] * samples[it]).toDouble() } / frames).toFloat()

    private companion object {
        const val SAMPLE_RATE = 48_000
        val GOLDEN_CHECKSUMS = listOf(6351656277906080740, 705925333856631026, -7930018269282269744)
    }
}
