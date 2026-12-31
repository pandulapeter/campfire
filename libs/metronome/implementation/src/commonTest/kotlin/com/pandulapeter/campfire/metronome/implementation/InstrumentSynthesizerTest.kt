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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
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
    fun `every voice plays any note at any rate or keeps silent`() = OUTPUT_RATES.forEach { sampleRate ->
        InstrumentVoice.entries.forEach { voice ->
            (NOTES + OUT_OF_HEARING).forEach { note ->
                val hit = InstrumentHit(notes = listOf(note), durationMillis = 50, voice = voice, partners = listOf(note))
                val loudest = InstrumentSynthesizer.render(hit, referencePitch = 440, sampleRate = sampleRate).maxOfOrNull { if (it.isNaN()) Float.NaN else abs(it) } ?: 0f
                assertTrue(loudest < 1f, "$voice plays $note at $sampleRate Hz up to $loudest")
            }
        }
    }

    @Test
    fun `a note no voice can play leaves the others of its hit heard`() = (InstrumentVoice.entries - InstrumentVoice.DRUMS).forEach { voice ->
        val samples = render(InstrumentHit(notes = listOf(57, 160), durationMillis = 500, voice = voice))
        assertTrue(rms(samples, from = SAMPLE_RATE / 10, frames = SAMPLE_RATE / 10) > 0.01f, "$voice")
    }

    @Test
    fun `a held voice holds while a struck note dies away`() {
        fun decay(voice: InstrumentVoice): Float {
            val samples = render(InstrumentHit(notes = listOf(60), durationMillis = 2_000, voice = voice))
            return rms(samples, from = SAMPLE_RATE * 3 / 2, frames = SAMPLE_RATE / 10) / rms(samples, from = SAMPLE_RATE / 10, frames = SAMPLE_RATE / 10)
        }
        assertTrue(decay(InstrumentVoice.TONE) > 0.9f)
        // A pad's detuned oscillators beat against each other, which is the slow swell of its sound, not a decay.
        assertTrue(decay(InstrumentVoice.PAD) > 0.6f)
        assertTrue(decay(InstrumentVoice.ORGAN) > 0.9f)
        val held = listOf(InstrumentVoice.TONE, InstrumentVoice.PAD, InstrumentVoice.ORGAN)
        // The bass dies away too, but through its amp, which is there to hold it.
        (InstrumentVoice.entries - held - InstrumentVoice.BASS - InstrumentVoice.DRUMS).forEach { assertTrue(decay(it) < 0.5f, "$it holds at ${decay(it)}") }
    }

    @Test
    fun `a bass note held for a bar is still there at its end and dies away after`() {
        // Two seconds is a bar of 4/4 at 120: a note of a bass's lowest octave may lose half its level over it, no more.
        listOf(28, 33, 40).forEach { note ->
            val samples = render(InstrumentHit(notes = listOf(note), durationMillis = 6_000, voice = InstrumentVoice.BASS))
            val struck = rms(samples, from = SAMPLE_RATE / 4, frames = SAMPLE_RATE / 10)
            assertTrue(rms(samples, from = SAMPLE_RATE * 2, frames = SAMPLE_RATE / 10) > struck / 2, "$note")
            assertTrue(rms(samples, from = SAMPLE_RATE * 5, frames = SAMPLE_RATE / 10) < struck / 4, "$note")
        }
    }

    @Test
    fun `a bass note starts round rather than with a click`() = listOf(28, 33, 40, 45).forEach { note ->
        // A click is a jump between two samples; the steepest a round note of this level gets is a few hundredths.
        val samples = render(InstrumentHit(notes = listOf(note), durationMillis = 1_000, voice = InstrumentVoice.BASS))
        val steepest = (1 until SAMPLE_RATE / 10).maxOf { abs(samples[it] - samples[it - 1]) }
        assertTrue(steepest < 0.06f, "$note steps by $steepest")
    }

    @Test
    fun `an organ’s percussion is gone while its note holds`() {
        // The percussion is the octave over the note, which a drawbar holds too: A5 over an A4, 880 Hz.
        val samples = render(InstrumentHit(notes = listOf(69), durationMillis = 2_000, voice = InstrumentVoice.ORGAN))
        fun octave(from: Int): Double {
            val frames = SAMPLE_RATE / 20
            val inPhase = (0 until frames).sumOf { samples[from + it] * sin(2 * PI * 880 * it / SAMPLE_RATE) }
            val quadrature = (0 until frames).sumOf { samples[from + it] * cos(2 * PI * 880 * it / SAMPLE_RATE) }
            return hypot(inPhase, quadrature)
        }
        assertTrue(octave(SAMPLE_RATE / 100) > octave(SAMPLE_RATE) * 1.3)
    }

    @Test
    fun `a vibraphone’s bar rings on after a marimba’s has died away`() {
        fun level(voice: InstrumentVoice, from: Int) = render(InstrumentHit(notes = listOf(60), durationMillis = 4_000, voice = voice))
            .let { rms(it, from = from, frames = SAMPLE_RATE / 10) / rms(it, from = SAMPLE_RATE / 20, frames = SAMPLE_RATE / 10) }
        assertTrue(level(InstrumentVoice.MARIMBA, from = SAMPLE_RATE * 3 / 2) < 0.01f)
        assertTrue(level(InstrumentVoice.VIBRAPHONE, from = SAMPLE_RATE * 3 / 2) > 0.05f)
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
        val OUTPUT_RATES = listOf(8_000, 16_000, 22_050, 24_000, 44_100, 48_000, 96_000, 192_000)

        /** Past the highest MIDI note, which a fret or a tune's octaves can ask for. */
        val NOTES = 0..180
        val OUT_OF_HEARING = listOf(Int.MIN_VALUE, -1_000, -200, -100, -20, 1_000, 20_000, Int.MAX_VALUE)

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
            InstrumentVoice.ORGAN to InstrumentHit(notes = listOf(36, 43, 48, 52, 55, 60, 64, 67), durationMillis = 2_500, voice = InstrumentVoice.ORGAN),
            InstrumentVoice.VIBRAPHONE to InstrumentHit(notes = listOf(55, 60, 64, 67), durationMillis = 2_500, voice = InstrumentVoice.VIBRAPHONE),
            InstrumentVoice.MARIMBA to InstrumentHit(notes = listOf(55, 60, 64, 67), durationMillis = 2_500, voice = InstrumentVoice.MARIMBA),
            InstrumentVoice.DRUMS to InstrumentHit(notes = listOf(36, 37, 38, 39, 42, 46), durationMillis = 2_500, voice = InstrumentVoice.DRUMS),
        )
        val GOLDEN_CHECKSUMS = mapOf(
            InstrumentVoice.GUITAR to -3444013924481728859,
            InstrumentVoice.UKULELE to 6404402477227929750,
            InstrumentVoice.MANDOLIN to 1747042452701662367,
            InstrumentVoice.BANJO to -3636699570760119754,
            InstrumentVoice.BASS to -1206950489726006628,
            InstrumentVoice.PIZZICATO to -7564332311700554032,
            InstrumentVoice.ELECTRIC_PIANO to -6085005019843516486,
            InstrumentVoice.TONE to 5485270897190920404,
            InstrumentVoice.PAD to 2984016766930873799,
            InstrumentVoice.ORGAN to -6344780436009461723,
            InstrumentVoice.VIBRAPHONE to -2811709012656765245,
            InstrumentVoice.MARIMBA to 2935179855681071220,
            InstrumentVoice.DRUMS to 2007722683230256713,
        )
        const val SNARE = 38
    }
}
