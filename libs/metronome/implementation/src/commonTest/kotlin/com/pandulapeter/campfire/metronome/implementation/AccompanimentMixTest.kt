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

import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

/** A backing as the ear gets it: its loop rendered, placed, and mixed into PCM by the stream. */
class AccompanimentMixTest {

    @Test
    fun `a closed hi-hat cuts only the open hat of a hit and not the drums struck with it`() {
        val closed = AccompanimentHit(240, drums(42))
        val struckTogether = mix(AccompanimentHit(0, drums(36, 46)), closed)
        // The kick of a hit of two drums has the hit's peak shared by the square root of two.
        val kickAlone = mix(AccompanimentHit(0, drums(36, level = 0.5f.pow(0.25f))), closed)
        val cutEnds = 12_000 + (ClickMixer.OPEN_HAT_CUT_SECONDS * SAMPLE_RATE).toInt()
        assertTrue((cutEnds until SAMPLE_RATE).all { abs(struckTogether[it] - kickAlone[it]) <= 1 })
        assertTrue((cutEnds until 20_000).any { struckTogether[it] != 0.toShort() })
    }

    @Test
    fun `a drum rings its whole length with its room however short the step it is struck on`() = listOf(36, 38, 46).forEach { key ->
        val whole = Reverb.withTail(DrumSynthesizer.render(listOf(key), SAMPLE_RATE), InstrumentSynthesizer.reverbSendOf(InstrumentVoice.DRUMS), SAMPLE_RATE)
        // A sixteenth and a triplet eighth at 120 bpm, both far shorter than the kick's ring and every drum's room.
        listOf(125, 167).forEach { millis ->
            val played = mix(AccompanimentHit(0, drums(key, millis = millis)), seconds = 2, bpm = 60)
            assertTrue(played.indices.all { abs(played[it] - (SoftClip.of(whole.getOrElse(it) { 0f }) * Short.MAX_VALUE).toInt()) <= 1 }, "$key over $millis ms")
        }
    }

    @Test
    fun `a damped hit falls silent after its release and its room after the room’s tail`() {
        val hit = InstrumentHit(listOf(52, 59, 64), durationMillis = 200, voice = InstrumentVoice.GUITAR)
        val dry = RenderedSound(id = 0, samples = InstrumentSynthesizer.render(hit.copy(durationMillis = 1_000), 440, SAMPLE_RATE).toSoundSamples(), holdFrames = SAMPLE_RATE, releaseFrames = 3_840)
        val output = ShortArray(SAMPLE_RATE).also { ClickMixer(SAMPLE_RATE).apply { addAccompaniment(0, dry, 1f, dampFrames = 9_600) }.render(it, it.size) }
        assertTrue((0 until 9_600).any { output[it] != 0.toShort() })
        assertTrue((9_600 + 3_840 until output.size).all { output[it] == 0.toShort() })
        val mixed = mix(AccompanimentHit(0, hit), seconds = 3, bpm = 30)
        val tailEnds = 9_600 + (Reverb.TAIL_SECONDS * SAMPLE_RATE).toInt()
        assertTrue((9_600 + 3_840 until tailEnds).any { mixed[it] != 0.toShort() })
        assertTrue((tailEnds until mixed.size).all { mixed[it] == 0.toShort() })
    }

    @Test
    fun `a hit damped as it is played sounds as one rendered for its duration in envelope`() = listOf(
        InstrumentHit(listOf(52, 59, 64), 300, voice = InstrumentVoice.GUITAR),
        InstrumentHit(listOf(40), 400, voice = InstrumentVoice.BASS),
        InstrumentHit(listOf(60, 64, 67), 700, voice = InstrumentVoice.ELECTRIC_PIANO),
        InstrumentHit(listOf(60, 64, 67), 1_300, voice = InstrumentVoice.PAD),
        InstrumentHit(listOf(57), 250, voice = InstrumentVoice.TONE),
    ).forEach { hit ->
        val rendered = Reverb.withTail(InstrumentSynthesizer.render(hit, 440, SAMPLE_RATE), InstrumentSynthesizer.reverbSendOf(hit.voice), SAMPLE_RATE)
        val played = mix(AccompanimentHit(0, hit), seconds = 4, bpm = 30)
        val window = SAMPLE_RATE / 50
        val loudest = (0 until rendered.size / window).maxOf { rmsOf(rendered, it * window, window) }
        // Every 20 ms down to 40 dB under the loudest, which is where a reverb's tail stops being heard over a band.
        val diffs = (0 until rendered.size / window).mapNotNull { index ->
            val expected = rmsOf(rendered, index * window, window)
            if (expected < loudest / 100) return@mapNotNull null
            val actual = rmsOf(FloatArray(window) { played[index * window + it] / Short.MAX_VALUE.toFloat() }, 0, window)
            20 * log10(actual / expected)
        }
        assertTrue(diffs.all { abs(it) <= 6 }, "${hit.voice}: ${diffs.joinToString(" ") { it.toInt().toString() }} dB")
    }

    private fun rmsOf(samples: FloatArray, from: Int, frames: Int) =
        sqrt((from until minOf(from + frames, samples.size)).sumOf { samples[it].toDouble() * samples[it] } / frames)

    private fun drums(vararg keys: Int, level: Float = 1f, millis: Int = 100) = InstrumentHit(keys.toList(), millis, level, InstrumentVoice.DRUMS)

    /** The first [seconds] of a one-bar loop of [hits] at [bpm], its clicks off. */
    private fun mix(vararg hits: AccompanimentHit, seconds: Int = 1, bpm: Int = 120): ShortArray {
        val accompaniment = Accompaniment(listOf(AccompanimentTrack(hits.toList())), bars = 1)
        val stream = ClickStream(SAMPLE_RATE, MetronomePattern(bpm = bpm, accompaniment = accompaniment, isClickSounding = false))
        return ShortArray(SAMPLE_RATE * seconds).also { stream.renderPcm(it, it.size) }
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
