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

import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InstrumentSynthesizerTest {

    @Test
    fun `every voice starts without a click and ends in silence`() = InstrumentVoice.entries.forEach { voice ->
        val samples = render(InstrumentHit(notes = listOf(if (voice == InstrumentVoice.DRUMS) SNARE else 57), durationMillis = 500, voice = voice))
        assertTrue(abs(samples.first()) < 0.01f, "$voice starts at ${samples.first()}")
        assertTrue(abs(samples.last()) < 0.01f, "$voice ends at ${samples.last()}")
    }

    @Test
    fun `every voice’s largest hit stays below full scale and is heard`() = largestHits.forEach { (voice, hit) ->
        val peak = render(hit).maxOf { abs(it) }
        assertTrue(peak in 0.1f..0.9f, "$voice peaks at $peak")
    }

    @Test
    fun `every voice sounds at its pitch`() = (InstrumentVoice.entries - InstrumentVoice.DRUMS).forEach { voice ->
        // A4 at 440 Hz repeats every 109.09 samples at 48 kHz: the lag that matches the note best is that period.
        val samples = render(InstrumentHit(notes = listOf(69), durationMillis = 500, voice = voice))
        val window = samples.copyOfRange(SAMPLE_RATE / 10, SAMPLE_RATE / 5)
        val lag = (80..140).maxBy { lag -> (0 until window.size - lag).sumOf { (window[it] * window[it + lag]).toDouble() } }
        assertEquals(109, lag, "$voice")
    }

    @Test
    fun `a held tone and a pad hold while a struck note dies away`() {
        fun decay(voice: InstrumentVoice): Float {
            val samples = render(InstrumentHit(notes = listOf(60), durationMillis = 2_000, voice = voice))
            return rms(samples, from = SAMPLE_RATE * 3 / 2, frames = SAMPLE_RATE / 10) / rms(samples, from = SAMPLE_RATE / 10, frames = SAMPLE_RATE / 10)
        }
        assertTrue(decay(InstrumentVoice.TONE) > 0.9f)
        // A pad's detuned oscillators beat against each other, which is the slow swell of its sound, not a decay.
        assertTrue(decay(InstrumentVoice.PAD) > 0.6f)
        val held = listOf(InstrumentVoice.TONE, InstrumentVoice.PAD)
        (InstrumentVoice.entries - held - InstrumentVoice.DRUMS).forEach { assertTrue(decay(it) < 0.5f, "$it holds at ${decay(it)}") }
    }

    @Test
    fun `a bass string sounds at its pitch through its damping`() {
        // A2 at 110 Hz repeats every 436.36 samples at 48 kHz: the damping low-pass's delay is taken out of the loop.
        val samples = render(InstrumentHit(notes = listOf(45), durationMillis = 1_000, voice = InstrumentVoice.BASS))
        val window = samples.copyOfRange(SAMPLE_RATE / 5, SAMPLE_RATE / 5 + 4_000)
        val lag = (400..470).maxBy { lag -> (0 until window.size - lag).sumOf { (window[it] * window[it + lag]).toDouble() } }
        assertEquals(436, lag)
    }

    @Test
    fun `a low bass string keeps upper partials a phone speaker can play`() {
        // A phone's speaker plays nothing under about 300 Hz, so a low E (41 Hz) is heard by its partials over that.
        val samples = render(InstrumentHit(notes = listOf(28), durationMillis = 1_000, voice = InstrumentVoice.BASS))
        val highPassed = FloatArray(samples.size - 1) { samples[it + 1] - samples[it] }
        assertTrue(rms(highPassed, from = SAMPLE_RATE / 2, frames = SAMPLE_RATE / 10) > rms(samples, from = SAMPLE_RATE / 2, frames = SAMPLE_RATE / 10) / 20)
    }

    @Test
    fun `a course’s second string sounds with its note`() {
        val single = render(InstrumentHit(notes = listOf(40), durationMillis = 500))
        val course = render(InstrumentHit(notes = listOf(40), durationMillis = 500, partners = listOf(52)))
        assertEquals(single.size, course.size)
        assertTrue((0 until single.size).any { abs(single[it] - course[it]) > 0.01f })
    }

    @Test
    fun `a pad swells in rather than being struck`() {
        val samples = render(InstrumentHit(notes = listOf(48, 55, 60, 64), durationMillis = 2_000, voice = InstrumentVoice.PAD))
        assertTrue(rms(samples, from = 0, frames = SAMPLE_RATE / 50) < rms(samples, from = SAMPLE_RATE / 2, frames = SAMPLE_RATE / 50) / 5)
    }

    @Test
    fun `every drum is heard and rings its own length whatever the hit’s duration`() = InstrumentVoice.DRUM_KEYS.forEach { key ->
        val short = render(InstrumentHit(notes = listOf(key), durationMillis = 50, voice = InstrumentVoice.DRUMS))
        val long = render(InstrumentHit(notes = listOf(key), durationMillis = 5_000, voice = InstrumentVoice.DRUMS))
        assertTrue(short.contentEquals(long), "$key")
        assertTrue(short.maxOf { abs(it) } > 0.3f, "$key")
    }

    @Test
    fun `an open hi-hat rings longer than a closed one`() {
        val closed = render(InstrumentHit(notes = listOf(42), durationMillis = 0, voice = InstrumentVoice.DRUMS))
        val open = render(InstrumentHit(notes = listOf(46), durationMillis = 0, voice = InstrumentVoice.DRUMS))
        assertTrue(open.size > closed.size * 3)
    }

    @Test
    fun `a key that is no drum is silent`() = ((0..127) - InstrumentVoice.DRUM_KEYS).forEach { key ->
        assertEquals(0, render(InstrumentHit(notes = listOf(key), durationMillis = 500, voice = InstrumentVoice.DRUMS)).size, "$key")
    }

    /**
     * The voices are deterministic, so their 16-bit samples are compared with what they were when they were last
     * listened to, never the floats, which may differ by a bit between platforms and the JVM's interpreter and JIT. The
     * guitar's own are `PluckSynthesizerTest`'s.
     */
    @Test
    fun `the voices are what they were`() {
        val checksums = largestHits.mapValues { (_, hit) ->
            render(hit.copy(durationMillis = 1_000)).fold(17L) { hash, sample -> hash * 31 + (sample * Short.MAX_VALUE).toInt() }
        }
        assertEquals(GOLDEN_CHECKSUMS, checksums)
    }

    private fun render(hit: InstrumentHit) = InstrumentSynthesizer.render(hit, referencePitch = 440, sampleRate = SAMPLE_RATE)

    private fun rms(samples: FloatArray, from: Int, frames: Int) =
        sqrt((from until from + frames).sumOf { (samples[it] * samples[it]).toDouble() } / frames).toFloat()

    private companion object {
        const val SAMPLE_RATE = 48_000

        /** What each voice is asked for at its fullest: a twelve-string's twelve strings, a keyboard's two hands. */
        val largestHits = mapOf(
            InstrumentVoice.GUITAR to InstrumentHit(
                notes = listOf(40, 47, 52, 56, 59, 64),
                durationMillis = 2_500,
                partners = listOf(52, 59, 64, 68, 59, 64),
            ),
            InstrumentVoice.UKULELE to InstrumentHit(notes = listOf(67, 60, 64, 69), durationMillis = 2_500, voice = InstrumentVoice.UKULELE),
            InstrumentVoice.MANDOLIN to InstrumentHit(
                notes = listOf(55, 62, 69, 76),
                durationMillis = 2_500,
                voice = InstrumentVoice.MANDOLIN,
                partners = listOf(55, 62, 69, 76),
            ),
            InstrumentVoice.BANJO to InstrumentHit(notes = listOf(67, 50, 55, 59, 62), durationMillis = 2_500, voice = InstrumentVoice.BANJO),
            InstrumentVoice.BASS to InstrumentHit(notes = listOf(28, 33, 38, 43), durationMillis = 2_500, voice = InstrumentVoice.BASS),
            InstrumentVoice.PIZZICATO to InstrumentHit(notes = listOf(55, 62, 69, 76), durationMillis = 2_500, voice = InstrumentVoice.PIZZICATO),
            InstrumentVoice.ELECTRIC_PIANO to InstrumentHit(
                notes = listOf(36, 43, 48, 52, 55, 60, 64, 67),
                durationMillis = 2_500,
                voice = InstrumentVoice.ELECTRIC_PIANO,
            ),
            InstrumentVoice.TONE to InstrumentHit(notes = listOf(40, 45, 50, 55, 59, 64), durationMillis = 2_500, voice = InstrumentVoice.TONE),
            InstrumentVoice.PAD to InstrumentHit(notes = listOf(36, 43, 48, 52, 55, 60, 64, 67), durationMillis = 2_500, voice = InstrumentVoice.PAD),
            InstrumentVoice.DRUMS to InstrumentHit(notes = listOf(36, 37, 38, 39, 42, 46), durationMillis = 2_500, voice = InstrumentVoice.DRUMS),
        )
        val GOLDEN_CHECKSUMS = mapOf(
            InstrumentVoice.GUITAR to -8717324185251011341,
            InstrumentVoice.UKULELE to 8723023495985360840,
            InstrumentVoice.MANDOLIN to -8158516119995374220,
            InstrumentVoice.BANJO to 6468104510582041287,
            InstrumentVoice.BASS to -5216820355473955886,
            InstrumentVoice.PIZZICATO to -7564332311700554032,
            InstrumentVoice.ELECTRIC_PIANO to -6085005019843516486,
            InstrumentVoice.TONE to 5485270897190920404,
            InstrumentVoice.PAD to 2984016766930873799,
            InstrumentVoice.DRUMS to 2007722683230256713,
        )
        const val SNARE = 38
    }
}
